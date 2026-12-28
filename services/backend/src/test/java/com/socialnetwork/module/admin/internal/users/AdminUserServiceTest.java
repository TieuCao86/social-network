package com.socialnetwork.module.admin.internal.users;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.admin.api.AuditLogApi;
import com.socialnetwork.module.file.api.FileQueryApi;
import com.socialnetwork.module.user.api.UserModerationApi;
import com.socialnetwork.module.user.api.UserRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

    @Mock JdbcTemplate jdbc;
    @Mock UserModerationApi moderation;
    @Mock AuditLogApi audit;
    @Mock FileQueryApi fileQueryApi;
    @InjectMocks AdminUserService service;

    private final UUID admin = UUID.randomUUID();
    private final UUID user = UUID.randomUUID();

    @Test
    void ban_recordsAuditAndUsesDays() {
        when(moderation.roleOf(user)).thenReturn(UserRole.USER);

        service.ban(admin, user, 7, "spam");

        verify(moderation).ban(eq(user), notNull(), eq("spam"));
        verify(audit).record(eq(admin), eq("USER_BANNED"), eq("USER"), eq(user.toString()), contains("7 ngày"));
    }

    @Test
    void ban_permanentWhenDaysNull() {
        when(moderation.roleOf(user)).thenReturn(UserRole.USER);
        service.ban(admin, user, null, null);
        verify(moderation).ban(user, null, null);
    }

    @Test
    void cannotBanSelfOrAdmins() {
        assertThatThrownBy(() -> service.ban(admin, admin, 1, null))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ADMIN_ACTION_NOT_ALLOWED);

        when(moderation.roleOf(user)).thenReturn(UserRole.ADMIN);
        assertThatThrownBy(() -> service.ban(admin, user, 1, null)).isInstanceOf(BusinessException.class);
        verify(moderation, never()).ban(any(), any(), any());
    }

    @Test
    void ban_rejectsInvalidDays() {
        when(moderation.roleOf(user)).thenReturn(UserRole.USER);
        assertThatThrownBy(() -> service.ban(admin, user, 0, null)).isInstanceOf(BusinessException.class);
    }

    @Test
    void changeRole_skipsWhenSame_andCannotChangeSelf() {
        when(moderation.roleOf(user)).thenReturn(UserRole.MODERATOR);
        service.changeRole(admin, user, UserRole.MODERATOR);
        verify(moderation, never()).changeRole(any(), any());

        assertThatThrownBy(() -> service.changeRole(admin, admin, UserRole.USER)).isInstanceOf(BusinessException.class);
    }
}
