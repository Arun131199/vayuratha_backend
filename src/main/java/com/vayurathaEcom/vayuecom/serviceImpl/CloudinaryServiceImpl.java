package com.vayurathaEcom.vayuecom.serviceImpl;

import com.cloudinary.Cloudinary;
import com.cloudinary.Transformation;
import com.cloudinary.utils.ObjectUtils;
import com.vayurathaEcom.vayuecom.service.CloudinaryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;


@Slf4j
@Service
@RequiredArgsConstructor
public class CloudinaryServiceImpl implements CloudinaryService {

    private final Cloudinary cloudinary;

    private static final Set<String> ALLOWED_IMAGE_TYPES=Set.of(
            "image/jpeg", "image/jpg",
            "image/png",  "image/webp",
            "image/gif"
    );

    private static final Set<String> ALLOWED_VIDEO_TYPES=Set.of(
            "video/mp4", "video/avi",
            "video/mov", "video/mkv"
    );

    private static final long MAX_IMAGE_SIZE = 15 * 1024 * 1024; // 15MB
    private static final long MAX_VIDEO_SIZE = 100 * 1024 * 1024; // 100MB


    @Override
    public String uploadFile(MultipartFile file, String folder) {
        validateFile(file);
        try{
            String contentType=file.getContentType();
            boolean isVideo=isVideo(contentType);

            Map<String, Object> params =
                    buildUploadParams(
                            folder, isVideo);

            Map<?, ?> result = cloudinary.uploader()
                    .upload(file.getBytes(), params);

            String url = (String) result
                    .get("secure_url");

            log.info("Uploaded to Cloudinary: {}",
                    url);

            return url;
        }catch (IOException e){
            throw new RuntimeException(
                    "Cloudinary upload failed: " +
                            e.getMessage());
        }
    }

    @Override
    public List<String> uploadFiles(List<MultipartFile> files, String folder) {
        if (files == null || files.isEmpty()) {
            return Collections.emptyList();
        }

        List<String> urls = new ArrayList<>();
        for (MultipartFile file : files) {
            try {
                String url = uploadFile(file, folder);
                urls.add(url);
            } catch (Exception e) {
                log.error(
                        "Failed to upload file {}: {}",
                        file.getOriginalFilename(),
                        e.getMessage());
            }
        }

        return urls;
    }

    @Override
    public void deleteFile(String publicId) {
        if (publicId == null ||
                publicId.isBlank()) return;

        try {
            cloudinary.uploader().destroy(
                    publicId,
                    ObjectUtils.emptyMap());
            log.info("Deleted from Cloudinary: {}",
                    publicId);
        } catch (IOException e) {
            log.error(
                    "Cloudinary delete failed: {}",
                    e.getMessage());
        }
    }

    @Override
    public void deleteFiles(List<String> publicIds) {
        if (publicIds == null ||
                publicIds.isEmpty()) return;

        for (String publicId : publicIds) {
            deleteFile(publicId);
        }
    }

    @Override
    public String uploadBytes(byte[] data, String folder, String publicId) {
        try {
            Map<String, Object> params = ObjectUtils.asMap(
                    "folder", folder,
                    "public_id", publicId,
                    "resource_type", "raw",
                    "overwrite", true
            );

            Map<?, ?> result = cloudinary.uploader().upload(data, params);
            String url = (String) result.get("secure_url");

            log.info("Certificate uploaded to Cloudinary: {}", url);
            return url;
        } catch (IOException e) {
            throw new RuntimeException("Certificate upload failed: " + e.getMessage());
        }
    }

    @Override
    public String uploadDocument(MultipartFile file,String folder) {
        if (file == null || file.isEmpty()) {
            throw new RuntimeException(
                    "Document file is empty"
            );
        }
        String contentType = file.getContentType();
        if (contentType == null) {
            throw new RuntimeException(
                    "Unknown document type"
            );
        }
        Set<String> allowedTypes = Set.of(
                "application/pdf",
                "image/jpeg",
                "image/jpg",
                "image/png"
        );
        if (!allowedTypes.contains(contentType)) {
            throw new RuntimeException(
                    "Only PDF, JPG and PNG documents are allowed"
            );
        }
        // 10 MB maximum
        long maxSize = 10 * 1024 * 1024;

        if (file.getSize() > maxSize) {
            throw new RuntimeException(
                    "Document size cannot exceed 10 MB"
            );
        }
        try {
            String originalName =file.getOriginalFilename();

            if (originalName == null) {
                originalName = "document";
            }
            String cleanName = originalName.replaceAll("[^a-zA-Z0-9._-]", "_");

            String publicId = System.currentTimeMillis() + "_"
                            + UUID.randomUUID()
                            .toString()
                            .substring(0, 8);

            Map<String, Object> params = ObjectUtils.asMap(
                            "folder",
                            "vayuratha/" + folder,
                            "public_id",
                            publicId,
                            "resource_type",
                            "raw",
                            "use_filename",
                            false,
                            "unique_filename",
                            true
                    );

            Map<?, ?> result = cloudinary.uploader().upload(file.getBytes(), params);
            String url = (String) result.get("secure_url");
            log.info("Document uploaded successfully: {}", url);
            return url;
        } catch (IOException e) {
            log.error("Document upload failed", e);
            throw new RuntimeException("Failed to upload document: " + e.getMessage());
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new RuntimeException(
                    "File is empty");
        }

        String contentType = file.getContentType();
        if (contentType == null) {
            throw new RuntimeException(
                    "Unknown file type");
        }

        boolean isImage = isImage(contentType);
        boolean isVideo = isVideo(contentType);

        if (!isImage && !isVideo) {
            throw new RuntimeException(
                    "Only images (jpg,png,webp) " +
                            "and videos (mp4,avi,mov) allowed");
        }

        // Size check
        if (isImage &&
                file.getSize() > MAX_IMAGE_SIZE) {
            throw new RuntimeException(
                    "Image size exceeds 5MB limit");
        }
        if (isVideo &&
                file.getSize() > MAX_VIDEO_SIZE) {
            throw new RuntimeException(
                    "Video size exceeds 50MB limit");
        }
    }

    private Map<String, Object> buildUploadParams(
            String folder,
            boolean isVideo) {

        Map<String, Object> params = new HashMap<>();

        // Folder
        params.put("folder", "vayuratha/" + folder);

        if (isVideo) {
            // Video params
            params.put("resource_type", "video");
            params.put("quality", "auto");
        } else {
            // Image params
            params.put("resource_type", "image");
            params.put("quality", "auto");
            params.put("fetch_format", "auto");
            params.put("transformation",
                    new Transformation<>()
                            .width(1920)
                            .height(1080)
                            .crop("limit"));
        }

        return params;
    }

    public String extractPublicId(String url) {
        if (url == null || url.isBlank())
            return null;
        try {

            String[] parts = url.split("/upload/");
            if (parts.length < 2) return null;
            String withVersion = parts[1];

            String withoutVersion =
                    withVersion.replaceFirst(
                            "v\\d+/", "");
            // Extension remove
            int dotIndex =
                    withoutVersion.lastIndexOf(".");
            return dotIndex > 0
                    ? withoutVersion.substring(
                    0, dotIndex)
                    : withoutVersion;
        } catch (Exception e) {
            log.error(
                    "Public ID extract failed: {}",
                    url);
            return null;
        }
    }

    private boolean isImage(String contentType) {
        return ALLOWED_IMAGE_TYPES
                .contains(contentType);
    }

    private boolean isVideo(String contentType) {
        return ALLOWED_VIDEO_TYPES
                .contains(contentType);
    }
}
