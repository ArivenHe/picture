package com.example.picturebed.dto;

import java.time.LocalDateTime;

public record ImageRecordResponse(
        Long id,
        String studentId,
        String originalFilename,
        String imageUrl,
        String accessUrl,
        String voucherCode,
        String contentType,
        Long fileSize,
        LocalDateTime uploadedAt
) {
}
