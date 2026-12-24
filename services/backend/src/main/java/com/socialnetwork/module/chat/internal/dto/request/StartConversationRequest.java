package com.socialnetwork.module.chat.internal.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record StartConversationRequest(@NotNull UUID userId) {}
