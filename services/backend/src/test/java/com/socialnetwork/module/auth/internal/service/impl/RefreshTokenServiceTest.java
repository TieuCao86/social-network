package com.socialnetwork.module.auth.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.auth.internal.entity.RefreshToken;
import com.socialnetwork.module.auth.internal.repository.RefreshTokenRepository;
import com.socialnetwork.module.user.api.UserCredentials;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserRole;
import com.socialnetwork.module.user.api.UserStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    private static final Duration TOLERANCE = Duration.ofSeconds(5);

    @Mock
    private RefreshTokenRepository repository;

    @Mock
    private UserQueryApi userQueryApi;

    @InjectMocks
    private RefreshTokenService service;

    private UUID userId;
    private UUID familyId;
    private UUID tokenId;

    @BeforeEach
    void setUp() {
        // Giá trị giống application.yml: web 7 ngày, mobile 30 ngày
        ReflectionTestUtils.setField(service, "webDays", 7L);
        ReflectionTestUtils.setField(service, "mobileDays", 30L);

        userId = UUID.randomUUID();
        familyId = UUID.randomUUID();
        tokenId = UUID.randomUUID();
    }

    // =========================================================
    // Helpers
    // =========================================================

    private static String sha256(String raw) throws Exception {
        byte[] d = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(d);
    }

    private RefreshToken storedToken(String raw, String clientType, Instant expiresAt, Instant revokedAt)
            throws Exception {
        RefreshToken t = RefreshToken.builder()
                .userId(userId)
                .familyId(familyId)
                .tokenHash(sha256(raw))
                .clientType(clientType)
                .expiresAt(expiresAt)
                .revokedAt(revokedAt)
                .build();
        t.setId(tokenId);
        return t;
    }

    private UserCredentials credentials(UserStatus status) {
        return new UserCredentials(userId, "user", "hash", UserRole.USER, status);
    }

    private RefreshToken captureSaved() {
        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository).save(captor.capture());
        return captor.getValue();
    }

    private static void assertAround(Instant expected, Instant actual) {
        assertTrue(Duration.between(expected, actual).abs().compareTo(TOLERANCE) <= 0,
                () -> "Mong đợi khoảng " + expected + " nhưng là " + actual);
    }

    // =========================================================
    // ISSUE NEW FAMILY (login)
    // =========================================================

    @Nested
    @DisplayName("issueNewFamily")
    class IssueNewFamilyTests {

        @Test
        @DisplayName("WEB - refresh token hết hạn sau 7 ngày")
        void web_Expires7Days() {
            RefreshTokenService.IssuedToken issued = service.issueNewFamily(userId, "WEB");

            Instant expected = Instant.now().plus(Duration.ofDays(7));
            assertAround(expected, issued.expiresAt());

            RefreshToken saved = captureSaved();
            assertEquals(issued.expiresAt(), saved.getExpiresAt());
            assertEquals("WEB", saved.getClientType());
            assertEquals(userId, saved.getUserId());
        }

        @Test
        @DisplayName("MOBILE - refresh token hết hạn sau 30 ngày")
        void mobile_Expires30Days() {
            RefreshTokenService.IssuedToken issued = service.issueNewFamily(userId, "MOBILE");

            assertAround(Instant.now().plus(Duration.ofDays(30)), issued.expiresAt());
            assertEquals("MOBILE", captureSaved().getClientType());
        }

        @Test
        @DisplayName("DB chỉ lưu SHA-256 (64 ký tự hex), không lưu token gốc")
        void storesHashNotRawToken() throws Exception {
            RefreshTokenService.IssuedToken issued = service.issueNewFamily(userId, "WEB");

            RefreshToken saved = captureSaved();
            assertNotEquals(issued.raw(), saved.getTokenHash());
            assertEquals(sha256(issued.raw()), saved.getTokenHash());
            assertEquals(64, saved.getTokenHash().length());
            assertTrue(saved.getTokenHash().matches("[0-9a-f]{64}"));
        }

        @Test
        @DisplayName("Token gốc là base64url 32 byte (43 ký tự, không padding)")
        void rawTokenFormat() {
            String raw = service.issueNewFamily(userId, "WEB").raw();

            assertEquals(43, raw.length());
            assertTrue(raw.matches("[A-Za-z0-9_-]+"));
        }

        @Test
        @DisplayName("Mỗi lần login tạo token và family mới")
        void eachLogin_NewTokenAndNewFamily() {
            String raw1 = service.issueNewFamily(userId, "WEB").raw();
            String raw2 = service.issueNewFamily(userId, "WEB").raw();

            ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
            verify(repository, times(2)).save(captor.capture());

            assertNotEquals(raw1, raw2);
            assertNotEquals(captor.getAllValues().get(0).getFamilyId(),
                    captor.getAllValues().get(1).getFamilyId());
            assertNotNull(captor.getAllValues().get(0).getFamilyId());
        }
    }

    // =========================================================
    // ROTATE (/auth/refresh)
    // =========================================================

    @Nested
    @DisplayName("rotate")
    class RotateTests {

        @Test
        @DisplayName("Thành công - thu hồi token cũ, cấp token mới cùng family và clientType")
        void success_RotatesWithinFamily() throws Exception {
            String raw = "old-raw-token";
            Instant expiresAt = Instant.now().plus(Duration.ofDays(3));
            when(repository.findByTokenHash(sha256(raw)))
                    .thenReturn(Optional.of(storedToken(raw, "MOBILE", expiresAt, null)));
            when(userQueryApi.findCredentialsById(userId))
                    .thenReturn(Optional.of(credentials(UserStatus.ACTIVE)));
            when(repository.revokeIfActive(eq(tokenId), any(Instant.class))).thenReturn(1);

            RefreshTokenService.Rotation rotation = service.rotate(raw);

            assertEquals(userId, rotation.user().userId());
            assertNotEquals(raw, rotation.refreshToken().raw());

            RefreshToken saved = captureSaved();
            assertEquals(familyId, saved.getFamilyId());
            assertEquals("MOBILE", saved.getClientType());
            assertEquals(userId, saved.getUserId());
            assertEquals(sha256(rotation.refreshToken().raw()), saved.getTokenHash());

            // Token mới tính hạn lại từ bây giờ (MOBILE 30 ngày), không kế thừa hạn của token cũ
            assertAround(Instant.now().plus(Duration.ofDays(30)), rotation.refreshToken().expiresAt());

            verify(repository).revokeIfActive(eq(tokenId), any(Instant.class));
            verify(repository, never()).revokeFamily(any(), any());
        }

        @ParameterizedTest(name = "token = \"{0}\"")
        @NullAndEmptySource
        @ValueSource(strings = {"   "})
        @DisplayName("Token null/rỗng - REFRESH_TOKEN_INVALID, không truy vấn DB")
        void blankToken_Invalid(String raw) {
            BusinessException ex = assertThrows(BusinessException.class, () -> service.rotate(raw));

            assertEquals(ErrorCode.REFRESH_TOKEN_INVALID, ex.getErrorCode());
            verifyNoInteractions(repository, userQueryApi);
        }

        @Test
        @DisplayName("Token không tồn tại - REFRESH_TOKEN_INVALID")
        void unknownToken_Invalid() {
            when(repository.findByTokenHash(anyString())).thenReturn(Optional.empty());

            BusinessException ex = assertThrows(BusinessException.class, () -> service.rotate("unknown"));

            assertEquals(ErrorCode.REFRESH_TOKEN_INVALID, ex.getErrorCode());
            verify(repository, never()).save(any());
            verifyNoInteractions(userQueryApi);
        }

        @Test
        @DisplayName("Token hết hạn - REFRESH_TOKEN_INVALID, không cấp token mới")
        void expiredToken_Invalid() throws Exception {
            String raw = "expired";
            when(repository.findByTokenHash(sha256(raw))).thenReturn(Optional.of(
                    storedToken(raw, "WEB", Instant.now().minusSeconds(1), null)));

            BusinessException ex = assertThrows(BusinessException.class, () -> service.rotate(raw));

            assertEquals(ErrorCode.REFRESH_TOKEN_INVALID, ex.getErrorCode());
            verify(repository, never()).save(any());
            verify(repository, never()).revokeIfActive(any(), any());
            verifyNoInteractions(userQueryApi);
        }

        @Test
        @DisplayName("Dùng lại token đã xoay (nghi bị đánh cắp) - hủy cả family, REFRESH_TOKEN_REVOKED")
        void reusedToken_RevokesFamily() throws Exception {
            String raw = "already-rotated";
            when(repository.findByTokenHash(sha256(raw))).thenReturn(Optional.of(
                    storedToken(raw, "WEB", Instant.now().plus(Duration.ofDays(5)),
                            Instant.now().minusSeconds(60))));

            BusinessException ex = assertThrows(BusinessException.class, () -> service.rotate(raw));

            assertEquals(ErrorCode.REFRESH_TOKEN_REVOKED, ex.getErrorCode());
            verify(repository).revokeFamily(eq(familyId), any(Instant.class));
            verify(repository, never()).save(any());
            verifyNoInteractions(userQueryApi);
        }

        @Test
        @DisplayName("User không còn tồn tại - hủy family, USER_NOT_ACTIVE")
        void userMissing_RevokesFamily() throws Exception {
            String raw = "valid";
            when(repository.findByTokenHash(sha256(raw))).thenReturn(Optional.of(
                    storedToken(raw, "WEB", Instant.now().plus(Duration.ofDays(5)), null)));
            when(userQueryApi.findCredentialsById(userId)).thenReturn(Optional.empty());

            BusinessException ex = assertThrows(BusinessException.class, () -> service.rotate(raw));

            assertEquals(ErrorCode.USER_NOT_ACTIVE, ex.getErrorCode());
            verify(repository).revokeFamily(eq(familyId), any(Instant.class));
            verify(repository, never()).save(any());
        }

        @ParameterizedTest
        @EnumSource(value = UserStatus.class, names = {"INACTIVE", "BANNED"})
        @DisplayName("User không ACTIVE - hủy family, USER_NOT_ACTIVE")
        void userNotActive_RevokesFamily(UserStatus status) throws Exception {
            String raw = "valid";
            when(repository.findByTokenHash(sha256(raw))).thenReturn(Optional.of(
                    storedToken(raw, "WEB", Instant.now().plus(Duration.ofDays(5)), null)));
            when(userQueryApi.findCredentialsById(userId)).thenReturn(Optional.of(credentials(status)));

            BusinessException ex = assertThrows(BusinessException.class, () -> service.rotate(raw));

            assertEquals(ErrorCode.USER_NOT_ACTIVE, ex.getErrorCode());
            verify(repository).revokeFamily(eq(familyId), any(Instant.class));
            verify(repository, never()).revokeIfActive(any(), any());
            verify(repository, never()).save(any());
        }

        @Test
        @DisplayName("2 request song song cùng token - request thua bị REVOKED và hủy family")
        void concurrentRotation_LoserRevokesFamily() throws Exception {
            String raw = "valid";
            when(repository.findByTokenHash(sha256(raw))).thenReturn(Optional.of(
                    storedToken(raw, "WEB", Instant.now().plus(Duration.ofDays(5)), null)));
            when(userQueryApi.findCredentialsById(userId))
                    .thenReturn(Optional.of(credentials(UserStatus.ACTIVE)));
            when(repository.revokeIfActive(eq(tokenId), any(Instant.class))).thenReturn(0);

            BusinessException ex = assertThrows(BusinessException.class, () -> service.rotate(raw));

            assertEquals(ErrorCode.REFRESH_TOKEN_REVOKED, ex.getErrorCode());
            verify(repository).revokeFamily(eq(familyId), any(Instant.class));
            verify(repository, never()).save(any());
        }
    }

    // =========================================================
    // REVOKE (logout)
    // =========================================================

    @Nested
    @DisplayName("revoke / revokeAllForUser")
    class RevokeTests {

        @Test
        @DisplayName("logout - thu hồi cả family của token")
        void revoke_RevokesFamily() throws Exception {
            String raw = "valid";
            when(repository.findByTokenHash(sha256(raw))).thenReturn(Optional.of(
                    storedToken(raw, "WEB", Instant.now().plus(Duration.ofDays(5)), null)));

            service.revoke(raw);

            verify(repository).revokeFamily(eq(familyId), any(Instant.class));
        }

        @Test
        @DisplayName("logout với token không tồn tại - im lặng, không lỗi")
        void revoke_UnknownToken_Silent() {
            when(repository.findByTokenHash(anyString())).thenReturn(Optional.empty());

            assertDoesNotThrow(() -> service.revoke("unknown"));

            verify(repository, never()).revokeFamily(any(), any());
        }

        @ParameterizedTest(name = "token = \"{0}\"")
        @NullAndEmptySource
        @DisplayName("logout với token null/rỗng - không chạm DB")
        void revoke_Blank_NoInteraction(String raw) {
            assertDoesNotThrow(() -> service.revoke(raw));

            verifyNoInteractions(repository);
        }

        @Test
        @DisplayName("logout-all - thu hồi mọi refresh token của user")
        void revokeAllForUser() {
            service.revokeAllForUser(userId);

            verify(repository).revokeAllByUser(eq(userId), any(Instant.class));
            verifyNoMoreInteractions(repository);
        }
    }
}
