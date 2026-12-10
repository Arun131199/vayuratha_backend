package com.vayurathaEcom.vayuecom.service.jobs;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.storage.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.concurrent.TimeUnit;

@Service
public class GcsResumeStorageService {

    private final Storage storage;
    private final String bucketName;

    public GcsResumeStorageService(
            @Value("${gcp.storage.bucket-name}") String bucketName,
            @Value("${gcp.storage.credentials-location:#{null}}") Resource credentialsResource
    ) throws IOException {
        this.bucketName = bucketName;
        StorageOptions.Builder builder = StorageOptions.newBuilder();
        if (credentialsResource != null && credentialsResource.exists()) {
            try (InputStream in = credentialsResource.getInputStream()) {
                builder.setCredentials(GoogleCredentials.fromStream(in));
            }
        }
        this.storage = builder.build().getService();
    }

    public void uploadPdfResume(String objectName, MultipartFile resumePdf) {
        try {
            BlobId blobId = BlobId.of(bucketName, objectName);
            BlobInfo blobInfo = BlobInfo.newBuilder(blobId)
                    .setContentType("application/pdf")
                    .setContentDisposition("inline; filename=\"" + safeName(resumePdf.getOriginalFilename()) + "\"")
                    .build();

            storage.createFrom(blobInfo, resumePdf.getInputStream());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to upload resume to Google Cloud Storage");
        }
    }

    public String generateSignedViewUrl(String objectName) {
        try {
            BlobInfo blobInfo = BlobInfo.newBuilder(BlobId.of(bucketName, objectName)).build();
            URL signedUrl = storage.signUrl(
                    blobInfo,
                    15,
                    TimeUnit.MINUTES,
                    Storage.SignUrlOption.withV4Signature()
            );
            return signedUrl.toString();
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to generate resume view link");
        }
    }

    private String safeName(String name) {
        if (name == null || name.isBlank()) return "resume.pdf";
        return name.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}