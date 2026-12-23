package com.socialnetwork.module.file.internal.storage;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;
import java.util.Optional;

/** Nơi lưu nội dung file. "location" là chuỗi ghi vào cột storage_path. */
public interface FileStorage {

    String save(String storedName, MultipartFile file, String contentType) throws IOException;

    /** Chỉ dùng cho file lưu trên ổ đĩa. */
    Resource load(String location) throws IOException;

    /** File lưu ở dịch vụ ngoài: link tạm để trình duyệt tải trực tiếp. Local: empty. */
    Optional<URI> presignedUrl(String location);

    void delete(String location);
}