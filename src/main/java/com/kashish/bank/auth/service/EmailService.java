
package com.kashish.bank.auth.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String senderEmail;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    // =====================================================
    // SEND TEMPORARY PASSWORD EMAIL
    // =====================================================

    public void sendCustomerTemporaryPassword(
            String recipientEmail,
            String customerName,
            String temporaryPassword) {

        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(senderEmail);
        message.setTo(recipientEmail);
        message.setSubject("BankFlow - Your Temporary Password");

        message.setText(
                "Hello " + customerName + ",\n\n"
                + "Welcome to BankFlow!\n\n"
                + "Your BankFlow customer account has been created "
                + "by the administrator.\n\n"
                + "Your temporary password is:\n"
                + temporaryPassword + "\n\n"
                + "This password is provided for your initial account setup. "
                + "It cannot be used to log in before email verification.\n\n"
                + "You will receive a separate email containing your "
                + "email verification OTP.\n\n"
                + "After OTP verification, you can set your own login password.\n\n"
                + "For your security, do not share this password with anyone.\n\n"
                + "Regards,\n"
                + "BankFlow Team"
        );

        mailSender.send(message);
    }

    // =====================================================
    // SEND OTP EMAIL
    // =====================================================

    public void sendCustomerOtp(
            String recipientEmail,
            String customerName,
            String otp) {

        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(senderEmail);
        message.setTo(recipientEmail);
        message.setSubject("BankFlow - Verify Your Email");

        message.setText(
                "Hello " + customerName + ",\n\n"
                + "Welcome to BankFlow!\n\n"
                + "Your email verification OTP is: "
                + otp + "\n\n"
                + "This OTP is valid for 5 minutes. "
                + "Do not share it with anyone.\n\n"
                + "After verification, you can set your BankFlow login password.\n\n"
                + "Regards,\n"
                + "BankFlow Team"
        );

        mailSender.send(message);
    }
}
