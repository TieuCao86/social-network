package com.socialnetwork.module.file.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.file.internal.dto.response.FileResponse;
import com.socialnetwork.module.file.internal.entity.FileEntity;
import com.socialnetwork.module.file.internal.repository.FileRepository;
import com.socialnetwork.module.file.internal.service.FileService;
import com.socialnetwork.module.file.internal.storage.FileStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.tika.Tika;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileServiceImpl implements FileService {

    private static final Tika TIKA = new Tika();
    private static final long MAX_FILE_SIZE = 50L * 1024 * 1024;

    private static final Set<String> ALLOWED_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp", "image/gif",
            "video/mp4", "video/webm", "video/quicktime"
    );

    private final FileRepository fileRepository;
    private final FileStorage storage;

    @Override
    @Transactional
    public FileResponse upload(MultipartFile file, UUID userId) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File không được để trống");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("Dung lượng file tối đa là 50 MB");
        }

        String originalName = file.getOriginalFilename();
        if (originalName == null || originalName.isBlank()) {
            originalName = "upload";
        }

        String location = null;
        boolean metadataSaved = false;
        try {
            String contentType;
            try (InputStream in = file.getInputStream()) {
                contentType = TIKA.detect(in, originalName);   // kiểm tra nội dung thật
            }
            if (!ALLOWED_TYPES.contains(contentType)) {
                throw new IllegalArgumentException("Định dạng file không được hỗ trợ");
            }

            String storedName = UUID.randomUUID() + extensionOf(contentType);
            location = storage.save(storedName, file, contentType);

            FileEntity entity = new FileEntity();
            entity.setOriginalName(originalName);
            entity.setStoredName(storedName);
            entity.setContentType(contentType);
            entity.setSizeBytes(file.getSize());
            entity.setStoragePath(location);
            entity.setUploadedBy(userId);

            entity = fileRepository.save(entity);
            metadataSaved = true;
            return toResponse(entity);

        } catch (IOException e) {
            throw new IllegalStateException("Không thể lưu file", e);
        } finally {
            // Lưu metadata thất bại → xoá file đã ghi để không còn rác
            if (location != null && !metadataSaved) {
                storage.delete(location);
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Resource load(UUID fileId) {
        try {
            return storage.load(findFile(fileId).getStoragePath());
        } catch (IOException e) {
            throw new IllegalStateException("Không thể đọc file", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<URI> remoteUrl(UUID fileId) {
        return storage.presignedUrl(findFile(fileId).getStoragePath());
    }

    @Override
    @Transactional(readOnly = true)
    public FileResponse getFile(UUID fileId) {
        return toResponse(findFile(fileId));
    }

    private FileEntity findFile(UUID fileId) {
        return fileRepository.findById(fileId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private FileResponse toResponse(FileEntity entity) {
        return FileResponse.builder()
                .fileId(entity.getId())
                .originalName(entity.getOriginalName())
                .contentType(entity.getContentType())
                .sizeBytes(entity.getSizeBytes())
                .url("/api/files/" + entity.getId())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private static String extensionOf(String contentType) {
        return switch (contentType) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            case "image/gif" -> ".gif";
            case "video/mp4" -> ".mp4";
            case "video/webm" -> ".webm";
            case "video/quicktime" -> ".mov";
            default -> throw new IllegalArgumentException("Định dạng file không được hỗ trợ");
        };
    }
}