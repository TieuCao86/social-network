package com.socialnetwork.module.post.internal.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.file.internal.entity.FileEntity;
import com.socialnetwork.module.file.internal.repository.FileRepository;
import com.socialnetwork.module.post.internal.dto.request.PostCreateRequest;
import com.socialnetwork.module.post.internal.dto.request.PostMediaRequest;
import com.socialnetwork.module.post.internal.entity.Post;
import com.socialnetwork.module.post.internal.entity.enums.PostStatus;
import com.socialnetwork.module.post.internal.entity.enums.PostVisibility;
import com.socialnetwork.module.post.internal.repository.PostMediaRepository;
import com.socialnetwork.module.post.internal.repository.PostRepository;
import com.socialnetwork.module.user.api.UserRole;
import com.socialnetwork.module.user.api.UserStatus;
import com.socialnetwork.module.user.internal.entity.User;
import com.socialnetwork.module.user.internal.repository.UserRepository;
import com.socialnetwork.support.TestPrincipals;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional // Tự động Rollback DB sau mỗi testcase
class PostControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private PostRepository postRepository;
    @Autowired private PostMediaRepository postMediaRepository;
    @Autowired private FileRepository fileRepository;

    private User author;
    private User otherUser;
    private CustomUserDetails authorDetails;
    private CustomUserDetails otherUserDetails;

    @BeforeEach
    void setUp() {
        postMediaRepository.deleteAll();
        postRepository.deleteAll();
        fileRepository.deleteAll();
        userRepository.deleteAll();

        author = userRepository.saveAndFlush(User.builder()
                .username("post_author")
                .email("author@example.com")
                .passwordHash("hashed_password")
                .status(UserStatus.ACTIVE)
                .role(UserRole.USER)
                .build());
        authorDetails = TestPrincipals.of(author);

        otherUser = userRepository.saveAndFlush(User.builder()
                .username("other_user")
                .email("other@example.com")
                .passwordHash("hashed_password")
                .status(UserStatus.ACTIVE)
                .role(UserRole.USER)
                .build());
        otherUserDetails = TestPrincipals.of(otherUser);
    }

    /** File ảnh thật trong DB, do `owner` upload. */
    private FileEntity imageOwnedBy(User owner) {
        return fileRepository.saveAndFlush(FileEntity.builder()
                .originalName("photo.jpg")
                .storedName(UUID.randomUUID() + ".jpg")
                .contentType("image/jpeg")
                .sizeBytes(1024)
                .storagePath("test/" + UUID.randomUUID() + ".jpg")
                .uploadedBy(owner.getId())
                .build());
    }

    private static PostCreateRequest requestWithImage(String content, UUID fileId) {
        PostMediaRequest media = new PostMediaRequest();
        media.setFileId(fileId);
        media.setType(com.socialnetwork.module.file.api.MediaType.IMAGE);

        PostCreateRequest request = new PostCreateRequest();
        request.setContent(content);
        request.setVisibility(PostVisibility.PUBLIC);
        request.setMediaList(List.of(media));
        return request;
    }

    // =======================================================
    // 1. POST /api/posts (TẠO BÀI VIẾT)
    // =======================================================

    @Test
    @DisplayName("POST /api/posts - Tạo bài viết thành công (Text + ảnh của chính mình)")
    void createPost_Success() throws Exception {
        FileEntity file = imageOwnedBy(author);

        mockMvc.perform(post("/api/posts")
                        .with(user(authorDetails))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                requestWithImage("Xin chào mạng xã hội!", file.getId()))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").value("Xin chào mạng xã hội!"))
                .andExpect(jsonPath("$.data.mediaList", hasSize(1)))
                .andExpect(jsonPath("$.data.mediaList[0].fileId").value(file.getId().toString()))
                .andExpect(jsonPath("$.data.author.username").value("post_author"));
    }

    @Test
    @DisplayName("POST /api/posts - Gắn file của người khác -> 403, không tạo bài")
    void createPost_FileOfOtherUser_Forbidden() throws Exception {
        FileEntity othersFile = imageOwnedBy(otherUser);

        mockMvc.perform(post("/api/posts")
                        .with(user(authorDetails))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                requestWithImage("Ảnh mượn", othersFile.getId()))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));

        assertEquals(0, postRepository.count());
    }

    @Test
    @DisplayName("POST /api/posts - File không tồn tại -> 403")
    void createPost_UnknownFile_Forbidden() throws Exception {
        mockMvc.perform(post("/api/posts")
                        .with(user(authorDetails))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                requestWithImage("File ma", UUID.randomUUID()))))
                .andExpect(status().isForbidden());

        assertEquals(0, postRepository.count());
    }

    @Test
    @DisplayName("GET /api/posts/feed - Chưa đăng nhập trả 401")
    void getFeed_Unauthenticated_Returns401() throws Exception {
        mockMvc.perform(get("/api/posts/feed"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/posts/{id}/reactions - Chưa đăng nhập trả 401")
    void getPostReactions_Unauthenticated_Returns401() throws Exception {
        mockMvc.perform(get("/api/posts/{id}/reactions", UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /api/posts - Bắt lỗi khi bài viết trống cả Content lẫn Media")
    void createPost_EmptyContentAndMedia_ShouldReturnBadRequest() throws Exception {
        mockMvc.perform(post("/api/posts")
                        .with(user(authorDetails))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PostCreateRequest())))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/posts - Trả về 401 Unauthorized khi chưa đăng nhập")
    void createPost_Unauthenticated_ShouldReturn401() throws Exception {
        PostCreateRequest request = new PostCreateRequest();
        request.setContent("Bài viết chưa login");

        mockMvc.perform(post("/api/posts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    // =======================================================
    // 2. GET /api/posts/{id} (LẤY CHI TIẾT)
    // =======================================================

    @Test
    @DisplayName("GET /api/posts/{id} - Lấy chi tiết bài viết thành công")
    void getPostById_Success() throws Exception {
        Post post = postRepository.saveAndFlush(Post.builder()
                .authorId(author.getId())
                .content("Nội dung bài viết mẫu")
                .visibility(PostVisibility.PUBLIC)
                .status(PostStatus.ACTIVE)
                .build());

        mockMvc.perform(get("/api/posts/{id}", post.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.postId").value(post.getId().toString()))
                .andExpect(jsonPath("$.data.content").value("Nội dung bài viết mẫu"));
    }

    @Test
    @DisplayName("GET /api/posts/{id} - Trả về 404 Not Found khi post không tồn tại")
    void getPostById_NotFound_ShouldReturn404() throws Exception {
        mockMvc.perform(get("/api/posts/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }

    // =======================================================
    // 3. GET /api/posts/user/{authorId} (CURSOR)
    // =======================================================

    @Test
    @DisplayName("GET /api/posts/user/{authorId} - Cursor, khách chỉ thấy bài công khai")
    void getUserPosts_Success() throws Exception {
        for (String content : List.of("Bài 1", "Bài 2")) {
            postRepository.saveAndFlush(Post.builder()
                    .authorId(author.getId())
                    .content(content)
                    .visibility(PostVisibility.PUBLIC)
                    .status(PostStatus.ACTIVE)
                    .build());
        }
        postRepository.saveAndFlush(Post.builder()
                .authorId(author.getId())
                .content("Bài chỉ bạn bè")
                .visibility(PostVisibility.FRIENDS)
                .status(PostStatus.ACTIVE)
                .build());

        mockMvc.perform(get("/api/posts/user/{authorId}", author.getId())
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(2)))
                .andExpect(jsonPath("$.data.hasNext").value(false))
                .andExpect(jsonPath("$.data.nextCursor").doesNotExist());
    }

    @Test
    @DisplayName("GET /api/posts/user/{authorId} - size=1 -> có nextCursor, trang 2 lấy bài còn lại")
    void getUserPosts_CursorPaging() throws Exception {
        for (String content : List.of("Bài 1", "Bài 2")) {
            postRepository.saveAndFlush(Post.builder()
                    .authorId(author.getId())
                    .content(content)
                    .visibility(PostVisibility.PUBLIC)
                    .status(PostStatus.ACTIVE)
                    .build());
        }

        String body = mockMvc.perform(get("/api/posts/user/{authorId}", author.getId())
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.hasNext").value(true))
                .andReturn().getResponse().getContentAsString();

        String cursor = objectMapper.readTree(body).at("/data/nextCursor").asText();

        mockMvc.perform(get("/api/posts/user/{authorId}", author.getId())
                        .param("size", "1")
                        .param("cursor", cursor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    // =======================================================
    // 4. DELETE /api/posts/{id} (XÓA BÀI VIẾT)
    // =======================================================

    @Test
    @DisplayName("DELETE /api/posts/{id} - Chính chủ xóa bài viết thành công (Soft Delete)")
    void deletePost_ByAuthor_Success() throws Exception {
        Post post = postRepository.saveAndFlush(Post.builder()
                .authorId(author.getId())
                .content("Bài viết sắp xóa")
                .status(PostStatus.ACTIVE)
                .build());

        mockMvc.perform(delete("/api/posts/{id}", post.getId())
                        .with(user(authorDetails)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Xóa bài viết thành công"));

        Post deletedPost = postRepository.findById(post.getId()).orElseThrow();
        assertEquals(PostStatus.DELETED, deletedPost.getStatus());
    }

    @Test
    @DisplayName("DELETE /api/posts/{id} - Trả về 403 Forbidden khi người khác cố tình xóa bài")
    void deletePost_ByOtherUser_ShouldReturn403Forbidden() throws Exception {
        Post post = postRepository.saveAndFlush(Post.builder()
                .authorId(author.getId())
                .content("Bài viết của author")
                .status(PostStatus.ACTIVE)
                .build());

        mockMvc.perform(delete("/api/posts/{id}", post.getId())
                        .with(user(otherUserDetails)))
                .andExpect(status().isForbidden());
    }
}