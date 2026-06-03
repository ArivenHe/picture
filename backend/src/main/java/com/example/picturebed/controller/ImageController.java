package com.example.picturebed.controller;

import com.example.picturebed.dto.ImageRecordResponse;
import com.example.picturebed.service.ImageService;
import com.example.picturebed.util.UrlUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotBlank;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/images")
public class ImageController {

    private static final String DEVICE_ID_HEADER = "X-Device-Id";

    private final ImageService imageService;
    private final String publicBaseUrl;

    public ImageController(ImageService imageService,
                           @Value("${app.storage.public-base-url:}") String publicBaseUrl) {
        this.imageService = imageService;
        this.publicBaseUrl = publicBaseUrl;
    }

    @GetMapping
    public List<ImageRecordResponse> listImages(HttpServletRequest request) {
        return imageService.listImages().stream()
                .map(image -> hideVoucher(enrichWithAccessUrl(image, request, publicBaseUrl)))
                .toList();
    }

    @PostMapping("/upload")
    public ImageRecordResponse uploadImage(@RequestParam("file") MultipartFile file,
                                           @RequestParam("studentId") @NotBlank String studentId,
                                           @RequestHeader(value = DEVICE_ID_HEADER, required = false) String deviceId,
                                           HttpServletRequest request) {
        return enrichWithAccessUrl(
                imageService.saveImage(file, studentId, resolveClientIp(request), deviceId),
                request,
                publicBaseUrl
        );
    }

    public static ImageRecordResponse enrichWithAccessUrl(ImageRecordResponse imageRecordResponse,
                                                          HttpServletRequest request,
                                                          String publicBaseUrl) {
        String accessUrl = UrlUtils.joinUrl(publicBaseUrl, imageRecordResponse.imageUrl());
        if (!accessUrl.startsWith("http://") && !accessUrl.startsWith("https://")) {
            accessUrl = ServletUriComponentsBuilder.fromRequestUri(request)
                    .replacePath(imageRecordResponse.imageUrl())
                    .replaceQuery(null)
                    .build()
                    .toUriString();
        }

        return new ImageRecordResponse(
                imageRecordResponse.id(),
                imageRecordResponse.studentId(),
                imageRecordResponse.originalFilename(),
                imageRecordResponse.imageUrl(),
                accessUrl,
                imageRecordResponse.voucherCode(),
                imageRecordResponse.contentType(),
                imageRecordResponse.fileSize(),
                imageRecordResponse.uploadedAt()
        );
    }

    private ImageRecordResponse hideVoucher(ImageRecordResponse imageRecordResponse) {
        return new ImageRecordResponse(
                imageRecordResponse.id(),
                imageRecordResponse.studentId(),
                imageRecordResponse.originalFilename(),
                imageRecordResponse.imageUrl(),
                imageRecordResponse.accessUrl(),
                null,
                imageRecordResponse.contentType(),
                imageRecordResponse.fileSize(),
                imageRecordResponse.uploadedAt()
        );
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }

        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }

        return request.getRemoteAddr();
    }
}
