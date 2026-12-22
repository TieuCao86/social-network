package com.socialnetwork.config;

import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.common.security.JwtPayload;
import com.socialnetwork.common.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.UUID;

/**
 * Xác thực lúc CONNECT:
 * 1. Mobile: header "Authorization: Bearer <access token>" trong frame CONNECT.
 * 2. Web: cookie access_token đã được JwtAuthenticationFilter xác thực lúc handshake /ws.
 * Principal của phiên = userId, để convertAndSendToUser(userId, ...) đến đúng người.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private static final String BEARER = "Bearer ";

    private final JwtTokenProvider jwtTokenProvider;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor acc = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (acc == null || acc.getCommand() == null) {
            return message;
        }

        if (StompCommand.CONNECT.equals(acc.getCommand())) {
            UUID userId = resolveUserId(acc);
            if (userId == null) {
                throw new MessagingException("Unauthorized");   // client nhận frame ERROR
            }
            acc.setUser(new StompPrincipal(userId.toString()));
        }

        // Chỉ cho nghe hàng đợi riêng của chính mình
        if (StompCommand.SUBSCRIBE.equals(acc.getCommand())) {
            String dest = acc.getDestination();
            if (acc.getUser() == null || dest == null || !dest.startsWith("/user/queue/")) {
                throw new MessagingException("Forbidden destination");
            }
        }
        return message;
    }

    private UUID resolveUserId(StompHeaderAccessor acc) {
        String header = acc.getFirstNativeHeader("Authorization");
        if (header != null && header.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
            try {
                JwtPayload payload = jwtTokenProvider.parseToken(header.substring(BEARER.length()).trim());
                return CustomUserDetails.from(payload).isEnabled() ? payload.userId() : null;
            } catch (Exception ex) {
                log.debug("STOMP CONNECT: token không hợp lệ: {}", ex.getMessage());
                return null;
            }
        }

        if (acc.getUser() instanceof Authentication auth
                && auth.getPrincipal() instanceof CustomUserDetails user) {
            return user.getUserId();
        }
        return null;
    }

    private record StompPrincipal(String name) implements Principal {
        @Override
        public String getName() {
            return name;
        }
    }
}