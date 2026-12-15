package com.socialnetwork.module.file.internal.service.impl;

import com.socialnetwork.common.util.FileUrls;
import com.socialnetwork.module.file.api.FileInfo;
import com.socialnetwork.module.file.api.FileQueryApi;
import com.socialnetwork.module.file.internal.entity.FileEntity;
import com.socialnetwork.module.file.internal.repository.FileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FileQueryApiImpl implements FileQueryApi {

    private final FileRepository fileRepository;

    @Override
    public Optional<FileInfo> findById(UUID fileId) {
        if (fileId == null) {
            return Optional.empty();
        }
        return fileRepository.findById(fileId).map(this::toInfo);
    }

    @Override
    public Map<UUID, FileInfo> findAllByIds(Collection<UUID> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, FileInfo> result = new LinkedHashMap<>();
        for (FileEntity file : fileRepository.findAllById(fileIds.stream().distinct().toList())) {
            result.put(file.getId(), toInfo(file));
        }
        return result;
    }

    @Override
    public boolean isOwnedBy(UUID fileId, UUID userId) {
        if (fileId == null || userId == null) {
            return false;
        }
        return fileRepository.findById(fileId)
                .map(file -> userId.equals(file.getUploadedBy()))
                .orElse(false);
    }

    @Override
    public String urlOf(UUID fileId) {
        return FileUrls.of(fileId);
    }

    private FileInfo toInfo(FileEntity file) {
        return new FileInfo(
                file.getId(),
                file.getContentType(),
                file.getSizeBytes(),
                file.getUploadedBy(),
                FileUrls.of(file.getId())
        );
    }
}
