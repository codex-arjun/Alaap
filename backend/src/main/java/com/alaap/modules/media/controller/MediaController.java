package com.alaap.modules.media.controller;

import com.alaap.common.ApiResponse;
import com.alaap.modules.media.service.MediaStorageService;
import com.alaap.modules.media.service.MediaStorageService.UploadResult;
import com.alaap.security.AlaapPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/media")
@RequiredArgsConstructor
@Tag(name = "Media Storage", description = "Upload and download encrypted media blobs and avatars via MinIO/S3")
public class MediaController {

    private final MediaStorageService storageService;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload an encrypted media attachment or avatar")
    public ResponseEntity<ApiResponse<UploadResult>> upload(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @RequestParam(defaultValue = "chat") String category,
            @RequestPart("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(storageService.upload(principal.id(), category, file)));
    }

    @GetMapping("/**")
    @Operation(summary = "Stream a stored media blob")
    public ResponseEntity<InputStreamResource> download(HttpServletRequest request) {
        String path = request.getRequestURI();
        String key = path.substring("/api/v1/media/".length());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_OCTET_STREAM_VALUE)
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=86400")
                .body(new InputStreamResource(storageService.download(key)));
    }
}
