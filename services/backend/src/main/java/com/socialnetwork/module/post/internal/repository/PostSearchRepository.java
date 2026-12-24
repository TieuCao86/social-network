package com.socialnetwork.module.post.internal.repository;

import com.socialnetwork.module.post.internal.entity.Post;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Tìm bài bằng Postgres full-text search (cột search_vector, xem V21).
 * Chỉ chạy trên Postgres; test H2 mock repository này.
 */
public interface PostSearchRepository extends Repository<Post, UUID> {

    /**
     * @param tsQuery  chuỗi tsquery đã dựng sẵn và an toàn, ví dụ "xin:* &amp; chao:*" (xem PostSearchQuery)
     * @param blocked  người chặn/bị chặn; không được rỗng (truyền id giả nếu rỗng)
     * @param friends  bạn bè của viewer; không được rỗng (truyền id giả nếu rỗng)
     */
    @Query(value = """
            SELECT p.* FROM content.posts p
            WHERE p.status = 'ACTIVE'
              AND p.search_vector @@ to_tsquery('simple', content.f_unaccent(:tsQuery))
              AND p.author_id NOT IN (:blocked)
              AND (p.visibility = 'PUBLIC'
                   OR p.author_id = :me
                   OR (p.visibility = 'FRIENDS' AND p.author_id IN (:friends)))
            ORDER BY ts_rank(p.search_vector, to_tsquery('simple', content.f_unaccent(:tsQuery))) DESC,
                     p.created_at DESC, p.id DESC
            LIMIT :limit OFFSET :offset
            """, nativeQuery = true)
    List<Post> search(@Param("tsQuery") String tsQuery,
                      @Param("me") UUID me,
                      @Param("blocked") Collection<UUID> blocked,
                      @Param("friends") Collection<UUID> friends,
                      @Param("limit") int limit,
                      @Param("offset") int offset);
}
