package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.service.EmailService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;


@Service
@RequiredArgsConstructor
public class EmailServiceImpl implements EmailService {

    private final JavaMailSender javaMailSender;

    @Value("${spring.mail.username}")
    private String debugMailUsername;

    @Value("${spring.mail.password}")
    private String debugMailPassword;

    @PostConstruct
    public void debugMailConfig() {
        System.out.println("=== MAIL CONFIG DEBUG ===");
        System.out.println("Username: [" + debugMailUsername + "]");
        System.out.println("Password length: " + (debugMailPassword != null ? debugMailPassword.length() : "NULL"));
        System.out.println("Password first 2: [" + (debugMailPassword != null && debugMailPassword.length() >= 2 ? debugMailPassword.substring(0, 2) : "N/A") + "]");
        System.out.println("Password last 2: [" + (debugMailPassword != null && debugMailPassword.length() >= 2 ? debugMailPassword.substring(debugMailPassword.length() - 2) : "N/A") + "]");
        System.out.println("=========================");
    }

    @Override
    public void sendEmail(String toEmail, String otp) {
        SimpleMailMessage message=new SimpleMailMessage();
        message.setTo(toEmail);
        message.setSubject("Vayuratha-Your OTP code");
        message.setText("Your OTP for verification is " + otp + ". It is valid for 60 Seconds. Do not share this with anyone.");
        javaMailSender.send(message);
    }

    @Override
    public void sendEmail(String toEmail, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(toEmail);
        message.setSubject(subject);
        message.setText(body);
        javaMailSender.send(message);
    }

    @Override
    public void sendEmailWithAttachment(String toEmail, String subject, String body, byte[] attachment, String attachmentName) {
        try {
            jakarta.mail.internet.MimeMessage mimeMessage = javaMailSender.createMimeMessage();
            org.springframework.mail.javamail.MimeMessageHelper helper =
                    new org.springframework.mail.javamail.MimeMessageHelper(mimeMessage, true);

            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(body);
            helper.addAttachment(attachmentName, new org.springframework.core.io.ByteArrayResource(attachment));

            javaMailSender.send(mimeMessage);
        } catch (Exception e) {
            throw new RuntimeException("Failed to send email with attachment: " + e.getMessage(), e);
        }
    }

    @Override
    public void sendHtmlEmail(String toEmail, String subject, String htmlBody) {
        try {
            jakarta.mail.internet.MimeMessage mimeMessage = javaMailSender.createMimeMessage();
            org.springframework.mail.javamail.MimeMessageHelper helper =
                    new org.springframework.mail.javamail.MimeMessageHelper(mimeMessage, false, "UTF-8");
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(htmlBody, true); // true = HTML
            javaMailSender.send(mimeMessage);
        } catch (Exception e) {
            throw new RuntimeException("Failed to send email: " + e.getMessage(), e);
        }
    }

}