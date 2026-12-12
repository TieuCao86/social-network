package com.socialnetwork.common.security;

import com.socialnetwork.module.user.entity.User;
import com.socialnetwork.module.user.entity.UserRole;
import com.socialnetwork.module.user.entity.UserStatus;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Principal nhẹ, dựng từ claim JWT, không giữ entity User.
 */
@Getter
public class CustomUserDetails implements UserDetails {

    private final UUID userId;
    private final String username;
    private final UserRole role;
    private final UserStatus status;

    public CustomUserDetails(
            UUID userId,
            String username,
            UserRole role,
            UserStatus status
    ) {
        this.userId = userId;
        this.username = username;
        this.role = role;
        this.status = status;
    }

    public CustomUserDetails(User user) {
        this(
                user.getId(),
                user.getUsername(),
                user.getRole(),
                user.getStatus()
        );
    }

    public static CustomUserDetails from(JwtPayload payload) {
        return new CustomUserDetails(
                payload.userId(),
                payload.username(),
                payload.role(),
                payload.status()
        );
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    /**
     * Không còn giữ password hash trong principal.
     */
    @Override
    public String getPassword() {
        return null;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return status == UserStatus.ACTIVE;
    }
}
