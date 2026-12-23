package com.alaap.modules.media.service;

import com.alaap.common.ApiException;
import com.alaap.config.StorageProperties;
import com.alaap.security.CryptoUtils;
import io.minio.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class MediaStorageService {

    private static final long MAX_FILE_BYTES = 50L * 1024 * 1024;
    private static final Set<String> ALLOWED_MIME_PREFIXES = Set.of(
            "image/", "video/", "audio/", "application/pdf",
            "application/octet-stream", "application/zip",
            "application/vnd.openxmlformats-officedocument", "text/plain"
    );

    private final StorageProperties storageProps;
    private volatile MinioClient minioClient;

    public record UploadResult(
            String objectKey,
            String mimeType,
            long fileSize,
            String sha256Checksum,
            String url
    ) {}

    public UploadResult upload(UUID ownerId, String category, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("EMPTY_FILE", "File must not be empty");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw ApiException.badRequest("FILE_TOO_LARGE", "Maximum file size is 50 MB");
        }
        String mime = file.getContentType() != null ? file.getContentType().toLowerCase() : "application/octet-stream";
        boolean allowed = ALLOWED_MIME_PREFIXES.stream().anyMatch(mime::startsWith);
        if (!allowed) {
            throw ApiException.badRequest("UNSUPPORTED_MEDIA_TYPE", "File type is not permitted: " + mime);
        }

        String safeCategory = switch (category == null ? "chat" : category.toLowerCase()) {
            case "avatar", "voice", "document", "image", "video" -> category.toLowerCase();
            default -> "chat";
        };
        String objectKey = safeCategory + "/" + ownerId + "/" + UUID.randomUUID() + "-" + CryptoUtils.randomHex(4);

        try {
            MinioClient client = getOrInitClient();
            ensureBucket(client);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            try (InputStream is = file.getInputStream();
                 DigestInputStream dis = new DigestInputStream(is, md)) {
                client.putObject(PutObjectArgs.builder()
                        .bucket(storageProps.bucket())
                        .object(objectKey)
                        .stream(dis, file.getSize(), -1)
                        .contentType(mime)
                        .build());
            }
            String checksum = HexFormat.of().formatHex(md.digest());
            String downloadUrl = "/api/v1/media/" + objectKey;
            return new UploadResult(objectKey, mime, file.getSize(), checksum, downloadUrl);
        } catch (ApiException e) {
            throw e;
        } catch (Exception ex) {
            log.error("Media upload failed for key {}", objectKey, ex);
            throw ApiException.badRequest("STORAGE_ERROR", "Unable to store media file. Verify object storage is running.");
        }
    }

    public InputStream download(String objectKey) {
        if (objectKey == null || objectKey.isBlank() || objectKey.contains("..")) {
            throw ApiException.badRequest("INVALID_KEY", "Invalid media key");
        }
        try {
            return getOrInitClient().getObject(GetObjectArgs.builder()
                    .bucket(storageProps.bucket())
                    .object(objectKey)
                    .build());
        } catch (Exception ex) {
            throw ApiException.notFound("MEDIA_NOT_FOUND", "Requested media object was not found");
        }
    }

    private MinioClient getOrInitClient() {
        if (minioClient == null) {
            synchronized (this) {
                if (minioClient == null) {
                    if (storageProps.accessKey() == null || storageProps.accessKey().isBlank()) {
                        throw ApiException.badRequest("STORAGE_NOT_CONFIGURED", "Object storage credentials are not configured");
                    }
                    minioClient = MinioClient.builder()
                            .endpoint(storageProps.endpoint())
                            .credentials(storageProps.accessKey(), storageProps.secretKey())
                            .build();
                }
            }
        }
        return minioClient;
    }

    private void ensureBucket(MinioClient client) throws Exception {
        boolean exists = client.bucketExists(BucketExistsArgs.builder().bucket(storageProps.bucket()).build());
        if (!exists) {
            client.makeBucket(MakeBucketArgs.builder().bucket(storageProps.bucket()).build());
        }
    }
}
