package com.socialnetwork.module.relationship.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.relationship.api.FriendshipStatus;
import com.socialnetwork.module.relationship.api.event.FriendRequestAccepted;
import com.socialnetwork.module.relationship.api.event.FriendRequestSent;
import com.socialnetwork.module.relationship.internal.dto.response.FriendshipResponse;
import com.socialnetwork.module.relationship.internal.dto.response.UserCardResponse;
import com.socialnetwork.module.relationship.internal.entity.Friendship;
import com.socialnetwork.module.relationship.internal.mapper.FriendshipMapper;
import com.socialnetwork.module.relationship.internal.repository.FriendshipRepository;
import com.socialnetwork.module.relationship.internal.util.BlockGuard;
import com.socialnetwork.module.relationship.internal.util.UserCardAssembler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import com.socialnetwork.module.relationship.internal.cache.GraphCache;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FriendshipServiceImplTest {

    @Mock private FriendshipRepository friendshipRepository;
    @Mock private FriendshipMapper friendshipMapper;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private BlockGuard blockGuard;
    @Mock private UserCardAssembler cards;
    @Mock private GraphCache graphCache;

    @InjectMocks private FriendshipServiceImpl friendshipService;

    private UUID currentUserId;
    private UUID targetUserId;
    private UUID friendshipId;

    private Friendship mockFriendship;
    private FriendshipResponse mockFriendshipResponse;

    @BeforeEach
    void setUp() {
        currentUserId = UUID.randomUUID();
        targetUserId = UUID.randomUUID();
        friendshipId = UUID.randomUUID();

        mockFriendship = Friendship.builder()
                .id(friendshipId)
                .requesterId(currentUserId)
                .addresseeId(targetUserId)
                .status(FriendshipStatus.PENDING)
                .build();

        mockFriendshipResponse = FriendshipResponse.builder()
                .friendshipId(friendshipId)
                .requesterId(currentUserId)
                .addresseeId(targetUserId)
                .status(FriendshipStatus.PENDING)
                .build();
    }

    /** Đặt chiều + trạng thái cho mockFriendship và cho findBetween(current, target) trả về nó. */
    private void givenFriendship(UUID requester, UUID addressee, FriendshipStatus status) {
        mockFriendship.setRequesterId(requester);
        mockFriendship.setAddresseeId(addressee);
        mockFriendship.setStatus(status);
        when(friendshipRepository.findBetween(currentUserId, targetUserId)).thenReturn(Optional.of(mockFriendship));
    }

    private void givenNoFriendship() {
        when(friendshipRepository.findBetween(currentUserId, targetUserId)).thenReturn(Optional.empty());
    }

    private void givenBlocked(ErrorCode code) {
        doThrow(new BusinessException(code)).when(blockGuard).ensureNotBlocked(currentUserId, targetUserId);
    }

    // ============================================================
    // 1. SEND REQUEST
    // ============================================================

    @Nested
    @DisplayName("Tests cho sendRequest()")
    class SendRequestTests {

        @Test
        @DisplayName("sendRequest - Tự gửi lời mời cho chính mình")
        void sendRequest_Self_ThrowsException() {
            BusinessException ex = assertThrows(BusinessException.class,
                    () -> friendshipService.sendRequest(currentUserId, currentUserId));

            assertEquals(ErrorCode.CANNOT_FRIEND_SELF, ex.getErrorCode());
            verifyNoInteractions(friendshipRepository, friendshipMapper, blockGuard);
        }

        @Test
        @DisplayName("sendRequest - Thành công khi chưa có quan hệ")
        void sendRequest_NewRequest_Success() {
            givenNoFriendship();
            when(friendshipRepository.save(any(Friendship.class))).thenReturn(mockFriendship);
            when(friendshipMapper.toResponse(mockFriendship)).thenReturn(mockFriendshipResponse);

            FriendshipResponse result = friendshipService.sendRequest(currentUserId, targetUserId);

            assertEquals(friendshipId, result.getFriendshipId());
            verify(blockGuard).ensureNotBlocked(currentUserId, targetUserId);
            verify(friendshipRepository).save(any(Friendship.class));

            ArgumentCaptor<FriendRequestSent> event = ArgumentCaptor.forClass(FriendRequestSent.class);
            verify(eventPublisher).publishEvent(event.capture());
            assertEquals(currentUserId, event.getValue().requesterId());
            assertEquals(targetUserId, event.getValue().addresseeId());
        }

        @Test
        @DisplayName("sendRequest - Đã là bạn bè")
        void sendRequest_AlreadyFriends_ThrowsException() {
            givenFriendship(currentUserId, targetUserId, FriendshipStatus.ACCEPTED);

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> friendshipService.sendRequest(currentUserId, targetUserId));

            assertEquals(ErrorCode.ALREADY_FRIENDS, ex.getErrorCode());
            verify(friendshipRepository, never()).save(any());
            verifyNoInteractions(eventPublisher);
        }

        @Test
        @DisplayName("sendRequest - Mình đang chặn người kia")
        void sendRequest_BlockingUser_ThrowsException() {
            givenBlocked(ErrorCode.BLOCKING_USER);

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> friendshipService.sendRequest(currentUserId, targetUserId));

            assertEquals(ErrorCode.BLOCKING_USER, ex.getErrorCode());
            verifyNoInteractions(friendshipRepository, eventPublisher);
        }

        @Test
        @DisplayName("sendRequest - Bị người kia chặn")
        void sendRequest_BlockedByUser_ThrowsException() {
            givenBlocked(ErrorCode.BLOCKED_BY_USER);

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> friendshipService.sendRequest(currentUserId, targetUserId));

            assertEquals(ErrorCode.BLOCKED_BY_USER, ex.getErrorCode());
            verifyNoInteractions(friendshipRepository, eventPublisher);
        }

        @Test
        @DisplayName("sendRequest - Mình đã gửi lời mời")
        void sendRequest_AlreadySent_ThrowsException() {
            givenFriendship(currentUserId, targetUserId, FriendshipStatus.PENDING);

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> friendshipService.sendRequest(currentUserId, targetUserId));

            assertEquals(ErrorCode.FRIEND_REQUEST_ALREADY_SENT, ex.getErrorCode());
            verify(friendshipRepository, never()).save(any());
        }

        @Test
        @DisplayName("sendRequest - Người kia đã gửi lời mời")
        void sendRequest_AlreadyReceived_ThrowsException() {
            givenFriendship(targetUserId, currentUserId, FriendshipStatus.PENDING);

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> friendshipService.sendRequest(currentUserId, targetUserId));

            assertEquals(ErrorCode.FRIEND_REQUEST_ALREADY_RECEIVED, ex.getErrorCode());
            verify(friendshipRepository, never()).save(any());
        }
    }

    // ============================================================
    // 2. ACCEPT REQUEST
    // ============================================================

    @Nested
    @DisplayName("Tests cho acceptRequest()")
    class AcceptRequestTests {

        @Test
        @DisplayName("acceptRequest - Thành công")
        void acceptRequest_Success() {
            givenFriendship(targetUserId, currentUserId, FriendshipStatus.PENDING);
            when(friendshipRepository.save(mockFriendship)).thenReturn(mockFriendship);
            when(friendshipMapper.toResponse(mockFriendship)).thenReturn(mockFriendshipResponse);

            FriendshipResponse response = friendshipService.acceptRequest(currentUserId, targetUserId);

            assertNotNull(response);
            assertEquals(FriendshipStatus.ACCEPTED, mockFriendship.getStatus());
            verify(friendshipRepository).save(mockFriendship);
            verify(eventPublisher).publishEvent(any(FriendRequestAccepted.class));
        }

        @Test
        @DisplayName("acceptRequest - Tự accept lời mời của chính mình")
        void acceptRequest_Self_ThrowsException() {
            BusinessException ex = assertThrows(BusinessException.class,
                    () -> friendshipService.acceptRequest(currentUserId, currentUserId));

            assertEquals(ErrorCode.CANNOT_FRIEND_SELF, ex.getErrorCode());
            verifyNoInteractions(friendshipRepository, friendshipMapper);
        }

        @Test
        @DisplayName("acceptRequest - Đã chặn nhau thì không chấp nhận được")
        void acceptRequest_Blocked_ThrowsException() {
            givenBlocked(ErrorCode.BLOCKED_BY_USER);

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> friendshipService.acceptRequest(currentUserId, targetUserId));

            assertEquals(ErrorCode.BLOCKED_BY_USER, ex.getErrorCode());
            verifyNoInteractions(friendshipRepository, eventPublisher);
        }

        @Test
        @DisplayName("acceptRequest - Không tìm thấy lời mời")
        void acceptRequest_NotFound_ThrowsException() {
            givenNoFriendship();

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> friendshipService.acceptRequest(currentUserId, targetUserId));

            assertEquals(ErrorCode.FRIEND_REQUEST_NOT_FOUND, ex.getErrorCode());
            verify(friendshipRepository, never()).save(any());
        }

        @Test
        @DisplayName("acceptRequest - Sai chiều lời mời (mình là người gửi)")
        void acceptRequest_WrongDirection_ThrowsException() {
            givenFriendship(currentUserId, targetUserId, FriendshipStatus.PENDING);

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> friendshipService.acceptRequest(currentUserId, targetUserId));

            assertEquals(ErrorCode.FRIEND_REQUEST_NOT_FOUND, ex.getErrorCode());
            verify(friendshipRepository, never()).save(any());
        }

        @Test
        @DisplayName("acceptRequest - Trạng thái không phải PENDING")
        void acceptRequest_NotPending_ThrowsException() {
            givenFriendship(targetUserId, currentUserId, FriendshipStatus.ACCEPTED);

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> friendshipService.acceptRequest(currentUserId, targetUserId));

            assertEquals(ErrorCode.INVALID_FRIEND_REQUEST_STATUS, ex.getErrorCode());
            verify(friendshipRepository, never()).save(any());
        }
    }

    // ============================================================
    // 3. REJECT REQUEST
    // ============================================================

    @Nested
    @DisplayName("Tests cho rejectRequest()")
    class RejectRequestTests {

        @Test
        @DisplayName("rejectRequest - Từ chối thành công")
        void rejectRequest_Success() {
            givenFriendship(targetUserId, currentUserId, FriendshipStatus.PENDING);

            friendshipService.rejectRequest(currentUserId, targetUserId);

            verify(friendshipRepository).delete(mockFriendship);
        }

        @Test
        @DisplayName("rejectRequest - Không tìm thấy lời mời")
        void rejectRequest_NotFound_ThrowsException() {
            givenNoFriendship();

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> friendshipService.rejectRequest(currentUserId, targetUserId));

            assertEquals(ErrorCode.FRIEND_REQUEST_NOT_FOUND, ex.getErrorCode());
            verify(friendshipRepository, never()).delete(any());
        }

        @Test
        @DisplayName("rejectRequest - Sai chiều lời mời")
        void rejectRequest_WrongDirection_ThrowsException() {
            givenFriendship(currentUserId, targetUserId, FriendshipStatus.PENDING);

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> friendshipService.rejectRequest(currentUserId, targetUserId));

            assertEquals(ErrorCode.FRIEND_REQUEST_NOT_FOUND, ex.getErrorCode());
            verify(friendshipRepository, never()).delete(any());
        }

        @Test
        @DisplayName("rejectRequest - Trạng thái không phải PENDING")
        void rejectRequest_NotPending_ThrowsException() {
            givenFriendship(targetUserId, currentUserId, FriendshipStatus.ACCEPTED);

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> friendshipService.rejectRequest(currentUserId, targetUserId));

            assertEquals(ErrorCode.INVALID_FRIEND_REQUEST_STATUS, ex.getErrorCode());
            verify(friendshipRepository, never()).delete(any());
        }
    }

    // ============================================================
    // 4. CANCEL REQUEST
    // ============================================================

    @Nested
    @DisplayName("Tests cho cancelRequest()")
    class CancelRequestTests {

        @Test
        @DisplayName("cancelRequest - Người gửi hủy thành công")
        void cancelRequest_Success() {
            givenFriendship(currentUserId, targetUserId, FriendshipStatus.PENDING);

            friendshipService.cancelRequest(currentUserId, targetUserId);

            verify(friendshipRepository).delete(mockFriendship);
        }

        @Test
        @DisplayName("cancelRequest - Người nhận không thể hủy")
        void cancelRequest_ByAddressee_ThrowsException() {
            givenFriendship(targetUserId, currentUserId, FriendshipStatus.PENDING);

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> friendshipService.cancelRequest(currentUserId, targetUserId));

            assertEquals(ErrorCode.FRIEND_REQUEST_NOT_FOUND, ex.getErrorCode());
            verify(friendshipRepository, never()).delete(any());
        }

        @Test
        @DisplayName("cancelRequest - Không tìm thấy lời mời")
        void cancelRequest_NotFound_ThrowsException() {
            givenNoFriendship();

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> friendshipService.cancelRequest(currentUserId, targetUserId));

            assertEquals(ErrorCode.FRIEND_REQUEST_NOT_FOUND, ex.getErrorCode());
            verify(friendshipRepository, never()).delete(any());
        }

        @Test
        @DisplayName("cancelRequest - Trạng thái không phải PENDING")
        void cancelRequest_NotPending_ThrowsException() {
            givenFriendship(currentUserId, targetUserId, FriendshipStatus.ACCEPTED);

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> friendshipService.cancelRequest(currentUserId, targetUserId));

            assertEquals(ErrorCode.INVALID_FRIEND_REQUEST_STATUS, ex.getErrorCode());
            verify(friendshipRepository, never()).delete(any());
        }
    }

    // ============================================================
    // 5. UNFRIEND
    // ============================================================

    @Nested
    @DisplayName("Tests cho unfriend()")
    class UnfriendTests {

        @Test
        @DisplayName("unfriend - Hủy kết bạn thành công")
        void unfriend_Success() {
            givenFriendship(currentUserId, targetUserId, FriendshipStatus.ACCEPTED);

            friendshipService.unfriend(currentUserId, targetUserId);

            verify(friendshipRepository).delete(mockFriendship);
        }

        @Test
        @DisplayName("unfriend - Không tìm thấy quan hệ")
        void unfriend_NotFound_ThrowsException() {
            givenNoFriendship();

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> friendshipService.unfriend(currentUserId, targetUserId));

            assertEquals(ErrorCode.FRIENDSHIP_NOT_FOUND, ex.getErrorCode());
            verify(friendshipRepository, never()).delete(any());
        }

        @Test
        @DisplayName("unfriend - Không ở trạng thái ACCEPTED")
        void unfriend_NotAccepted_ThrowsException() {
            givenFriendship(currentUserId, targetUserId, FriendshipStatus.PENDING);

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> friendshipService.unfriend(currentUserId, targetUserId));

            assertEquals(ErrorCode.NOT_FRIENDS, ex.getErrorCode());
            verify(friendshipRepository, never()).delete(any());
        }

        @Test
        @DisplayName("unfriend - Tự hủy kết bạn với chính mình")
        void unfriend_Self_ThrowsException() {
            BusinessException ex = assertThrows(BusinessException.class,
                    () -> friendshipService.unfriend(currentUserId, currentUserId));

            assertEquals(ErrorCode.CANNOT_FRIEND_SELF, ex.getErrorCode());
            verifyNoInteractions(friendshipRepository, friendshipMapper);
        }
    }

    // ============================================================
    // 6–8. DANH SÁCH (thẻ người dùng) + GỢI Ý
    // ============================================================

    @Nested
    @DisplayName("Danh sách bạn bè / lời mời / gợi ý")
    class ListTests {

        private final Pageable pageable = PageRequest.of(0, 10);

        private UserCardResponse card(UUID id) {
            return UserCardResponse.builder().userId(id).username("u-" + id).build();
        }

        private FriendshipRepository.MutualRow row(UUID id, long cnt) {
            return new FriendshipRepository.MutualRow() {
                public UUID getUserId() { return id; }
                public Long getCnt() { return cnt; }
            };
        }

        @Test
        @DisplayName("getFriends - lấy đúng 'người kia' dù mình là requester hay addressee")
        void getFriends_PicksOtherUser() {
            UUID friendB = UUID.randomUUID();
            Friendship iSent = Friendship.builder().id(UUID.randomUUID())
                    .requesterId(currentUserId).addresseeId(targetUserId)
                    .status(FriendshipStatus.ACCEPTED).build();
            Friendship theySent = Friendship.builder().id(UUID.randomUUID())
                    .requesterId(friendB).addresseeId(currentUserId)
                    .status(FriendshipStatus.ACCEPTED).build();

            when(friendshipRepository.findAllByUserIdAndStatus(currentUserId, FriendshipStatus.ACCEPTED, pageable))
                    .thenReturn(new PageImpl<>(List.of(iSent, theySent), pageable, 2));
            when(cards.build(eq(currentUserId), eq(List.of(targetUserId, friendB)), anyMap()))
                    .thenReturn(List.of(card(targetUserId), card(friendB)));

            Page<UserCardResponse> result = friendshipService.getFriends(currentUserId, pageable);

            assertEquals(2, result.getTotalElements());
            assertEquals(targetUserId, result.getContent().get(0).getUserId());
            assertEquals(friendB, result.getContent().get(1).getUserId());
            verifyNoInteractions(friendshipMapper);
        }

        @Test
        @DisplayName("getFriends - Không có bạn bè -> page rỗng")
        void getFriends_Empty() {
            when(friendshipRepository.findAllByUserIdAndStatus(currentUserId, FriendshipStatus.ACCEPTED, pageable))
                    .thenReturn(new PageImpl<>(List.of(), pageable, 0));

            Page<UserCardResponse> result = friendshipService.getFriends(currentUserId, pageable);

            assertTrue(result.isEmpty());
            assertEquals(0, result.getTotalElements());
        }

        @Test
        @DisplayName("getReceivedRequests - thẻ là NGƯỜI GỬI")
        void getReceivedRequests_UsesRequester() {
            Friendship incoming = Friendship.builder().id(UUID.randomUUID())
                    .requesterId(targetUserId).addresseeId(currentUserId)
                    .status(FriendshipStatus.PENDING).build();

            when(friendshipRepository.findByAddresseeIdAndStatus(currentUserId, FriendshipStatus.PENDING, pageable))
                    .thenReturn(new PageImpl<>(List.of(incoming), pageable, 1));
            when(cards.build(eq(currentUserId), eq(List.of(targetUserId)), anyMap()))
                    .thenReturn(List.of(card(targetUserId)));

            Page<UserCardResponse> result = friendshipService.getReceivedRequests(currentUserId, pageable);

            assertEquals(1, result.getTotalElements());
            assertEquals(targetUserId, result.getContent().get(0).getUserId());
        }

        @Test
        @DisplayName("getSentRequests - thẻ là NGƯỜI NHẬN")
        void getSentRequests_UsesAddressee() {
            when(friendshipRepository.findByRequesterIdAndStatus(currentUserId, FriendshipStatus.PENDING, pageable))
                    .thenReturn(new PageImpl<>(List.of(mockFriendship), pageable, 1));
            when(cards.build(eq(currentUserId), eq(List.of(targetUserId)), anyMap()))
                    .thenReturn(List.of(card(targetUserId)));

            Page<UserCardResponse> result = friendshipService.getSentRequests(currentUserId, pageable);

            assertEquals(1, result.getTotalElements());
            assertEquals(targetUserId, result.getContent().get(0).getUserId());
        }

        @Test
        @DisplayName("getSuggestions - giữ thứ tự, truyền sẵn số bạn chung")
        void getSuggestions_PassesMutualCounts() {
            UUID a = UUID.randomUUID();
            UUID b = UUID.randomUUID();
            when(friendshipRepository.findSuggestions(currentUserId, 20))
                    .thenReturn(List.of(row(a, 3), row(b, 1)));
            when(cards.build(currentUserId, List.of(a, b), Map.of(), Map.of(a, 3L, b, 1L)))
                    .thenReturn(List.of(card(a), card(b)));

            List<UserCardResponse> result = friendshipService.getSuggestions(currentUserId, 20);

            assertEquals(List.of(a, b), result.stream().map(UserCardResponse::getUserId).toList());
        }

        @Test
        @DisplayName("getSuggestions - limit bị chặn trong khoảng 1..50")
        void getSuggestions_ClampsLimit() {
            when(friendshipRepository.findSuggestions(eq(currentUserId), anyInt())).thenReturn(List.of());

            friendshipService.getSuggestions(currentUserId, 999);
            friendshipService.getSuggestions(currentUserId, 0);

            verify(friendshipRepository).findSuggestions(currentUserId, 50);
            verify(friendshipRepository).findSuggestions(currentUserId, 1);
        }
    }

    // ============================================================
    // 9. COUNT FRIENDS
    // ============================================================

    @Nested
    @DisplayName("Tests cho countFriends()")
    class CountFriendsTests {

        @Test
        @DisplayName("countFriends - Đếm số lượng bạn bè")
        void countFriends_Success() {
            when(friendshipRepository.countFriends(currentUserId)).thenReturn(42L);
            assertEquals(42L, friendshipService.countFriends(currentUserId));
        }

        @Test
        @DisplayName("countFriends - Không có bạn bè")
        void countFriends_Zero() {
            when(friendshipRepository.countFriends(currentUserId)).thenReturn(0L);
            assertEquals(0L, friendshipService.countFriends(currentUserId));
        }
    }
}