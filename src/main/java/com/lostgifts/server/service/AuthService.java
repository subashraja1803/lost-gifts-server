package com.lostgifts.server.service;

import com.lostgifts.server.config.AppProperties;
import com.lostgifts.server.constants.ResponseCodes;
import com.lostgifts.server.dto.ApiResponse;
import com.lostgifts.server.dto.ChangePasswordRequest;
import com.lostgifts.server.dto.ChangeUsernameRequest;
import com.lostgifts.server.dto.CheckUsernameResponse;
import com.lostgifts.server.dto.ForgotPasswordSendOtpRequest;
import com.lostgifts.server.dto.ForgotPasswordVerifyOtpRequest;
import com.lostgifts.server.dto.LoginData;
import com.lostgifts.server.dto.LoginRequest;
import com.lostgifts.server.dto.OtpVerificationRequest;
import com.lostgifts.server.dto.RegisterRequest;
import com.lostgifts.server.dto.ResetPasswordRequest;
import com.lostgifts.server.dto.UpdateProfilePictureRequest;
import com.lostgifts.server.model.PendingRegistration;
import com.lostgifts.server.model.User;
import com.lostgifts.server.repository.ItemRepository;
import com.lostgifts.server.repository.MessageRepository;
import com.lostgifts.server.repository.PasswordResetStore;
import com.lostgifts.server.repository.PendingRegistrationStore;
import com.lostgifts.server.repository.UserRepository;
import com.lostgifts.server.util.CryptoUtil;
import com.lostgifts.server.util.JwtUtil;
import com.lostgifts.server.util.OtpGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Core authentication and registration business logic.
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final int OTP_DIGITS = 6;

    private final UserRepository userRepository;
    private final ItemRepository itemRepository;
    private final MessageRepository messageRepository;
    private final PendingRegistrationStore pendingRegistrationStore;
    private final PasswordResetStore passwordResetStore;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final SessionService sessionService;
    private final AppProperties properties;
    private final ReentrantLock registrationLock = new ReentrantLock();
    private final ReentrantLock usernameChangeLock = new ReentrantLock();

    public AuthService(
            UserRepository userRepository,
            ItemRepository itemRepository,
            MessageRepository messageRepository,
            PendingRegistrationStore pendingRegistrationStore,
            PasswordResetStore passwordResetStore,
            EmailService emailService,
            PasswordEncoder passwordEncoder,
            JwtUtil jwtUtil,
            SessionService sessionService,
            AppProperties properties
    ) {
        this.userRepository = userRepository;
        this.itemRepository = itemRepository;
        this.messageRepository = messageRepository;
        this.pendingRegistrationStore = pendingRegistrationStore;
        this.passwordResetStore = passwordResetStore;
        this.emailService = emailService;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.sessionService = sessionService;
        this.properties = properties;
    }

    public ResponseEntity<CheckUsernameResponse> checkUniqueUsername(String username) {
        boolean isUnique = userRepository.findByUsername(username).isEmpty();
        return ResponseEntity.ok(new CheckUsernameResponse(isUnique));
    }

    public ResponseEntity<ApiResponse<Void>> initiateRegistration(RegisterRequest request) {
        if (userRepository.findByEmail(request.email()).isPresent()) {
            return ResponseEntity.ok(ApiResponse.notOk("Entered email is already registered"));
        }
        if (userRepository.findByUsername(request.username()).isPresent()) {
            return ResponseEntity.ok(ApiResponse.notOk("Username is already registered"));
        }

        String otp = generateUniqueOtp();
        PendingRegistration pending = new PendingRegistration(
                request.username(),
                request.email(),
                request.password(),
                request.fullName(),
                otp,
                Instant.now()
        );

        try {
            emailService.sendOtpEmail(request.email(), otp);
            pendingRegistrationStore.save(pending);
            return ResponseEntity.ok(ApiResponse.ok("OTP sent"));
        } catch (Exception ex) {
            log.error("Error in sending OTP to {}", request.email(), ex);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.notOk("Error in sending OTP"));
        }
    }

    public ResponseEntity<ApiResponse<Void>> verifyOtpAndRegister(OtpVerificationRequest request) {
        registrationLock.lock();
        try {
            Optional<PendingRegistration> pendingOpt = pendingRegistrationStore.findValidByOtp(request.otp());
            if (pendingOpt.isEmpty()) {
                return ResponseEntity.ok(ApiResponse.notOk(
                        ResponseCodes.INVALID_PASSWORD_OR_OTP_MISMATCH,
                        "OTP not matched"
                ));
            }

            PendingRegistration pending = pendingOpt.get();
            if (userRepository.findByEmail(pending.email()).isPresent()) {
                pendingRegistrationStore.remove(pending);
                return ResponseEntity.ok(ApiResponse.notOk("Entered email is already registered"));
            }
            if (userRepository.findByUsername(pending.username()).isPresent()) {
                pendingRegistrationStore.remove(pending);
                return ResponseEntity.ok(ApiResponse.notOk("Username is already registered"));
            }

            long nextUserId = userRepository.findMaxUserId()
                    .map(id -> Math.max(0L, id) + 1L)
                    .orElse(1L);

            String decryptedPassword = CryptoUtil.decryptPassword(
                    pending.encryptedPassword(),
                    properties.getCryptoKey()
            );
            String hashedPassword = passwordEncoder.encode(decryptedPassword);

            User newUser = new User(
                    nextUserId,
                    pending.username(),
                    pending.email(),
                    hashedPassword,
                    pending.fullName(),
                    System.currentTimeMillis()
            );

            try {
                userRepository.save(newUser);
                pendingRegistrationStore.remove(pending);
                return ResponseEntity.ok(ApiResponse.ok(
                        ResponseCodes.SUCCESS,
                        "User Account successfully created"
                ));
            } catch (Exception ex) {
                log.error("Error in inserting user into database", ex);
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(ApiResponse.notOk(
                                ResponseCodes.INVALID_USER_OR_DB_ERROR,
                                "Error in inserting data into database"
                        ));
            }
        } finally {
            registrationLock.unlock();
        }
    }

    public ResponseEntity<ApiResponse<LoginData>> loginUser(LoginRequest request) {
        boolean hasUsername = StringUtils.hasText(request.username());
        boolean hasEmail = StringUtils.hasText(request.email());

        if (!hasUsername && !hasEmail) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.notOk("Username/Email cannot be empty"));
        }

        Optional<User> userOpt = hasEmail
                ? userRepository.findByEmail(request.email())
                : userRepository.findByUsername(request.username());

        if (userOpt.isEmpty()) {
            return ResponseEntity.ok(ApiResponse.notOk(
                    ResponseCodes.INVALID_USER_OR_DB_ERROR,
                    "User doesnt exist, Invalid Username"
            ));
        }

        User user = userOpt.get();
        String decryptedPassword = CryptoUtil.decryptPassword(
                request.password(),
                properties.getCryptoKey()
        );

        if (!passwordEncoder.matches(decryptedPassword, user.getPassword())) {
            log.warn("Authentication failed for user '{}': invalid password", user.getUsername());
            return ResponseEntity.ok(ApiResponse.notOk(
                    ResponseCodes.INVALID_PASSWORD_OR_OTP_MISMATCH,
                    "User Authentication failed, Invalid Password"
            ));
        }

        String token = jwtUtil.generateToken(user.getUsername());
        sessionService.createSession(token, user.getUsername());
        return ResponseEntity.ok(ApiResponse.ok(
                ResponseCodes.SUCCESS,
                "User Authentication Successful",
                new LoginData(token, user.getUsername(), user.getEmail(), user.getFullName(), user.getProfilePicture())
        ));
    }

    public ResponseEntity<ApiResponse<LoginData>> getActiveSession(String authHeader) {
        Optional<String> tokenOpt = extractBearerToken(authHeader);
        if (tokenOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.notOk("Session expired or invalid"));
        }
        String token = tokenOpt.get();
        Optional<String> usernameOpt = sessionService.validateAndTouch(token);
        if (usernameOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.notOk("Session expired due to inactivity"));
        }
        Optional<User> userOpt = userRepository.findByUsername(usernameOpt.get());
        if (userOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.notOk("Session user no longer exists"));
        }
        User user = userOpt.get();
        return ResponseEntity.ok(ApiResponse.ok(
                ResponseCodes.SUCCESS,
                "Session active",
                new LoginData(token, user.getUsername(), user.getEmail(), user.getFullName(), user.getProfilePicture())
        ));
    }

    public ResponseEntity<ApiResponse<Void>> logoutUser(String authHeader) {
        extractBearerToken(authHeader).ifPresent(sessionService::invalidateSession);
        return ResponseEntity.ok(ApiResponse.ok(ResponseCodes.SUCCESS, "Logged out successfully"));
    }

    public ResponseEntity<ApiResponse<LoginData>> changeUsername(String authHeader, ChangeUsernameRequest request) {
        Optional<String> tokenOpt = extractBearerToken(authHeader);
        if (tokenOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.notOk("Session expired or invalid"));
        }
        String oldToken = tokenOpt.get();
        Optional<String> currentUsernameOpt = sessionService.validateAndTouch(oldToken);
        if (currentUsernameOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.notOk("Session expired due to inactivity"));
        }

        String currentUsername = currentUsernameOpt.get();
        String newUsername = request.newUsername().trim();
        if (currentUsername.equals(newUsername)) {
            return ResponseEntity.ok(ApiResponse.notOk("New username must be different from current username"));
        }

        usernameChangeLock.lock();
        try {
            if (userRepository.findByUsername(newUsername).isPresent()) {
                return ResponseEntity.ok(ApiResponse.notOk("Username is already taken"));
            }

            Optional<User> userOpt = userRepository.findByUsername(currentUsername);
            if (userOpt.isEmpty()) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(ApiResponse.notOk("Session user no longer exists"));
            }

            User user = userOpt.get();
            user.setUsername(newUsername);
            userRepository.updateUsername(currentUsername, user);
            itemRepository.updateUploadedBy(currentUsername, newUsername);
            messageRepository.renameParticipant(currentUsername, newUsername);

            String newToken = jwtUtil.generateToken(newUsername);
            sessionService.invalidateSession(oldToken);
            sessionService.createSession(newToken, newUsername);

            return ResponseEntity.ok(ApiResponse.ok(
                    ResponseCodes.SUCCESS,
                    "Username updated successfully",
                    new LoginData(newToken, user.getUsername(), user.getEmail(), user.getFullName(), user.getProfilePicture())
            ));
        } finally {
            usernameChangeLock.unlock();
        }
    }

    public ResponseEntity<ApiResponse<LoginData>> changeProfilePicture(
            String authHeader,
            UpdateProfilePictureRequest request
    ) {
        Optional<String> tokenOpt = extractBearerToken(authHeader);
        if (tokenOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.notOk("Session expired or invalid"));
        }
        String token = tokenOpt.get();
        Optional<String> currentUsernameOpt = sessionService.validateAndTouch(token);
        if (currentUsernameOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.notOk("Session expired due to inactivity"));
        }

        Optional<User> userOpt = userRepository.findByUsername(currentUsernameOpt.get());
        if (userOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.notOk("Session user no longer exists"));
        }

        User user = userOpt.get();
        String pic = request.profilePicture() != null ? request.profilePicture().trim() : "";
        user.setProfilePicture(pic);
        userRepository.updateProfilePicture(user);

        return ResponseEntity.ok(ApiResponse.ok(
                ResponseCodes.SUCCESS,
                pic.isEmpty() ? "Profile picture removed" : "Profile picture updated",
                new LoginData(token, user.getUsername(), user.getEmail(), user.getFullName(), user.getProfilePicture())
        ));
    }

    public ResponseEntity<ApiResponse<Void>> sendForgotPasswordOtp(ForgotPasswordSendOtpRequest request) {
        String email = request.email().trim();
        Optional<User> userOpt = userRepository.findByEmail(email);
        if (userOpt.isEmpty()) {
            return ResponseEntity.ok(ApiResponse.notOk(
                    ResponseCodes.INVALID_USER_OR_DB_ERROR,
                    "No account found with this email"
            ));
        }

        String otp = OtpGenerator.generateNumericOtp(OTP_DIGITS);
        try {
            emailService.sendPasswordResetOtpEmail(email, otp);
            passwordResetStore.save(email, otp);
            return ResponseEntity.ok(ApiResponse.ok(
                    ResponseCodes.SUCCESS,
                    "Password reset OTP sent to your email"
            ));
        } catch (Exception ex) {
            log.error("Error sending password reset OTP to {}", email, ex);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.notOk("Error in sending OTP"));
        }
    }

    public ResponseEntity<ApiResponse<Void>> verifyForgotPasswordOtp(ForgotPasswordVerifyOtpRequest request) {
        if (!passwordResetStore.isValid(request.email(), request.otp())) {
            return ResponseEntity.ok(ApiResponse.notOk(
                    ResponseCodes.INVALID_PASSWORD_OR_OTP_MISMATCH,
                    "Invalid or expired OTP"
            ));
        }
        return ResponseEntity.ok(ApiResponse.ok(ResponseCodes.SUCCESS, "OTP verified"));
    }

    public ResponseEntity<ApiResponse<Void>> resetForgotPassword(ResetPasswordRequest request) {
        String email = request.email().trim();
        if (!passwordResetStore.isValid(email, request.otp())) {
            return ResponseEntity.ok(ApiResponse.notOk(
                    ResponseCodes.INVALID_PASSWORD_OR_OTP_MISMATCH,
                    "Invalid or expired OTP"
            ));
        }

        Optional<User> userOpt = userRepository.findByEmail(email);
        if (userOpt.isEmpty()) {
            return ResponseEntity.ok(ApiResponse.notOk(
                    ResponseCodes.INVALID_USER_OR_DB_ERROR,
                    "No account found with this email"
            ));
        }

        String decryptedNew = CryptoUtil.decryptPassword(request.newPassword(), properties.getCryptoKey());
        User user = userOpt.get();
        user.setPassword(passwordEncoder.encode(decryptedNew));
        userRepository.updatePassword(user);
        passwordResetStore.verifyAndConsume(email, request.otp());

        return ResponseEntity.ok(ApiResponse.ok(
                ResponseCodes.SUCCESS,
                "Password reset successfully. Please sign in."
        ));
    }

    public ResponseEntity<ApiResponse<Void>> changePassword(String authHeader, ChangePasswordRequest request) {
        Optional<String> tokenOpt = extractBearerToken(authHeader);
        if (tokenOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.notOk("Session expired or invalid"));
        }
        Optional<String> currentUsernameOpt = sessionService.validateAndTouch(tokenOpt.get());
        if (currentUsernameOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.notOk("Session expired due to inactivity"));
        }

        Optional<User> userOpt = userRepository.findByUsername(currentUsernameOpt.get());
        if (userOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.notOk("Session user no longer exists"));
        }

        User user = userOpt.get();
        String decryptedCurrent = CryptoUtil.decryptPassword(request.currentPassword(), properties.getCryptoKey());
        if (!passwordEncoder.matches(decryptedCurrent, user.getPassword())) {
            return ResponseEntity.ok(ApiResponse.notOk(
                    ResponseCodes.INVALID_PASSWORD_OR_OTP_MISMATCH,
                    "Current password is incorrect"
            ));
        }

        String decryptedNew = CryptoUtil.decryptPassword(request.newPassword(), properties.getCryptoKey());
        user.setPassword(passwordEncoder.encode(decryptedNew));
        userRepository.updatePassword(user);

        return ResponseEntity.ok(ApiResponse.ok(ResponseCodes.SUCCESS, "Password updated successfully"));
    }

    private Optional<String> extractBearerToken(String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return Optional.empty();
        }
        String token = authHeader.substring("Bearer ".length()).trim();
        return token.isEmpty() ? Optional.empty() : Optional.of(token);
    }

    private String generateUniqueOtp() {
        for (int attempt = 0; attempt < 10; attempt++) {
            String candidate = OtpGenerator.generateNumericOtp(OTP_DIGITS);
            if (pendingRegistrationStore.findValidByOtp(candidate).isEmpty()) {
                return candidate;
            }
        }
        return OtpGenerator.generateNumericOtp(OTP_DIGITS);
    }
}
