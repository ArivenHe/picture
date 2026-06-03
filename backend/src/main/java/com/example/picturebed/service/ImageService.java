package com.example.picturebed.service;

import com.example.picturebed.dto.ImageRecordResponse;
import com.example.picturebed.entity.ImageRecord;
import com.example.picturebed.repository.ImageRecordRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
public class ImageService {

    private static final DateTimeFormatter VOUCHER_DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private static final Map<String, String> CONTENT_TYPE_TO_EXTENSION = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/gif", ".gif",
            "image/webp", ".webp",
            "image/bmp", ".bmp"
    );

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "image/gif",
            "image/webp",
            "image/bmp"
    );

    private final ImageRecordRepository imageRecordRepository;
    private final Path storageLocation;
    private final long maxFileSizeBytes;
    private final long maxDailyUploadsPerSource;

    public ImageService(ImageRecordRepository imageRecordRepository,
                        @Value("${app.storage.location}") String storageLocation,
                        @Value("${app.upload.max-file-size-bytes:10485760}") long maxFileSizeBytes,
                        @Value("${app.upload.max-daily-uploads-per-source:5}") long maxDailyUploadsPerSource) {
        this.imageRecordRepository = imageRecordRepository;
        this.storageLocation = Paths.get(storageLocation).toAbsolutePath().normalize();
        this.maxFileSizeBytes = maxFileSizeBytes;
        this.maxDailyUploadsPerSource = maxDailyUploadsPerSource;
    }

    public ImageRecordResponse saveImage(MultipartFile file, String studentId, String uploaderIp, String deviceId) {
        validateFile(file);
        String normalizedStudentId = normalizeStudentId(studentId);
        String normalizedUploaderIp = normalizeUploaderIp(uploaderIp);
        String normalizedDeviceId = normalizeDeviceId(deviceId);
        validateUploadQuota(normalizedUploaderIp, normalizedDeviceId);
        String safeOriginalFilename = resolveOriginalFilename(file);
        String extension = resolveExtension(file, safeOriginalFilename);
        Path destination = null;

        try {
            Files.createDirectories(storageLocation);
            String storedFilename = UUID.randomUUID() + extension;
            destination = storageLocation.resolve(storedFilename).normalize();

            if (!destination.startsWith(storageLocation)) {
                throw new IllegalArgumentException("非法的文件路径");
            }

            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, destination, StandardCopyOption.REPLACE_EXISTING);
            }

            ImageRecord imageRecord = new ImageRecord();
            imageRecord.setStudentId(normalizedStudentId);
            imageRecord.setOriginalFilename(safeOriginalFilename);
            imageRecord.setStoredFilename(storedFilename);
            imageRecord.setImageUrl("/uploads/" + storedFilename);
            imageRecord.setVoucherCode(generateVoucherCode());
            imageRecord.setContentType(file.getContentType());
            imageRecord.setUploaderIp(normalizedUploaderIp);
            imageRecord.setDeviceId(normalizedDeviceId);
            imageRecord.setFileSize(file.getSize());
            imageRecord.setUploadedAt(LocalDateTime.now());

            ImageRecord savedRecord = imageRecordRepository.save(imageRecord);
            return toResponse(savedRecord);
        } catch (IOException exception) {
            throw new IllegalStateException("图片保存失败，请稍后重试", exception);
        } catch (RuntimeException exception) {
            deleteSilently(destination);
            throw exception;
        }
    }

    public List<ImageRecordResponse> listImages() {
        return imageRecordRepository.findAllByOrderByUploadedAtDesc().stream()
                .map(this::toResponse)
                .toList();
    }

    public void deleteImageById(Long id) {
        ImageRecord imageRecord = imageRecordRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("图片记录不存在"));

        Path imagePath = storageLocation.resolve(imageRecord.getStoredFilename()).normalize();
        if (imagePath.startsWith(storageLocation)) {
            deleteSilently(imagePath);
        }

        imageRecordRepository.delete(imageRecord);
    }

    public int deleteImagesByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new IllegalArgumentException("请选择要删除的图片");
        }

        List<ImageRecord> records = imageRecordRepository.findByIdInOrderByUploadedAtDesc(ids);
        if (records.isEmpty()) {
            throw new IllegalArgumentException("没有找到可删除的图片");
        }

        for (ImageRecord record : records) {
            Path imagePath = storageLocation.resolve(record.getStoredFilename()).normalize();
            if (imagePath.startsWith(storageLocation)) {
                deleteSilently(imagePath);
            }
        }

        imageRecordRepository.deleteAll(records);
        return records.size();
    }

    public byte[] buildArchive(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new IllegalArgumentException("请选择要打包的图片");
        }

        List<ImageRecord> records = imageRecordRepository.findByIdInOrderByUploadedAtDesc(ids);
        if (records.isEmpty()) {
            throw new IllegalArgumentException("没有可打包的图片");
        }

        List<ImageRecord> archivedRecords = new ArrayList<>();
        try (ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
             ZipOutputStream zipOutputStream = new ZipOutputStream(byteArrayOutputStream)) {
            byte[] buffer = new byte[8192];

            for (ImageRecord record : records) {
                Path imagePath = storageLocation.resolve(record.getStoredFilename()).normalize();
                if (!imagePath.startsWith(storageLocation) || !Files.exists(imagePath)) {
                    continue;
                }

                archivedRecords.add(record);
                ZipEntry zipEntry = new ZipEntry(buildArchiveEntryName(record));
                zipOutputStream.putNextEntry(zipEntry);

                try (InputStream inputStream = Files.newInputStream(imagePath)) {
                    int read;
                    while ((read = inputStream.read(buffer)) != -1) {
                        zipOutputStream.write(buffer, 0, read);
                    }
                }

                zipOutputStream.closeEntry();
            }

            zipOutputStream.finish();

            if (archivedRecords.isEmpty()) {
                throw new IllegalArgumentException("所选图片文件不存在，无法打包");
            }

            return byteArrayOutputStream.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("压缩包生成失败，请稍后重试", exception);
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请先选择要上传的图片");
        }

        if (!ALLOWED_CONTENT_TYPES.contains(file.getContentType())) {
            throw new IllegalArgumentException("仅支持 JPG、PNG、GIF、WEBP、BMP 图片格式");
        }

        if (file.getSize() > maxFileSizeBytes) {
            throw new IllegalArgumentException("图片不能超过 10MB");
        }
    }

    private String normalizeStudentId(String studentId) {
        if (!StringUtils.hasText(studentId)) {
            throw new IllegalArgumentException("上传图片后必须填写学号");
        }

        String normalizedStudentId = studentId.trim();
        if (!normalizedStudentId.matches("^[0-9A-Za-z_-]{6,20}$")) {
            throw new IllegalArgumentException("学号仅支持 6-20 位字母、数字、下划线或短横线");
        }
        return normalizedStudentId;
    }

    private String normalizeUploaderIp(String uploaderIp) {
        if (!StringUtils.hasText(uploaderIp)) {
            return "unknown";
        }
        return uploaderIp.trim();
    }

    private String normalizeDeviceId(String deviceId) {
        if (!StringUtils.hasText(deviceId)) {
            return "unknown-device";
        }
        String normalizedDeviceId = deviceId.trim();
        if (normalizedDeviceId.length() > 128) {
            normalizedDeviceId = normalizedDeviceId.substring(0, 128);
        }
        return normalizedDeviceId;
    }

    private void validateUploadQuota(String uploaderIp, String deviceId) {
        LocalDateTime start = LocalDateTime.now().toLocalDate().atStartOfDay();
        LocalDateTime end = start.plusDays(1);

        if (!"unknown".equals(uploaderIp)) {
            long dailyCountByIp = imageRecordRepository.countByUploadedAtBetweenAndUploaderIp(start, end, uploaderIp);
            if (dailyCountByIp >= maxDailyUploadsPerSource) {
                throw new IllegalArgumentException("同一 IP 每天最多上传 5 张图片，请明天再试");
            }
        }

        if (!"unknown-device".equals(deviceId)) {
            long dailyCountByDevice = imageRecordRepository.countByUploadedAtBetweenAndDeviceId(start, end, deviceId);
            if (dailyCountByDevice >= maxDailyUploadsPerSource) {
                throw new IllegalArgumentException("同一设备每天最多上传 5 张图片，请明天再试");
            }
        }
    }

    private String resolveOriginalFilename(MultipartFile file) {
        if (!StringUtils.hasText(file.getOriginalFilename())) {
            return "image" + CONTENT_TYPE_TO_EXTENSION.getOrDefault(file.getContentType(), "");
        }

        return Paths.get(file.getOriginalFilename()).getFileName().toString();
    }

    private String resolveExtension(MultipartFile file, String filename) {
        if (StringUtils.hasText(filename) && filename.contains(".")) {
            String extension = filename.substring(filename.lastIndexOf('.')).toLowerCase(Locale.ROOT);
            if (CONTENT_TYPE_TO_EXTENSION.containsValue(extension)) {
                return extension;
            }
        }

        return CONTENT_TYPE_TO_EXTENSION.getOrDefault(file.getContentType(), "");
    }

    private void deleteSilently(Path path) {
        if (path == null) {
            return;
        }

        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
        }
    }

    private String generateVoucherCode() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT);
        return "ACT-" + LocalDateTime.now().format(VOUCHER_DATE_FORMATTER) + "-" + suffix;
    }

    private String buildArchiveEntryName(ImageRecord imageRecord) {
        String originalFilename = imageRecord.getOriginalFilename();
        String extension = "";
        String baseName = originalFilename;

        if (StringUtils.hasText(originalFilename) && originalFilename.contains(".")) {
            int index = originalFilename.lastIndexOf('.');
            baseName = originalFilename.substring(0, index);
            extension = originalFilename.substring(index);
        }

        String safeBaseName = baseName.replaceAll("[^0-9A-Za-z\\u4e00-\\u9fa5._-]", "_");
        if (!StringUtils.hasText(safeBaseName)) {
            safeBaseName = "image";
        }

        return imageRecord.getStudentId() + "_" + imageRecord.getVoucherCode() + "_" + safeBaseName + extension;
    }

    private ImageRecordResponse toResponse(ImageRecord imageRecord) {
        return new ImageRecordResponse(
                imageRecord.getId(),
                imageRecord.getStudentId(),
                imageRecord.getOriginalFilename(),
                imageRecord.getImageUrl(),
                null,
                imageRecord.getVoucherCode(),
                imageRecord.getContentType(),
                imageRecord.getFileSize(),
                imageRecord.getUploadedAt()
        );
    }
}
