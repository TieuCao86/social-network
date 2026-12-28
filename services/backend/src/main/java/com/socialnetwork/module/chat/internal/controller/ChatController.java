package com.socialnetwork.module.chat.internal.controller;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.pagination.CursorPage;
import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.chat.internal.dto.request.SendMessageRequest;
import com.socialnetwork.module.chat.internal.dto.request.StartConversationRequest;
import com.socialnetwork.module.chat.internal.dto.response.ConversationResponse;
import com.socialnetwork.module.chat.internal.dto.response.MessageResponse;
import com.socialnetwork.module.chat.internal.service.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
@Tag(name = "Chat", description = "Nhắn tin 1-1")
public class ChatController {

    private final ChatService chatService;

    @Operation(summary = "Danh sách cuộc trò chuyện (mới nhất trước, cursor)")
    @GetMapping("/conversations")
    public ApiResponse<CursorPage<ConversationResponse>> conversations(
            @AuthenticationPrincipal CustomUserDetails u,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(chatService.getConversations(requireUser(u), cursor, size));
    }

    @Operation(summary = "Mở cuộc trò chuyện với 1 người (chưa có thì tạo)")
    @PostMapping("/conversations")
    public ApiResponse<ConversationResponse> open(
            @AuthenticationPrincipal CustomUserDetails u,
            @Valid @RequestBody StartConversationRequest req) {
        return ApiResponse.success(chatService.openConversation(requireUser(u), req.userId()));
    }

    @Operation(summary = "Thông tin 1 cuộc trò chuyện")
    @GetMapping("/conversations/{id}")
    public ApiResponse<ConversationResponse> get(@AuthenticationPrincipal CustomUserDetails u, @PathVariable UUID id) {
        return ApiResponse.success(chatService.getConversation(requireUser(u), id));
    }

    @Operation(summary = "Tin nhắn (mới nhất trước; cursor để tải tin cũ hơn)")
    @GetMapping("/conversations/{id}/messages")
    public ApiResponse<CursorPage<MessageResponse>> messages(
            @AuthenticationPrincipal CustomUserDetails u,
            @PathVariable UUID id,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "30") int size) {
        return ApiResponse.success(chatService.getMessages(requireUser(u), id, cursor, size));
    }

    @Operation(summary = "Gửi tin nhắn")
    @PostMapping("/conversations/{id}/messages")
    public ApiResponse<MessageResponse> send(
            @AuthenticationPrincipal CustomUserDetails u,
            @PathVariable UUID id,
            @Valid @RequestBody SendMessageRequest req) {
        return ApiResponse.success(chatService.sendMessage(requireUser(u), id, req.content(), req.fileId()));
    }

    @Operation(summary = "Thu hồi tin nhắn của mình")
    @DeleteMapping("/messages/{messageId}")
    public ApiResponse<Void> recall(@AuthenticationPrincipal CustomUserDetails u, @PathVariable UUID messageId) {
        chatService.recall(requireUser(u), messageId);
        return ApiResponse.success("Đã thu hồi tin nhắn", null);
    }

    @Operation(summary = "Trạng thái hoạt động (tối đa 50 người, chỉ người đã có cuộc trò chuyện với mình)")
    @GetMapping("/presence")
    public ApiResponse<java.util.List<com.socialnetwork.module.chat.internal.dto.response.PresenceResponse>> presence(
            @AuthenticationPrincipal CustomUserDetails u,
            @RequestParam java.util.List<UUID> userIds) {
        return ApiResponse.success(chatService.presence(requireUser(u), userIds));
    }

    @Operation(summary = "Đánh dấu đã xem tới tin mới nhất")
    @PostMapping("/conversations/{id}/read")
    public ApiResponse<Void> read(@AuthenticationPrincipal CustomUserDetails u, @PathVariable UUID id) {
        chatService.markRead(requireUser(u), id);
        return ApiResponse.success("Đã xem", null);
    }

    @Operation(summary = "Số cuộc trò chuyện có tin chưa đọc")
    @GetMapping("/unread-count")
    public ApiResponse<Long> unreadCount(@AuthenticationPrincipal CustomUserDetails u) {
        return ApiResponse.success(chatService.getUnreadConversationCount(requireUser(u)));
    }

    private static UUID requireUser(CustomUserDetails u) {
        if (u == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return u.getUserId();
    }
}
