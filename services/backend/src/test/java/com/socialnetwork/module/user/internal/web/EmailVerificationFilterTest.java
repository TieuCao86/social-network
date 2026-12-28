package com.socialnetwork.module.user.internal.web;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EmailVerificationFilterTest {

    @Test
    void allowsAccountAndSettingsPaths() {
        assertThat(EmailVerificationFilter.isAllowed("/api/auth/email-verification/verify")).isTrue();
        assertThat(EmailVerificationFilter.isAllowed("/api/users/me/settings")).isTrue();
        assertThat(EmailVerificationFilter.isAllowed("/api/users/profile")).isTrue();
        assertThat(EmailVerificationFilter.isAllowed("/api/chat/conversations/123/read")).isTrue();
    }

    @Test
    void blocksContentCreation() {
        assertThat(EmailVerificationFilter.isAllowed("/api/posts")).isFalse();
        assertThat(EmailVerificationFilter.isAllowed("/api/comments/posts/1")).isFalse();
        assertThat(EmailVerificationFilter.isAllowed("/api/chat/conversations/123/messages")).isFalse();
        assertThat(EmailVerificationFilter.isAllowed("/api/relationships/friends/1")).isFalse();
    }
}
