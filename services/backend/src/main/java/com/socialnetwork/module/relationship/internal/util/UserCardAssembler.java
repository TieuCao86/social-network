package com.socialnetwork.module.relationship.internal.util;

import com.socialnetwork.module.file.api.FileQueryApi;
import com.socialnetwork.module.relationship.internal.dto.response.UserCardResponse;
import com.socialnetwork.module.relationship.internal.repository.FriendshipRepository;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class UserCardAssembler {

    private final UserQueryApi userQueryApi;
    private final FileQueryApi fileQueryApi;
    private final FriendshipRepository friendshipRepository;

    /** Số bạn chung giữa me và từng người trong ids. 1 query. */
    public Map<UUID, Long> mutualCounts(UUID me, Collection<UUID> ids) {
        if (me == null || ids.isEmpty()) return Map.of();
        return friendshipRepository.countMutualFriends(me, ids).stream()
                .collect(Collectors.toMap(
                        FriendshipRepository.MutualRow::getUserId,
                        FriendshipRepository.MutualRow::getCnt));
    }

    /**
     * Ghép thẻ theo đúng thứ tự ids. 1 query user + 1 query bạn chung (nếu chưa có sẵn).
     * User đã bị xoá/không còn thì bỏ qua thay vì báo lỗi cả trang.
     *
     * @param mutual truyền sẵn (vd. từ truy vấn gợi ý) để khỏi tính lại; null = tự tính
     */
    public List<UserCardResponse> build(UUID me, List<UUID> ids, Map<UUID, Instant> since, Map<UUID, Long> mutual) {
        if (ids.isEmpty()) return List.of();

        Map<UUID, UserSummary> users = userQueryApi.findSummaries(ids);
        Map<UUID, Long> counts = mutual != null ? mutual : mutualCounts(me, ids);

        List<UserCardResponse> out = new ArrayList<>(ids.size());
        for (UUID id : ids) {
            UserSummary u = users.get(id);
            if (u == null) continue;
            out.add(UserCardResponse.builder()
                    .userId(u.userId())
                    .username(u.username())
                    .fullName(u.fullName())
                    .avatarUrl(fileQueryApi.urlOf(u.avatarFileId()))
                    .mutualFriendCount(counts.getOrDefault(id, 0L))
                    .since(since.get(id))
                    .build());
        }
        return out;
    }

    public List<UserCardResponse> build(UUID me, List<UUID> ids, Map<UUID, Instant> since) {
        return build(me, ids, since, null);
    }
}