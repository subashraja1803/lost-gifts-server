package com.lostgifts.server.controller;

import com.lostgifts.server.dto.ApiResponse;
import com.lostgifts.server.dto.ChangePasswordRequest;
import com.lostgifts.server.dto.ChangeUsernameRequest;
import com.lostgifts.server.dto.CheckUsernameRequest;
import com.lostgifts.server.dto.CheckUsernameResponse;
import com.lostgifts.server.dto.ForgotPasswordSendOtpRequest;
import com.lostgifts.server.dto.ForgotPasswordVerifyOtpRequest;
import com.lostgifts.server.dto.LoginData;
import com.lostgifts.server.dto.LoginRequest;
import com.lostgifts.server.dto.OtpVerificationRequest;
import com.lostgifts.server.dto.RegisterRequest;
import com.lostgifts.server.dto.ResetPasswordRequest;
import com.lostgifts.server.dto.UpdateProfilePictureRequest;
import com.lostgifts.server.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes registration, OTP verification, username uniqueness check, and login endpoints.
 */
@RestController
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/check_unique_username")
    public ResponseEntity<CheckUsernameResponse> checkUniqueUsername(
            @Valid @RequestBody CheckUsernameRequest request
    ) {
        return authService.checkUniqueUsername(request.username());
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<Void>> register(
            @Valid @RequestBody RegisterRequest request
    ) {
        return authService.initiateRegistration(request);
    }

    @PostMapping("/otp_verification")
    public ResponseEntity<ApiResponse<Void>> verifyOtp(
            @Valid @RequestBody OtpVerificationRequest request
    ) {
        return authService.verifyOtpAndRegister(request);
    }

    @PostMapping("/login_user")
    public ResponseEntity<ApiResponse<LoginData>> loginUser(
            @Valid @RequestBody LoginRequest request
    ) {
        return authService.loginUser(request);
    }

    @GetMapping("/session")
    public ResponseEntity<ApiResponse<LoginData>> getSession(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader
    ) {
        return authService.getActiveSession(authHeader);
    }

    @PostMapping("/logout_user")
    public ResponseEntity<ApiResponse<Void>> logoutUser(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader
    ) {
        return authService.logoutUser(authHeader);
    }

    @PatchMapping("/account/username")
    public ResponseEntity<ApiResponse<LoginData>> changeUsername(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            @Valid @RequestBody ChangeUsernameRequest request
    ) {
        return authService.changeUsername(authHeader, request);
    }

    @PatchMapping("/account/password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        return authService.changePassword(authHeader, request);
    }

    @PatchMapping("/account/profile-picture")
    public ResponseEntity<ApiResponse<LoginData>> changeProfilePicture(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            @Valid @RequestBody UpdateProfilePictureRequest request
    ) {
        return authService.changeProfilePicture(authHeader, request);
    }

    @PostMapping("/forgot_password/send_otp")
    public ResponseEntity<ApiResponse<Void>> forgotPasswordSendOtp(
            @Valid @RequestBody ForgotPasswordSendOtpRequest request
    ) {
        return authService.sendForgotPasswordOtp(request);
    }

    @PostMapping("/forgot_password/verify_otp")
    public ResponseEntity<ApiResponse<Void>> forgotPasswordVerifyOtp(
            @Valid @RequestBody ForgotPasswordVerifyOtpRequest request
    ) {
        return authService.verifyForgotPasswordOtp(request);
    }

    @PostMapping("/forgot_password/reset")
    public ResponseEntity<ApiResponse<Void>> forgotPasswordReset(
            @Valid @RequestBody ResetPasswordRequest request
    ) {
        return authService.resetForgotPassword(request);
    }
}
