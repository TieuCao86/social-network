package com.socialnetwork.support;

import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.user.internal.entity.User;

/**
 * Dựng principal từ entity User cho test.
 * (CustomUserDetails ở common không còn phụ thuộc entity của module user.)
 */
public final class TestPrincipals {

    private TestPrincipals() {
    }

    public static CustomUserDetails of(User user) {
        return new CustomUserDetails(
                user.getId(),
                user.getUsername(),
                user.getRole(),
                user.getStatus()
        );
    }
}
