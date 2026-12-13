package com.lostgifts.server.service;

import com.lostgifts.server.config.AppProperties;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * Sends transactional OTP verification emails via SMTP.
 */
@Service
public class EmailService {

    private final JavaMailSender mailSender;
    private final AppProperties properties;

    public EmailService(JavaMailSender mailSender, AppProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    public void sendOtpEmail(String receiverEmail, String otp) {
        sendPlainTextEmail(
                receiverEmail,
                properties.getMail().getOtpSubject(),
                "Your Lost Gifts OTP is " + otp
        );
    }

    public void sendPasswordResetOtpEmail(String receiverEmail, String otp) {
        sendPlainTextEmail(
                receiverEmail,
                "Lost Gifts Password Reset OTP",
                "Your Lost Gifts password reset OTP is " + otp + ". It expires in "
                        + properties.getOtpExpirationMinutes() + " minutes."
        );
    }

    private void sendPlainTextEmail(String receiverEmail, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        if (StringUtils.hasText(properties.getMail().getFrom())) {
            message.setFrom(properties.getMail().getFrom());
        }
        message.setTo(receiverEmail);
        message.setSubject(subject);
        message.setText(body);
        mailSender.send(message);
    }
}
