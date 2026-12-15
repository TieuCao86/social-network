package com.socialnetwork.module.auth.internal.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Builder
@AllArgsConstructor
public class AuthResult {

    private UUID userId;

    private String username;

    private String accessToken;

    private String refreshToken;

    private Instant refreshExpiresAt;
}