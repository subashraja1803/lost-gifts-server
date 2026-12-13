package com.lostgifts.server.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lostgifts.server.model.User;
import com.lostgifts.server.repository.UserRepository;
import com.lostgifts.server.service.EmailService;
import com.lostgifts.server.util.CryptoUtilTest;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.Optional;

import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.firebase.enabled=false",
        "app.crypto-key=test-crypto-key",
        "app.jwt-secret=test-jwt-secret-key-at-least-32-bytes"
})
@AutoConfigureMockMvc
class AuthControllerTest {

    private static final String CRYPTO_KEY = "test-crypto-key";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private EmailService emailService;

    @Test
    void checkUniqueUsernameReturnsTrueAndFalse() throws Exception {
        when(userRepository.findByUsername("freshuser")).thenReturn(Optional.empty());
        when(userRepository.findByUsername("takenuser")).thenReturn(Optional.of(new User()));

        mockMvc.perform(post("/check_unique_username")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", "freshuser"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isUnique").value(true));

        mockMvc.perform(post("/check_unique_username")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", "takenuser"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isUnique").value(false));
    }

    @Test
    void invalidPayloadReturnsErrorEnvelope() throws Exception {
        mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "bad user!",
                                "password", "enc",
                                "email", "not-an-email",
                                "fullName", "Test User"
                        ))))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value("not ok"))
                .andExpect(jsonPath("$.message").value("Invalid Payload"))
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void registerRejectsExistingEmail() throws Exception {
        when(userRepository.findByEmail("existing@example.com")).thenReturn(Optional.of(new User()));

        mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "alice1",
                                "password", "encrypted_iv",
                                "email", "existing@example.com",
                                "fullName", "Alice"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("not ok"))
                .andExpect(jsonPath("$.message").value("Entered email is already registered"));
    }

    @Test
    void registerHandlesEmailSendFailure() throws Exception {
        when(userRepository.findByEmail("fail@example.com")).thenReturn(Optional.empty());
        doThrow(new MailSendException("SMTP down"))
                .when(emailService).sendOtpEmail(eq("fail@example.com"), anyString());

        mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "failuser",
                                "password", "encrypted_iv",
                                "email", "fail@example.com",
                                "fullName", "Fail User"
                        ))))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value("not ok"))
                .andExpect(jsonPath("$.message").value("Error in sending OTP"));
    }

    @Test
    void fullRegistrationAndLoginFlowSucceeds() throws Exception {
        String encryptedPw = CryptoUtilTest.encryptLikeCryptoJsPassphrase("SecretPass@1", CRYPTO_KEY);

        when(userRepository.findByEmail("newuser@example.com")).thenReturn(Optional.empty());
        doNothing().when(emailService).sendOtpEmail(eq("newuser@example.com"), anyString());

        mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "newuser1",
                                "password", encryptedPw,
                                "email", "newuser@example.com",
                                "fullName", "New User"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.message").value("OTP sent"));

        ArgumentCaptor<String> otpCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendOtpEmail(eq("newuser@example.com"), otpCaptor.capture());
        String sentOtp = otpCaptor.getValue();
        assertEquals(6, sentOtp.length());

        // Mismatched OTP first
        mockMvc.perform(post("/otp_verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("otp", "000000"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("not ok"))
                .andExpect(jsonPath("$.responseCode").value(2))
                .andExpect(jsonPath("$.message").value("OTP not matched"));

        // Matching OTP creates user with incremented userId
        when(userRepository.findMaxUserId()).thenReturn(Optional.of(4L));

        mockMvc.perform(post("/otp_verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("otp", sentOtp))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.responseCode").value(1))
                .andExpect(jsonPath("$.message").value("User Account successfully created"));

        ArgumentCaptor<User> savedUserCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(savedUserCaptor.capture());
        User savedUser = savedUserCaptor.getValue();
        assertEquals(5L, savedUser.getUserId());
        assertEquals("newuser1", savedUser.getUsername());
        assertEquals("newuser@example.com", savedUser.getEmail());
        assertTrue(passwordEncoder.matches("SecretPass@1", savedUser.getPassword()));

        // Login with username and valid password
        when(userRepository.findByUsername("newuser1")).thenReturn(Optional.of(savedUser));
        String loginEncryptedPw = CryptoUtilTest.encryptLikeCryptoJsPassphrase("SecretPass@1", CRYPTO_KEY);

        mockMvc.perform(post("/login_user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "newuser1",
                                "password", loginEncryptedPw
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.responseCode").value(1))
                .andExpect(jsonPath("$.message").value("User Authentication Successful"))
                .andExpect(jsonPath("$.data.token").value(notNullValue()));

        // Login with wrong password
        String wrongEncryptedPw = CryptoUtilTest.encryptLikeCryptoJsPassphrase("WrongPass", CRYPTO_KEY);
        mockMvc.perform(post("/login_user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "newuser1",
                                "password", wrongEncryptedPw
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("not ok"))
                .andExpect(jsonPath("$.responseCode").value(2))
                .andExpect(jsonPath("$.message").value("User Authentication failed, Invalid Password"));

        // Login with unknown user
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());
        mockMvc.perform(post("/login_user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "missing@example.com",
                                "password", loginEncryptedPw
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("not ok"))
                .andExpect(jsonPath("$.responseCode").value(3))
                .andExpect(jsonPath("$.message").value("User doesnt exist, Invalid Username"));

        // Login with neither username nor email
        mockMvc.perform(post("/login_user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "password", loginEncryptedPw
                        ))))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value("not ok"))
                .andExpect(jsonPath("$.message").value("Username/Email cannot be empty"));

        // Login with email and valid password
        when(userRepository.findByEmail("newuser@example.com")).thenReturn(Optional.of(savedUser));
        mockMvc.perform(post("/login_user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "newuser@example.com",
                                "password", loginEncryptedPw
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.responseCode").value(1))
                .andExpect(jsonPath("$.data.token").value(notNullValue()));
    }

    @Test
    void firstRegisteredUserReceivesUserIdOne() throws Exception {
        String encryptedPw = CryptoUtilTest.encryptLikeCryptoJsPassphrase("FirstUser@1", CRYPTO_KEY);

        when(userRepository.findByEmail("first@example.com")).thenReturn(Optional.empty());
        doNothing().when(emailService).sendOtpEmail(eq("first@example.com"), anyString());

        mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "firstuser",
                                "password", encryptedPw,
                                "email", "first@example.com",
                                "fullName", "First User"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));

        ArgumentCaptor<String> otpCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendOtpEmail(eq("first@example.com"), otpCaptor.capture());

        when(userRepository.findMaxUserId()).thenReturn(Optional.empty());

        mockMvc.perform(post("/otp_verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("otp", otpCaptor.getValue()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.responseCode").value(1));

        ArgumentCaptor<User> savedUserCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(savedUserCaptor.capture());
        assertEquals(1L, savedUserCaptor.getValue().getUserId());
    }

    @Test
    void registerRejectsExistingUsername() throws Exception {
        when(userRepository.findByEmail("unique@example.com")).thenReturn(Optional.empty());
        when(userRepository.findByUsername("takenname")).thenReturn(Optional.of(new User()));

        mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "takenname",
                                "password", "encrypted_iv",
                                "email", "unique@example.com",
                                "fullName", "Taken User"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("not ok"))
                .andExpect(jsonPath("$.message").value("Username is already registered"));
    }

    @Test
    void otpVerificationRejectsIfEmailRegisteredConcurrently() throws Exception {
        String encryptedPw = CryptoUtilTest.encryptLikeCryptoJsPassphrase("RaceUser@1", CRYPTO_KEY);

        when(userRepository.findByEmail("race@example.com")).thenReturn(Optional.empty());
        when(userRepository.findByUsername("raceuser")).thenReturn(Optional.empty());
        doNothing().when(emailService).sendOtpEmail(eq("race@example.com"), anyString());

        mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "raceuser",
                                "password", encryptedPw,
                                "email", "race@example.com",
                                "fullName", "Race User"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));

        ArgumentCaptor<String> otpCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendOtpEmail(eq("race@example.com"), otpCaptor.capture());

        // Email gets registered before OTP is verified
        when(userRepository.findByEmail("race@example.com")).thenReturn(Optional.of(new User()));

        mockMvc.perform(post("/otp_verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("otp", otpCaptor.getValue()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("not ok"))
                .andExpect(jsonPath("$.message").value("Entered email is already registered"));
    }

    @Test
    void sessionAndLogoutLifecycleWorks() throws Exception {
        User user = new User(2L, "alice", "alice@example.com", passwordEncoder.encode("Secret@1"), "Alice Smith", 1000L);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));

        String encryptedPw = CryptoUtilTest.encryptLikeCryptoJsPassphrase("Secret@1", CRYPTO_KEY);
        String loginResponse = mockMvc.perform(post("/login_user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "alice",
                                "password", encryptedPw
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("alice"))
                .andExpect(jsonPath("$.data.fullName").value("Alice Smith"))
                .andReturn().getResponse().getContentAsString();

        String token = objectMapper.readTree(loginResponse).path("data").path("token").asText();

        mockMvc.perform(get("/session").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("alice"));

        mockMvc.perform(post("/logout_user").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));

        mockMvc.perform(get("/session").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void changeUsernameAndChangePasswordWork() throws Exception {
        User user = new User(2L, "alice", "alice@example.com", passwordEncoder.encode("Secret@1"), "Alice Smith", 1000L);
        user.setId("doc-alice");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(userRepository.findByUsername("alice2")).thenReturn(Optional.empty());
        when(userRepository.findByUsername("takenuser")).thenReturn(Optional.of(new User()));

        String encryptedPw = CryptoUtilTest.encryptLikeCryptoJsPassphrase("Secret@1", CRYPTO_KEY);
        String loginResponse = mockMvc.perform(post("/login_user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "alice",
                                "password", encryptedPw
                        ))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String token = objectMapper.readTree(loginResponse).path("data").path("token").asText();

        // Reject taken username
        mockMvc.perform(patch("/account/username")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("newUsername", "takenuser"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("not ok"))
                .andExpect(jsonPath("$.message").value("Username is already taken"));

        // Change to unique username issues new token & invalidates old token
        String changeResp = mockMvc.perform(patch("/account/username")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("newUsername", "alice2"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.data.username").value("alice2"))
                .andReturn().getResponse().getContentAsString();

        String newToken = objectMapper.readTree(changeResp).path("data").path("token").asText();
        when(userRepository.findByUsername("alice2")).thenReturn(Optional.of(user));

        // Wrong current password rejected
        String wrongCurr = CryptoUtilTest.encryptLikeCryptoJsPassphrase("Wrong@1", CRYPTO_KEY);
        String newPw = CryptoUtilTest.encryptLikeCryptoJsPassphrase("NewSecret@2", CRYPTO_KEY);
        mockMvc.perform(patch("/account/password")
                        .header("Authorization", "Bearer " + newToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "currentPassword", wrongCurr,
                                "newPassword", newPw
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("not ok"))
                .andExpect(jsonPath("$.message").value("Current password is incorrect"));

        // Valid current password updates password
        String validCurr = CryptoUtilTest.encryptLikeCryptoJsPassphrase("Secret@1", CRYPTO_KEY);
        mockMvc.perform(patch("/account/password")
                        .header("Authorization", "Bearer " + newToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "currentPassword", validCurr,
                                "newPassword", newPw
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
        assertTrue(passwordEncoder.matches("NewSecret@2", user.getPassword()));

        // Update profile picture
        mockMvc.perform(patch("/account/profile-picture")
                        .header("Authorization", "Bearer " + newToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "profilePicture", "data:image/jpeg;base64,avatar123"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.data.profilePicture").value("data:image/jpeg;base64,avatar123"));
    }

    @Test
    void forgotPasswordOtpResetFlowWorks() throws Exception {
        User user = new User(10L, "resetuser", "reset@example.com", passwordEncoder.encode("OldPass@1"), "Reset User", 1000L);
        user.setId("doc-reset");

        when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("reset@example.com")).thenReturn(Optional.of(user));
        doNothing().when(emailService).sendPasswordResetOtpEmail(eq("reset@example.com"), anyString());

        // Unknown email returns helpful not ok
        mockMvc.perform(post("/forgot_password/send_otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "unknown@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("not ok"))
                .andExpect(jsonPath("$.message").value("No account found with this email"));

        // Send OTP to registered email
        mockMvc.perform(post("/forgot_password/send_otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "reset@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));

        ArgumentCaptor<String> otpCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendPasswordResetOtpEmail(eq("reset@example.com"), otpCaptor.capture());
        String otp = otpCaptor.getValue();

        // Wrong OTP fails verify
        mockMvc.perform(post("/forgot_password/verify_otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "reset@example.com",
                                "otp", "000000"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("not ok"));

        // Valid OTP verifies
        mockMvc.perform(post("/forgot_password/verify_otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "reset@example.com",
                                "otp", otp
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));

        // Reset password updates hashed password & consumes OTP
        String encryptedNew = CryptoUtilTest.encryptLikeCryptoJsPassphrase("FreshPass@9", CRYPTO_KEY);
        mockMvc.perform(post("/forgot_password/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "reset@example.com",
                                "otp", otp,
                                "newPassword", encryptedNew
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
        assertTrue(passwordEncoder.matches("FreshPass@9", user.getPassword()));

        // Reusing consumed OTP fails
        mockMvc.perform(post("/forgot_password/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "reset@example.com",
                                "otp", otp,
                                "newPassword", encryptedNew
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("not ok"));
    }
}
