package com.socialnetwork.module.chat.internal.dto.request;

import jakarta.validation.constraints.Size;

import java.util.UUID;

/** Cần có nội dung hoặc ảnh (fileId lấy từ POST /api/files) */
public record SendMessageRequest(
        @Size(max = 2000, message = "Tin nhắn tối đa 2000 ký tự")
        String content,
        UUID fileId
) {}
