package com.socialnetwork.module.user.internal.repository;

import com.socialnetwork.module.user.internal.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.Collection;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmailOrPhone(String email, String phone);

    Optional<User> findByUsername(String username);

    @Query("SELECT u FROM User u WHERE LOWER(u.username) IN :usernames")
    java.util.List<User> findByUsernamesLower(@Param("usernames") Collection<String> usernames);

    Optional<User> findByUsernameIgnoreCase(String username);

    Optional<User> findByEmail(String email);

    Optional<User> findByPhone(String phone);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    boolean existsByPhone(String phone);

    boolean existsByEmailOrPhone(String email, String phone);

    boolean existsByUsernameOrEmailOrPhone(
            String username,
            String email,
            String phone
    );

    @Query("""
        SELECT u
        FROM User u
        WHERE LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%'))
          AND u.id NOT IN :excludedUserIds
        """)
    Page<User> searchUsers(
            // Chính mình + người chặn/bị chặn (lấy qua RelationshipStatusLookup,
            // không join thẳng bảng friendships của module relationship). Luôn khác rỗng.
            @Param("excludedUserIds") Collection<UUID> excludedUserIds,
            @Param("keyword") String keyword,
            Pageable pageable
    );
}