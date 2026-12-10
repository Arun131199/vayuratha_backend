package com.vayurathaEcom.vayuecom.service;

public interface EmailService {
    void sendEmail(String toEmail,String otp);
    void sendEmail(String toEmail, String subject, String body);
    void sendEmailWithAttachment(String toEmail, String subject, String body, byte[] attachment, String attachmentName);
    void sendHtmlEmail(String toEmail, String subject, String htmlBody);
}
