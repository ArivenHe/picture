package com.example.picturebed.repository;

import com.example.picturebed.entity.ImageRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface ImageRecordRepository extends JpaRepository<ImageRecord, Long> {

    List<ImageRecord> findAllByOrderByUploadedAtDesc();

    List<ImageRecord> findByIdInOrderByUploadedAtDesc(List<Long> ids);

    long countByUploadedAtBetweenAndUploaderIp(LocalDateTime start, LocalDateTime end, String uploaderIp);

    long countByUploadedAtBetweenAndDeviceId(LocalDateTime start, LocalDateTime end, String deviceId);
}
