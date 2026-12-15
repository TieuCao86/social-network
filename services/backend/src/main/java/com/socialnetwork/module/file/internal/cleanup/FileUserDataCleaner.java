package com.socialnetwork.module.file.internal.cleanup;

import com.socialnetwork.module.file.internal.entity.FileEntity;
import com.socialnetwork.module.file.internal.repository.FileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/** Xoá bản ghi file của user, và file trên ổ đĩa sau khi xoá bản ghi thành công. */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileUserDataCleaner {

    private final FileRepository fileRepository;

    @Transactional // tham gia transaction mới mà @ApplicationModuleListener đã mở
    public void purge(UUID userId) {
        List<Path> paths = fileRepository.findAllByUploader(userId).stream()
                .map(FileEntity::getStoragePath)
                .map(Path::of)
                .toList();

        int deleted = fileRepository.deleteAllByUploader(userId);
        log.info("[file] Đã xoá {} bản ghi file của user {}", deleted, userId);

        // Chỉ xoá file vật lý khi xoá DB đã commit: rollback thì file vẫn còn.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                paths.forEach(FileUserDataCleaner::deleteQuietly);
            }
        });
    }

    private static void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException | RuntimeException ex) {
            log.warn("[file] Không xoá được file {}", path, ex);
        }
    }
}
