package com.socialnetwork.module.file.internal.storage;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;

@Slf4j
@Component
@ConditionalOnProperty(name = "app.file.storage", havingValue = "local", matchIfMissing = true)
public class LocalFileStorage implements FileStorage {

    private final Path root;

    public LocalFileStorage(@Value("${app.file.storage-dir:uploads}") String storageDir) {
        this.root = Paths.get(storageDir).toAbsolutePath().normalize();
    }

    @Override
    public String save(String storedName, MultipartFile file, String contentType) throws IOException {
        Files.createDirectories(root);
        Path destination = root.resolve(storedName).normalize();
        if (!destination.startsWith(root)) {
            throw new IllegalArgumentException("Đường dẫn file không hợp lệ");
        }
        file.transferTo(destination);
        return destination.toString();
    }

    @Override
    public Resource load(String location) throws IOException {
        Resource resource = new UrlResource(Paths.get(location).toAbsolutePath().normalize().toUri());
        if (!resource.exists() || !resource.isReadable()) {
            throw new IllegalStateException("File không tồn tại trên ổ đĩa");
        }
        return resource;
    }

    @Override
    public Optional<URI> presignedUrl(String location) {
        return Optional.empty();
    }

    @Override
    public void delete(String location) {
        try {
            Files.deleteIfExists(Paths.get(location));
        } catch (IOException e) {
            log.error("Không xoá được file {}", location, e);
        }
    }
}