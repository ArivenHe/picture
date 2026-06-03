package com.example.picturebed.controller;

import com.example.picturebed.dto.ImageArchiveRequest;
import com.example.picturebed.dto.ImageBatchDeleteRequest;
import com.example.picturebed.dto.ImageRecordResponse;
import com.example.picturebed.service.AdminAuthService;
import com.example.picturebed.service.ImageService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/images")
public class AdminImageController {

    private static final DateTimeFormatter ARCHIVE_NAME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final ImageService imageService;
    private final AdminAuthService adminAuthService;
    private final String publicBaseUrl;

    public AdminImageController(ImageService imageService,
                                AdminAuthService adminAuthService,
                                @Value("${app.storage.public-base-url:}") String publicBaseUrl) {
        this.imageService = imageService;
        this.adminAuthService = adminAuthService;
        this.publicBaseUrl = publicBaseUrl;
    }

    @GetMapping
    public List<ImageRecordResponse> listImages(@RequestHeader(AdminAuthService.ADMIN_PASSWORD_HEADER) String password,
                                                HttpServletRequest request) {
        adminAuthService.validatePassword(password);
        return imageService.listImages().stream()
                .map(image -> ImageController.enrichWithAccessUrl(image, request, publicBaseUrl))
                .toList();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteImage(@RequestHeader(AdminAuthService.ADMIN_PASSWORD_HEADER) String password,
                                            @PathVariable Long id) {
        adminAuthService.validatePassword(password);
        imageService.deleteImageById(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/delete-batch")
    public ResponseEntity<Map<String, Integer>> deleteImages(@RequestHeader(AdminAuthService.ADMIN_PASSWORD_HEADER) String password,
                                                             @RequestBody ImageBatchDeleteRequest request) {
        adminAuthService.validatePassword(password);
        int deletedCount = imageService.deleteImagesByIds(request.ids());
        return ResponseEntity.ok(Map.of("deletedCount", deletedCount));
    }

    @PostMapping("/archive")
    public ResponseEntity<byte[]> downloadArchive(@RequestHeader(AdminAuthService.ADMIN_PASSWORD_HEADER) String password,
                                                  @RequestBody ImageArchiveRequest request) {
        adminAuthService.validatePassword(password);
        byte[] archive = imageService.buildArchive(request.ids());
        String filename = "picture-bed-" + LocalDateTime.now().format(ARCHIVE_NAME_FORMATTER) + ".zip";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(archive);
    }
}
