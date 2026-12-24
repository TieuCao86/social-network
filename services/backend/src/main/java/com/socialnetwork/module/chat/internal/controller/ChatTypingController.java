package com.socialnetwork.module.chat.internal.controller;

import com.socialnetwork.module.chat.internal.dto.request.TypingRequest;
import com.socialnetwork.module.chat.internal.service.ChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.util.UUID;

/**
 * Client gửi STOMP SEND tới /app/chat.typing với {conversationId, typing}.
 * Principal name là userId (StompAuthChannelInterceptor đặt lúc CONNECT).
 */
@Controller
@RequiredArgsConstructor
public class ChatTypingController {

    private final ChatService chatService;

    @MessageMapping("/chat.typing")
    public void typing(@Payload TypingRequest req, Principal principal) {
        if (principal == null || req == null || req.conversationId() == null) {
            return;
        }
        UUID me;
        try {
            me = UUID.fromString(principal.getName());
        } catch (IllegalArgumentException e) {
            return;
        }
        chatService.typing(me, req.conversationId(), req.typing());
    }
}
