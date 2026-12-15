package com.socialnetwork.module.comment.internal;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.comment.internal.dto.request.CreateCommentRequest;
import com.socialnetwork.module.comment.internal.repository.CommentRepository;
import com.socialnetwork.module.post.internal.entity.Post;
import com.socialnetwork.module.post.internal.entity.enums.PostStatus;
import com.socialnetwork.module.post.internal.entity.enums.PostVisibility;
import com.socialnetwork.module.post.internal.repository.PostRepository;
import com.socialnetwork.module.user.api.UserRole;
import com.socialnetwork.module.user.api.UserStatus;
import com.socialnetwork.module.user.internal.entity.User;
import com.socialnetwork.module.user.internal.repository.UserRepository;
import com.socialnetwork.support.TestPrincipals;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;
import java.util.function.LongSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Điều kiện kết thúc tuần: comment_count được cập nhật qua event.
 *
 * <p>KHÔNG dùng @Transactional: event chỉ được xử lý sau khi transaction commit
 * (@ApplicationModuleListener), và chạy bất đồng bộ, nên test phải chờ (poll).
 * Dữ liệu tự tạo và tự xoá.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CommentCountEventIntegrationTest {

    private static final long TIMEOUT_MS = 5_000;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private CommentRepository commentRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private User author;
    private User commenter;
    private CustomUserDetails commenterDetails;
    private UUID postId;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        author = userRepository.saveAndFlush(newUser("count_author_" + suffix));
        commenter = userRepository.saveAndFlush(newUser("count_commenter_" + suffix));
        commenterDetails = TestPrincipals.of(commenter);

        postId = postRepository.saveAndFlush(Post.builder()
                .authorId(author.getId())
                .content("Bài viết test đếm comment")
                .visibility(PostVisibility.PUBLIC)
                .status(PostStatus.ACTIVE)
                .build()).getId();
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        // Chờ mọi event của listener đếm comment xử lý xong rồi mới xoá dữ liệu
        await(this::incompleteCountPublications, 0L);

        commentRepository.deleteAll(commentRepository.findAll().stream()
                .filter(c -> c.getPostId().equals(postId))
                .toList());
        postRepository.deleteById(postId);
        userRepository.deleteById(author.getId());
        userRepository.deleteById(commenter.getId());
    }

    @Test
    @DisplayName("comment_count tăng khi tạo comment/reply và giảm khi xoá, qua event")
    void commentCount_IsUpdatedThroughEvents() throws Exception {

        // 1. Tạo comment gốc -> sau khi event được xử lý, comment_count = 1
        UUID rootId = createComment(null);
        await(this::commentCount, 1L);

        // 2. Tạo reply -> 2
        createComment(rootId);
        await(this::commentCount, 2L);

        // 3. Xoá comment gốc -> 1
        mockMvc.perform(delete("/api/comments/{commentId}", rootId)
                        .with(user(commenterDetails)))
                .andExpect(status().is2xxSuccessful());
        await(this::commentCount, 1L);

        // 4. Mọi event đã được đánh dấu hoàn tất trong event_publication
        await(this::incompleteCountPublications, 0L);
    }

    // ------------------------------------------------------------

    private UUID createComment(UUID parentId) throws Exception {
        String body = mockMvc.perform(post("/api/comments/posts/{postId}", postId)
                        .with(user(commenterDetails))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                CreateCommentRequest.builder()
                                        .content(parentId == null ? "Comment gốc" : "Reply")
                                        .parentId(parentId)
                                        .build())))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return UUID.fromString(objectMapper.readTree(body)
                .path("data").path("commentId").asText());
    }

    private long commentCount() {
        return postRepository.findById(postId).orElseThrow().getCommentCount();
    }

    /** Số event của CommentCountListener chưa xử lý xong. */
    private long incompleteCountPublications() {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM EVENT_PUBLICATION "
                        + "WHERE COMPLETION_DATE IS NULL AND LISTENER_ID LIKE '%CommentCountListener%'",
                Long.class);
        return count == null ? 0 : count;
    }

    /** Chờ tới khi giá trị bằng expected (listener chạy bất đồng bộ). */
    private static void await(LongSupplier actual, long expected) throws InterruptedException {
        long deadline = System.currentTimeMillis() + TIMEOUT_MS;
        while (System.currentTimeMillis() < deadline) {
            if (actual.getAsLong() == expected) {
                return;
            }
            Thread.sleep(50);
        }
        assertEquals(expected, actual.getAsLong());
    }

    private static User newUser(String username) {
        return User.builder()
                .username(username)
                .email(username + "@example.com")
                .passwordHash("hashed_password")
                .status(UserStatus.ACTIVE)
                .role(UserRole.USER)
                .build();
    }
}
