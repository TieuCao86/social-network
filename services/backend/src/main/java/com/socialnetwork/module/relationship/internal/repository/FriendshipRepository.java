package com.socialnetwork.module.relationship.internal.repository;

import org.springframework.data.jpa.repository.Modifying;

import com.socialnetwork.module.relationship.internal.entity.Friendship;
import com.socialnetwork.module.relationship.api.FriendshipStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FriendshipRepository extends JpaRepository<Friendship, UUID> {

    /**
     * Tìm friendship giữa 2 user, không quan tâm chiều.
     *
     * Điều kiện dùng ĐÚNG biểu thức của unique index uq_friendships_unordered_pair
     * (LEAST/GREATEST của requester_id, addressee_id) nên PostgreSQL tra cứu bằng
     * index thay vì quét cả bảng. Index đảm bảo tối đa 1 dòng cho mỗi cặp.
     *
     * Cặp (nhỏ, lớn) được tính ở phía DB bằng LEAST/GREATEST của tham số, KHÔNG tính
     * ở Java: UUID.compareTo của Java so sánh có dấu, còn PostgreSQL so sánh uuid theo
     * byte, hai thứ tự này có thể khác nhau và làm truy vấn trượt.
     */
    @Query(value = """
            SELECT f.*
              FROM social_graph.friendships f
             WHERE LEAST(f.requester_id, f.addressee_id)
                       = LEAST(CAST(:user1 AS uuid), CAST(:user2 AS uuid))
               AND GREATEST(f.requester_id, f.addressee_id)
                       = GREATEST(CAST(:user1 AS uuid), CAST(:user2 AS uuid))
            """, nativeQuery = true)
    Optional<Friendship> findBetween(
            @Param("user1") UUID user1,
            @Param("user2") UUID user2
    );

    /**
     * Lấy lời mời đang chờ mà user nhận được.
     */
    Page<Friendship> findByAddresseeIdAndStatus(
            UUID addresseeId,
            FriendshipStatus status,
            Pageable pageable
    );

    /**
     * Lấy lời mời mà user đã gửi.
     */
    Page<Friendship> findByRequesterIdAndStatus(
            UUID requesterId,
            FriendshipStatus status,
            Pageable pageable
    );

    /**
     * Lấy tất cả friendship của user theo status.
     *
     * Ví dụ:
     * ACCEPTED -> danh sách bạn bè
     * PENDING  -> tất cả request liên quan đến user
     */
    @Query("""
            SELECT f
            FROM Friendship f
            WHERE
                (f.requesterId = :userId OR f.addresseeId = :userId)
                AND f.status = :status
            """)
    Page<Friendship> findAllByUserIdAndStatus(
            @Param("userId") UUID userId,
            @Param("status") FriendshipStatus status,
            Pageable pageable
    );

    /**
     * Đếm số bạn bè đã chấp nhận.
     */
    @Query("""
            SELECT COUNT(f)
            FROM Friendship f
            WHERE
                (f.requesterId = :userId OR f.addresseeId = :userId)
                AND f.status = com.socialnetwork.module.relationship.api.FriendshipStatus.ACCEPTED
            """)
    long countFriends(@Param("userId") UUID userId);

    @Query("""
        SELECT
            CASE
                WHEN f.requesterId = :userId
                THEN f.addresseeId
                ELSE f.requesterId
            END
        FROM Friendship f
        WHERE
            (f.requesterId = :userId OR f.addresseeId = :userId)
            AND f.status = :status
        """)
    List<UUID> findFriendIdsByUserIdAndStatus(
            @Param("userId") UUID userId,
            @Param("status") FriendshipStatus status
    );

    /** Xoá mọi quan hệ bạn bè/lời mời/chặn có user tham gia (dùng khi xoá user). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            DELETE FROM Friendship f
             WHERE f.requesterId = :userId
                OR f.addresseeId = :userId
            """)
    int deleteAllInvolving(@Param("userId") UUID userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
        DELETE FROM Friendship f
        WHERE (f.requesterId = :a AND f.addresseeId = :b)
           OR (f.requesterId = :b AND f.addresseeId = :a)
        """)
    int deleteBetween(@Param("a") UUID a, @Param("b") UUID b);

    interface MutualRow {
        UUID getUserId();
        Long getCnt();
    }

    /** Số bạn chung giữa :me và từng người trong :ids. 1 query cho cả trang. */
    @Query(value = """
        WITH my_friends AS (
            SELECT CASE WHEN requester_id = :me THEN addressee_id ELSE requester_id END AS fid
            FROM social_graph.friendships
            WHERE status = 'ACCEPTED' AND (requester_id = :me OR addressee_id = :me)
        )
        SELECT CASE WHEN f.requester_id IN (:ids) THEN f.requester_id ELSE f.addressee_id END AS userId,
               COUNT(*) AS cnt
        FROM social_graph.friendships f
        WHERE f.status = 'ACCEPTED'
          AND (
               (f.requester_id IN (:ids) AND f.addressee_id IN (SELECT fid FROM my_friends))
            OR (f.addressee_id IN (:ids) AND f.requester_id IN (SELECT fid FROM my_friends))
          )
        GROUP BY 1
        """, nativeQuery = true)
    List<MutualRow> countMutualFriends(@Param("me") UUID me, @Param("ids") Collection<UUID> ids);

    /** Bạn của bạn, chưa có quan hệ gì với mình, không chặn nhau; nhiều bạn chung xếp trước. */
    @Query(value = """
        WITH my_friends AS (
            SELECT CASE WHEN requester_id = :me THEN addressee_id ELSE requester_id END AS fid
            FROM social_graph.friendships
            WHERE status = 'ACCEPTED' AND (requester_id = :me OR addressee_id = :me)
        ),
        fof AS (
            SELECT CASE WHEN f.requester_id = mf.fid THEN f.addressee_id ELSE f.requester_id END AS candidate
            FROM social_graph.friendships f
            JOIN my_friends mf ON f.requester_id = mf.fid OR f.addressee_id = mf.fid
            WHERE f.status = 'ACCEPTED'
        )
        SELECT candidate AS userId, COUNT(*) AS cnt
        FROM fof
        WHERE candidate <> :me
          AND candidate NOT IN (SELECT fid FROM my_friends)
          AND NOT EXISTS (
              SELECT 1 FROM social_graph.friendships x
              WHERE (x.requester_id = :me AND x.addressee_id = candidate)
                 OR (x.addressee_id = :me AND x.requester_id = candidate)
          )
          AND NOT EXISTS (
              SELECT 1 FROM social_graph.blocks b
              WHERE (b.blocker_id = :me AND b.blocked_id = candidate)
                 OR (b.blocker_id = candidate AND b.blocked_id = :me)
          )
        GROUP BY candidate
        ORDER BY cnt DESC, candidate
        LIMIT :limit
        """, nativeQuery = true)
    List<MutualRow> findSuggestions(@Param("me") UUID me, @Param("limit") int limit);
}
