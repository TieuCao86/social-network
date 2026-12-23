package com.socialnetwork.module.file.internal.controller;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.file.internal.dto.response.FileResponse;
import com.socialnetwork.module.file.internal.service.FileService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class FileController {

    private final FileService fileService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<FileResponse> upload(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestParam("file") MultipartFile file
    ) {
        if (userDetails == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        UUID userId = userDetails.getUserId();

        FileResponse response = fileService.upload(file, userId);

        return ApiResponse.success(
                "Tải file lên thành công",
                response
        );
    }

    @GetMapping("/{fileId}")
    public ResponseEntity<Resource> getFile(@PathVariable UUID fileId, WebRequest request) {
        // File trên Supabase: chuyển hướng trình duyệt tải thẳng từ đó (hỗ trợ tua video, đỡ tải cho Render)
        var remote = fileService.remoteUrl(fileId);
        if (remote.isPresent()) {
            return ResponseEntity.status(HttpStatus.FOUND)
                    .location(remote.get())
                    .header(HttpHeaders.CACHE_CONTROL, "private, max-age=300")
                    .build();
        }
        // File không bao giờ đổi nội dung theo id → dùng id làm ETag
        String etag = "\"" + fileId + "\"";
        if (request.checkNotModified(etag)) {
            return null;                                  // Spring tự trả 304
        }

        FileResponse file = fileService.getFile(fileId);
        Resource resource = fileService.load(fileId);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.getContentType()))
                .eTag(etag)
                // private: file cần đăng nhập, không cho proxy/CDN dùng chung bộ nhớ đệm
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=31536000, immutable")
                .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + fileId + "\"")
                .body(resource);
    }
}