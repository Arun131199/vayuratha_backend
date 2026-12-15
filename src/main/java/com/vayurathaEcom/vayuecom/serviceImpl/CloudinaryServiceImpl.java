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
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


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

    // What browsers really send: .mov is video/quicktime
    private static final Set<String> PRODUCT_VIDEO_TYPES = Set.of("video/mp4", "video/quicktime", "video/webm");
    private static final long MAX_PRODUCT_VIDEO_SIZE = 50L * 1024 * 1024;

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
            throw new RuntimeException("The file could not be uploaded. Please try again", e);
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
    public void validateVideo(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("The video file is empty. Please choose another video");
        }
        String type = file.getContentType();
        if (type == null || !PRODUCT_VIDEO_TYPES.contains(type.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Only MP4, MOV and WEBM videos are allowed");
        }
        if (file.getSize() > MAX_PRODUCT_VIDEO_SIZE) {
            throw new IllegalArgumentException("The video is too large. Please choose a video up to 50 MB");
        }
    }

    @Override
    public String uploadVideo(MultipartFile file, String folder) {
        validateVideo(file);
        try {
            Map<?, ?> result = cloudinary.uploader().upload(file.getBytes(), ObjectUtils.asMap(
                    "folder", "vayuratha/" + folder,
                    "resource_type", "video"));
            String url = (String) result.get("secure_url");
            log.info("Video uploaded to Cloudinary: {}", url);
            return url;
        } catch (Exception e) {
            throw new RuntimeException("The video could not be uploaded. Please try again", e);
        }
    }

    /** Cloudinary keeps videos apart from images, so deleteFile cannot remove them. */
    @Override
    public void deleteVideo(String url) {
        String publicId = extractPublicId(url);
        if (publicId == null) return;
        try {
            cloudinary.uploader().destroy(publicId, ObjectUtils.asMap("resource_type", "video", "invalidate", true));
            log.info("Video deleted from Cloudinary: {}", publicId);
        } catch (Exception e) {
            log.error("Cloudinary video delete failed: {}", publicId, e);
        }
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
            throw new RuntimeException("The certificate could not be uploaded. Please try again", e);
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
                            "type",
                            PRIVATE,
                            "use_filename",
                            false,
                            "unique_filename",
                            true
                    );

            Map<?, ?> result = cloudinary.uploader().upload(file.getBytes(), params);
            String url = (String) result.get("secure_url");
            log.info("Private document uploaded to {}", folder);
            return withoutSignature(url);
        } catch (IOException e) {
            log.error("Document upload failed", e);
            throw new RuntimeException("The document could not be uploaded. Please try again", e);
        }
    }

    // Cloudinary delivery types: "upload" opens for anyone with the link, "authenticated" does not
    private static final String PUBLIC = "upload";
    private static final String PRIVATE = "authenticated";
    private static final Pattern DOCUMENT_URL =
            Pattern.compile("/raw/(" + PUBLIC + "|" + PRIVATE + ")/(?:s--[^/]+--/)?(?:v\\d+/)?(.+)$");
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    /** The signature in a private address works like a key, so it is never stored or sent to a browser. */
    private static String withoutSignature(String url) {
        return url.replaceFirst("/s--[^/]+--/", "/");
    }

    private static Matcher documentUrl(String url) {
        Matcher m = DOCUMENT_URL.matcher(url == null ? "" : url);
        if (!m.find()) throw new IllegalArgumentException("This document could not be opened");
        return m;
    }

    @Override
    public byte[] readDocument(String url) {
        Matcher m = documentUrl(url);
        String publicId = m.group(2);
        // The stored address can be older than the document's current type
        byte[] data = download(publicId, PRIVATE);
        return data != null ? data : download(publicId, PUBLIC);
    }

    private byte[] download(String publicId, String type) {
        try {
            String link = cloudinary.privateDownload(publicId, "", ObjectUtils.asMap(
                    "resource_type", "raw",
                    "type", type,
                    "expires_at", Instant.now().getEpochSecond() + 60));
            HttpResponse<byte[]> res = http.send(
                    HttpRequest.newBuilder(URI.create(link)).timeout(Duration.ofSeconds(30)).build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            if (res.statusCode() == 404) return null;
            if (res.statusCode() != 200) throw new IOException("Cloudinary answered " + res.statusCode());
            return res.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("The document could not be opened. Please try again", e);
        } catch (Exception e) {
            throw new RuntimeException("The document could not be opened. Please try again", e);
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
