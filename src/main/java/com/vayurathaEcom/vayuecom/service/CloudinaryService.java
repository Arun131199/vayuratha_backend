package com.vayurathaEcom.vayuecom.service;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface CloudinaryService {
    String uploadFile(MultipartFile file, String folder);
    List<String> uploadFiles(List<MultipartFile> files, String folder);
    String uploadDocument(MultipartFile file, String folder);
    /** Reads a private document. Null when Cloudinary no longer has it. */
    byte[] readDocument(String url);
    String uploadVideo(MultipartFile file, String folder);
    void validateVideo(MultipartFile file);
    void deleteVideo(String url);
    void deleteFile(String publicId);
    void deleteFiles(List<String> publicIds);
    String uploadBytes(byte[] data, String folder, String publicId);
}
