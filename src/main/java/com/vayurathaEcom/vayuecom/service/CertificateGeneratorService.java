package com.vayurathaEcom.vayuecom.service;

public interface CertificateGeneratorService {
    String generateAndUploadCertificate(String studentName, String courseName, String enrollmentId, String completionDate);
}