package com.socialnetwork.module.chat.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.pagination.CursorPage;
import com.socialnetwork.common.pagination.TimeIdCursor;
import com.socialnetwork.module.chat.internal.dto.response.ChatPeerResponse;
import com.socialnetwork.module.chat.internal.dto.response.ChatSocketMessage;
import com.socialnetwork.module.chat.internal.dto.response.ConversationResponse;
import com.socialnetwork.module.chat.internal.dto.response.MessageResponse;
import com.socialnetwork.module.chat.internal.dto.response.PresenceResponse;
import com.socialnetwork.module.chat.internal.presence.PresenceTracker;
import com.socialnetwork.module.chat.internal.entity.ChatMessage;
import com.socialnetwork.module.chat.internal.entity.Conversation;
import com.socialnetwork.module.chat.internal.realtime.ChatDispatcher;
import com.socialnetwork.module.chat.internal.repository.ChatMessageRepository;
import com.socialnetwork.module.chat.internal.repository.ConversationRepository;
import com.socialnetwork.module.chat.internal.service.ChatService;
import com.socialnetwork.module.file.api.FileInfo;
import com.socialnetwork.module.file.api.FileQueryApi;
import com.socialnetwork.module.relationship.api.GraphQueryApi;
import com.socialnetwork.module.user.api.UserAccountStateApi;
import com.socialnetwork.module.user.api.UserPrivacy;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements ChatService {

    private static final int MAX_PAGE = 50;
    private static final int PREVIEW_LEN = 120;

    private final ConversationRepository conversationRepository;
    private final ChatMessageRepository messageRepository;
    private final UserQueryApi userQueryApi;
    private final GraphQueryApi graphQueryApi;
    private final FileQueryApi fileQueryApi;
    private final ChatDispatcher dispatcher;
    private final UserAccountStateApi accountState;
    private final PresenceTracker presence;

    static final String IMAGE_PREVIEW = "📷 Ảnh";
    static final String RECALLED_PREVIEW = "Tin nhắn đã được thu hồi";
    static final int MAX_PRESENCE_IDS = 50;

    // ------------------------------------------------------------------ đọc

    @Override
    @Transactional(readOnly = true)
    public CursorPage<ConversationResponse> getConversations(UUID me, String cursor, int size) {
        int limit = clamp(size);
        TimeIdCursor.Position pos = TimeIdCursor.decode(cursor);

        List<Conversation> rows = conversationRepository.findPage(
                me, pos.createdAt(), pos.id(), PageRequest.of(0, limit + 1));

        boolean hasNext = rows.size() > limit;
        List<Conversation> page = hasNext ? rows.subList(0, limit) : rows;

        String next = hasNext
                ? TimeIdCursor.encode(page.get(page.size() - 1).getLastMessageAt(), page.get(page.size() - 1).getId())
                : null;

        return new CursorPage<>(toResponses(page, me), next, hasNext);
    }

    @Override
    @Transactional(readOnly = true)
    public ConversationResponse getConversation(UUID me, UUID conversationId) {
        return toResponses(List.of(requireMember(me, conversationId)), me).get(0);
    }

    @Override
    @Transactional(readOnly = true)
    public CursorPage<MessageResponse> getMessages(UUID me, UUID conversationId, String cursor, int size) {
        requireMember(me, conversationId);
        int limit = clamp(size);
        TimeIdCursor.Position pos = TimeIdCursor.decode(cursor);

        List<ChatMessage> rows = messageRepository.findPage(
                conversationId, pos.createdAt(), pos.id(), PageRequest.of(0, limit + 1));

        boolean hasNext = rows.size() > limit;
        List<ChatMessage> page = hasNext ? rows.subList(0, limit) : rows;

        String next = hasNext
                ? TimeIdCursor.encode(page.get(page.size() - 1).getCreatedAt(), page.get(page.size() - 1).getId())
                : null;

        // Trả về mới nhất trước; client tự đảo để hiển thị
        return new CursorPage<>(page.stream().map(this::toMessage).toList(), next, hasNext);
    }

    @Override
    @Transactional(readOnly = true)
    public long getUnreadConversationCount(UUID me) {
        return conversationRepository.countUnread(me);
    }

    // ------------------------------------------------------------------ ghi

    @Override
    @Transactional
    public ConversationResponse openConversation(UUID me, UUID userId) {
        if (me.equals(userId)) {
            throw new BusinessException(ErrorCode.CANNOT_MESSAGE_SELF);
        }
        if (userQueryApi.findSummary(userId).isEmpty()) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        assertNotBlocked(me, userId);

        UUID[] pair = Conversation.orderedPair(me, userId);
        Conversation existing = conversationRepository.findByUserAAndUserB(pair[0], pair[1]).orElse(null);
        // Cuộc trò chuyện cũ vẫn mở xem được; tạo mới thì phải theo cài đặt "Ai được nhắn tin cho bạn"
        Conversation c = existing != null ? existing : createChecked(me, userId, pair);

        return toResponses(List.of(c), me).get(0);
    }

    @Override
    @Transactional
    public MessageResponse sendMessage(UUID me, UUID conversationId, String content, UUID fileId) {
        Conversation c = requireMember(me, conversationId);
        UUID other = c.otherOf(me);
        assertCanMessage(me, other);

        String text = content == null ? "" : content.strip();
        if (text.isEmpty() && fileId == null) {
            throw new BusinessException(ErrorCode.CHAT_MESSAGE_EMPTY);
        }
        if (fileId != null) {
            FileInfo file = fileQueryApi.assertOwnedBy(List.of(fileId), me).get(fileId);
            if (file == null || file.contentType() == null || !file.contentType().startsWith("image/")) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, "Chỉ gửi được file ảnh.");
            }
        }

        ChatMessage m = messageRepository.saveAndFlush(ChatMessage.builder()
                .conversationId(c.getId())
                .senderId(me)
                .content(text.isEmpty() ? null : text)
                .fileId(fileId)
                .build());

        c.setLastMessageAt(m.getCreatedAt());
        c.setLastSenderId(me);
        c.setLastMessagePreview(text.isEmpty() ? IMAGE_PREVIEW
                : text.length() > PREVIEW_LEN ? text.substring(0, PREVIEW_LEN) + "…" : text);
        // Người gửi hiển nhiên đã "xem" tới tin của chính mình
        c.markReadBy(me, m.getCreatedAt());

        MessageResponse res = toMessage(m);
        dispatcher.afterCommit(ChatSocketMessage.message(res), other, me);
        return res;
    }

    @Override
    @Transactional
    public void recall(UUID me, UUID messageId) {
        ChatMessage m = messageRepository.findById(messageId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!m.getSenderId().equals(me)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        if (m.getRecalledAt() != null) {
            return;
        }
        m.setRecalledAt(Instant.now());
        m.setContent(null);
        m.setFileId(null);

        Conversation c = conversationRepository.findById(m.getConversationId())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        if (me.equals(c.getLastSenderId()) && m.getCreatedAt() != null && m.getCreatedAt().equals(c.getLastMessageAt())) {
            c.setLastMessagePreview(RECALLED_PREVIEW);
        }
        dispatcher.afterCommit(ChatSocketMessage.recall(c.getId(), m.getId()), c.otherOf(me), me);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PresenceResponse> presence(UUID me, List<UUID> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }
        // Chỉ cho xem trạng thái của người mình đã có cuộc trò chuyện (không dò được người lạ)
        return userIds.stream().distinct().limit(MAX_PRESENCE_IDS)
                .filter(id -> !id.equals(me))
                .filter(id -> {
                    UUID[] pair = Conversation.orderedPair(me, id);
                    return conversationRepository.findByUserAAndUserB(pair[0], pair[1]).isPresent();
                })
                .map(id -> new PresenceResponse(id, presence.isOnline(id), presence.lastSeen(id)))
                .toList();
    }

    @Override
    @Transactional
    public void markRead(UUID me, UUID conversationId) {
        Conversation c = requireMember(me, conversationId);
        Instant last = c.getLastMessageAt();
        if (last == null) {
            return;
        }
        Instant current = c.readAtOf(me);
        if (current != null && !current.isBefore(last)) {
            return; // đã đọc rồi, không gửi lại
        }
        c.markReadBy(me, last);
        dispatcher.afterCommit(ChatSocketMessage.read(c.getId(), me, last), c.otherOf(me), me);
    }

    @Override
    @Transactional(readOnly = true)
    public void typing(UUID me, UUID conversationId, boolean typing) {
        // "Đang nhập..." gửi rất dày: nhớ thành viên của cuộc trò chuyện (không bao giờ đổi) để khỏi hỏi DB mỗi lần
        UUID[] members = MEMBERS.get(conversationId, id -> conversationRepository.findById(id)
                .map(c -> new UUID[]{c.getUserA(), c.getUserB()})
                .orElse(null));
        if (members == null) {
            return;
        }
        UUID other = me.equals(members[0]) ? members[1] : me.equals(members[1]) ? members[0] : null;
        if (other != null) {
            dispatcher.send(other, ChatSocketMessage.typing(conversationId, me, typing));
        }
    }

    private static final com.socialnetwork.common.cache.TtlCache<UUID, UUID[]> MEMBERS =
            new com.socialnetwork.common.cache.TtlCache<>(java.time.Duration.ofMinutes(10), 50_000);

    // ------------------------------------------------------------------ helpers

    private Conversation createChecked(UUID me, UUID other, UUID[] pair) {
        assertCanMessage(me, other);
        return create(pair[0], pair[1]);
    }

    /** Chặn nhau, hoặc người kia chỉ nhận tin từ bạn bè / không nhận tin của ai */
    private void assertCanMessage(UUID me, UUID other) {
        assertNotBlocked(me, other);
        UserPrivacy p = accountState.findPrivacy(other);
        String mode = p == null || p.messagePrivacy() == null ? "EVERYONE" : p.messagePrivacy();
        if ("NOBODY".equals(mode)) {
            throw new BusinessException(ErrorCode.CHAT_NOT_ALLOWED);
        }
        if ("FRIENDS".equals(mode) && !graphQueryApi.findFriendIds(other).contains(me)) {
            throw new BusinessException(ErrorCode.CHAT_NOT_ALLOWED, "Người này chỉ nhận tin nhắn từ bạn bè.");
        }
    }

    private Conversation create(UUID a, UUID b) {
        try {
            return conversationRepository.saveAndFlush(Conversation.builder().userA(a).userB(b).build());
        } catch (DataIntegrityViolationException race) {
            // Hai người cùng bấm "Nhắn tin" một lúc: dòng kia đã được tạo
            return conversationRepository.findByUserAAndUserB(a, b).orElseThrow(() -> race);
        }
    }

    private Conversation requireMember(UUID me, UUID conversationId) {
        return conversationRepository.findById(conversationId)
                .filter(c -> c.hasMember(me))
                // Không phải thành viên thì trả 404 để không lộ cuộc trò chuyện có tồn tại
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private void assertNotBlocked(UUID me, UUID other) {
        if (graphQueryApi.findBlockedUserIds(me).contains(other)) {
            throw new BusinessException(ErrorCode.CHAT_BLOCKED);
        }
    }

    private List<ConversationResponse> toResponses(List<Conversation> list, UUID me) {
        if (list.isEmpty()) {
            return List.of();
        }
        List<UUID> peerIds = list.stream().map(c -> c.otherOf(me)).distinct().toList();
        Map<UUID, UserSummary> peers = userQueryApi.findSummaries(peerIds);

        List<UUID> withMessages = list.stream().filter(c -> c.getLastMessageAt() != null).map(Conversation::getId).toList();
        Map<UUID, Long> unread = withMessages.isEmpty()
                ? Map.of()
                : messageRepository.countUnreadByConversation(withMessages, me, Instant.EPOCH).stream()
                .collect(Collectors.toMap(r -> (UUID) r[0], r -> ((Number) r[1]).longValue()));

        return list.stream().map(c -> {
            UUID peerId = c.otherOf(me);
            UserSummary s = peers.get(peerId);
            ChatPeerResponse peer = s == null
                    ? new ChatPeerResponse(peerId, null, "Người dùng", null)
                    : new ChatPeerResponse(s.userId(), s.username(), s.fullName(), fileQueryApi.urlOf(s.avatarFileId()));
            return new ConversationResponse(
                    c.getId(), peer, c.getLastMessagePreview(), c.getLastSenderId(), c.getLastMessageAt(),
                    unread.getOrDefault(c.getId(), 0L), c.readAtOf(peerId));
        }).toList();
    }

    private MessageResponse toMessage(ChatMessage m) {
        boolean recalled = m.getRecalledAt() != null;
        return new MessageResponse(m.getId(), m.getConversationId(), m.getSenderId(),
                recalled ? null : m.getContent(),
                recalled || m.getFileId() == null ? null : fileQueryApi.urlOf(m.getFileId()),
                recalled, m.getCreatedAt());
    }

    private static int clamp(int size) {
        return Math.max(1, Math.min(size, MAX_PAGE));
    }
}
