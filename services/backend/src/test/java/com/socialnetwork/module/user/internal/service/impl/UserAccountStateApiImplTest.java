package com.socialnetwork.module.user.internal.service.impl;

import com.socialnetwork.module.user.api.NotificationCategory;
import com.socialnetwork.module.user.api.UserStatus;
import com.socialnetwork.module.user.internal.entity.User;
import com.socialnetwork.module.user.internal.entity.UserSetting;
import com.socialnetwork.module.user.internal.repository.UserRepository;
import com.socialnetwork.module.user.internal.repository.UserSettingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import com.socialnetwork.module.user.internal.cache.UserSummaryCache;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserAccountStateApiImplTest {

    @Mock UserRepository userRepository;
    @Mock UserSettingRepository settingRepository;
    @Spy UserSummaryCache cache = new UserSummaryCache(0);
    @InjectMocks UserAccountStateApiImpl api;

    private final UUID id = UUID.randomUUID();

    private User user(String email, boolean verified) {
        User u = User.builder().username("u").email(email).passwordHash("x").emailVerified(verified).build();
        u.setId(id);
        return u;
    }

    @Test
    void pendingOnlyForUnverifiedEmailAccounts_andCachesVerified() {
        when(userRepository.findById(id)).thenReturn(Optional.of(user("a@b.com", true)));

        assertThat(api.isEmailVerificationPending(id)).isFalse();
        assertThat(api.isEmailVerificationPending(id)).isFalse();
        verify(userRepository, times(1)).findById(id); // lần 2 lấy từ cache
    }

    @Test
    void phoneOnlyAccountIsNotPending() {
        when(userRepository.findById(id)).thenReturn(Optional.of(user(null, false)));
        assertThat(api.isEmailVerificationPending(id)).isFalse();
    }

    @Test
    void unverifiedEmailIsPending_untilMarked() {
        User u = user("a@b.com", false);
        when(userRepository.findById(id)).thenReturn(Optional.of(u));

        assertThat(api.isEmailVerificationPending(id)).isTrue();
        api.markEmailVerified(id);
        assertThat(u.isEmailVerified()).isTrue();
        assertThat(api.isEmailVerificationPending(id)).isFalse();
    }

    @Test
    void expiredBanIsLiftedAutomatically() {
        User u = user("a@b.com", true);
        u.setStatus(UserStatus.BANNED);
        u.setBannedUntil(Instant.now().minus(Duration.ofMinutes(1)));
        when(userRepository.findById(id)).thenReturn(Optional.of(u));

        assertThat(api.findActiveBan(id)).isEmpty();
        assertThat(u.getStatus()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    void activeBanIsReturned() {
        User u = user("a@b.com", true);
        u.setStatus(UserStatus.BANNED);
        u.setBanReason("spam");
        when(userRepository.findById(id)).thenReturn(Optional.of(u));

        assertThat(api.findActiveBan(id)).hasValueSatisfying(b -> {
            assertThat(b.until()).isNull();
            assertThat(b.reason()).isEqualTo("spam");
        });
    }

    @Test
    void mutesFollowSettings_andMentionsRespectAllowTagging() {
        UserSetting s = UserSetting.builder().userId(id).build();
        s.setNotifyReactions(false);
        s.setAllowTagging(false);
        when(settingRepository.findById(id)).thenReturn(Optional.of(s));

        assertThat(api.mutesNotification(id, NotificationCategory.REACTIONS)).isTrue();
        assertThat(api.mutesNotification(id, NotificationCategory.COMMENTS)).isFalse();
        assertThat(api.mutesNotification(id, NotificationCategory.MENTIONS)).isTrue();
    }
}
