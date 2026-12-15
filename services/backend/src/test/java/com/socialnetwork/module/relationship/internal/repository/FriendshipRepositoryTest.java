package com.socialnetwork.module.relationship.internal.repository;

import com.socialnetwork.module.relationship.internal.entity.Friendship;
import com.socialnetwork.module.relationship.api.FriendshipStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FriendshipRepositoryTest {

    @Autowired
    private FriendshipRepository friendshipRepository;

    @BeforeEach
    void setUp() {
        friendshipRepository.deleteAll();
    }

    private Friendship save(UUID requester, UUID addressee, FriendshipStatus status) {
        return friendshipRepository.saveAndFlush(
                Friendship.builder()
                        .requesterId(requester)
                        .addresseeId(addressee)
                        .status(status)
                        .build()
        );
    }

    @Test
    @DisplayName("findBetween - Tìm thấy dù truyền tham số theo thứ tự nào")
    void findBetween_FindsInBothDirections() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();

        Friendship saved = save(a, b, FriendshipStatus.ACCEPTED);

        assertEquals(saved.getId(), friendshipRepository.findBetween(a, b).orElseThrow().getId());
        assertEquals(saved.getId(), friendshipRepository.findBetween(b, a).orElseThrow().getId());
    }

    @Test
    @DisplayName("findBetween - Đúng với nhiều cặp UUID ngẫu nhiên (không phụ thuộc thứ tự so sánh của Java)")
    void findBetween_ManyRandomPairs() {
        for (int i = 0; i < 50; i++) {
            UUID a = UUID.randomUUID();
            UUID b = UUID.randomUUID();

            save(a, b, FriendshipStatus.PENDING);

            assertTrue(friendshipRepository.findBetween(a, b).isPresent(), "a,b lần " + i);
            assertTrue(friendshipRepository.findBetween(b, a).isPresent(), "b,a lần " + i);
        }
    }

    @Test
    @DisplayName("findBetween - Cặp khác không khớp, kể cả khi chỉ trùng một người")
    void findBetween_OtherPair_ReturnsEmpty() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();

        save(a, b, FriendshipStatus.ACCEPTED);

        assertTrue(friendshipRepository.findBetween(a, c).isEmpty());
        assertTrue(friendshipRepository.findBetween(c, b).isEmpty());
        assertTrue(friendshipRepository.findBetween(c, UUID.randomUUID()).isEmpty());
    }

    @Test
    @DisplayName("findBetween - Trả về đúng status của quan hệ (BLOCKED, PENDING, ACCEPTED)")
    void findBetween_ReturnsStatus() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();

        save(a, b, FriendshipStatus.BLOCKED);

        Optional<Friendship> result = friendshipRepository.findBetween(b, a);

        assertTrue(result.isPresent());
        assertEquals(FriendshipStatus.BLOCKED, result.get().getStatus());
    }
}