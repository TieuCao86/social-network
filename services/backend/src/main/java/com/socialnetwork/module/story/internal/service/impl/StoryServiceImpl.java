package com.socialnetwork.module.story.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.file.api.FileInfo;
import com.socialnetwork.module.file.api.FileQueryApi;
import com.socialnetwork.module.relationship.api.GraphQueryApi;
import com.socialnetwork.module.story.internal.dto.request.StoryCreateRequest;
import com.socialnetwork.module.story.internal.dto.response.StoryAuthorResponse;
import com.socialnetwork.module.story.internal.dto.response.StoryGroupResponse;
import com.socialnetwork.module.story.internal.dto.response.StoryResponse;
import com.socialnetwork.module.story.internal.dto.response.StoryViewerResponse;
import com.socialnetwork.module.story.internal.entity.Story;
import com.socialnetwork.module.story.internal.entity.StoryMediaType;
import com.socialnetwork.module.story.internal.entity.StoryView;
import com.socialnetwork.module.story.internal.repository.StoryRepository;
import com.socialnetwork.module.story.internal.repository.StoryViewRepository;
import com.socialnetwork.module.story.internal.service.StoryService;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StoryServiceImpl implements StoryService {

    static final Duration TTL = Duration.ofHours(24);
    /** Chặn spam: tối đa ngần này tin còn hạn cùng lúc */
    static final int MAX_ACTIVE = 30;

    private final StoryRepository storyRepository;
    private final StoryViewRepository viewRepository;
    private final GraphQueryApi graphQueryApi;
    private final UserQueryApi userQueryApi;
    private final FileQueryApi fileQueryApi;

    // ------------------------------------------------------------------ tạo, xoá

    @Override
    @Transactional
    public StoryResponse create(UUID me, StoryCreateRequest req) {
        String caption = req.caption() == null ? null : req.caption().strip();
        if (caption != null && caption.isEmpty()) {
            caption = null;
        }

        if (req.fileId() != null) {
            if (req.mediaType() == null) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST);
            }
            FileInfo file = fileQueryApi.assertOwnedBy(List.of(req.fileId()), me).get(req.fileId());
            String ct = file == null || file.contentType() == null ? "" : file.contentType();
            boolean ok = req.mediaType() == StoryMediaType.IMAGE ? ct.startsWith("image/") : ct.startsWith("video/");
            if (!ok) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST);
            }
        } else if (caption == null) {
            throw new BusinessException(ErrorCode.STORY_EMPTY);
        }

        Instant now = Instant.now();
        if (storyRepository.countByAuthorIdAndExpiresAtAfter(me, now) >= MAX_ACTIVE) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS);
        }

        Story s = storyRepository.saveAndFlush(Story.builder()
                .authorId(me)
                .fileId(req.fileId())
                .mediaType(req.fileId() == null ? null : req.mediaType())
                .caption(caption)
                .background(req.fileId() == null ? (req.background() == null ? "teal" : req.background()) : null)
                .expiresAt(now.plus(TTL))
                .build());

        return toResponse(s, me, false, 0L);
    }

    @Override
    @Transactional
    public void delete(UUID me, UUID storyId) {
        Story s = storyRepository.findById(storyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!s.getAuthorId().equals(me)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        storyRepository.delete(s);
    }

    // ------------------------------------------------------------------ xem

    @Override
    @Transactional(readOnly = true)
    public List<StoryGroupResponse> getFeed(UUID me) {
        Set<UUID> blocked = graphQueryApi.findBlockedUserIds(me);
        Set<UUID> authorIds = new LinkedHashSet<>();
        authorIds.add(me);
        authorIds.addAll(graphQueryApi.findFriendIds(me));
        authorIds.addAll(graphQueryApi.findFollowingIds(me));
        authorIds.removeAll(blocked);

        List<Story> stories = storyRepository.findActiveByAuthors(authorIds, Instant.now());
        if (stories.isEmpty()) {
            return List.of();
        }

        List<UUID> ids = stories.stream().map(Story::getId).toList();
        Set<UUID> viewed = new HashSet<>(viewRepository.findViewedStoryIds(me, ids));

        List<UUID> mine = stories.stream().filter(s -> s.getAuthorId().equals(me)).map(Story::getId).toList();
        Map<UUID, Long> counts = mine.isEmpty() ? Map.of()
                : viewRepository.countViews(mine, me).stream()
                .collect(Collectors.toMap(r -> (UUID) r[0], r -> ((Number) r[1]).longValue()));

        Map<UUID, List<Story>> byAuthor = stories.stream()
                .collect(Collectors.groupingBy(Story::getAuthorId, LinkedHashMap::new, Collectors.toList()));
        Map<UUID, UserSummary> users = userQueryApi.findSummaries(byAuthor.keySet());

        List<StoryGroupResponse> groups = new ArrayList<>();
        byAuthor.forEach((authorId, list) -> {
            UserSummary u = users.get(authorId);
            if (u == null) {
                return; // tài khoản đã xoá
            }
            boolean isMine = authorId.equals(me);
            List<StoryResponse> items = list.stream()
                    .map(s -> toResponse(s, me, viewed.contains(s.getId()),
                            isMine ? counts.getOrDefault(s.getId(), 0L) : null))
                    .toList();
            boolean hasUnseen = !isMine && items.stream().anyMatch(i -> !i.viewedByMe());
            groups.add(new StoryGroupResponse(author(u), items, hasUnseen));
        });

        Comparator<StoryGroupResponse> order = Comparator
                .comparing((StoryGroupResponse g) -> !g.author().userId().equals(me)) // mình trước
                .thenComparing(g -> !g.hasUnseen())                                    // chưa xem trước
                .thenComparing(g -> g.stories().get(g.stories().size() - 1).createdAt(), Comparator.reverseOrder());
        groups.sort(order);
        return groups;
    }

    @Override
    @Transactional
    public void markViewed(UUID me, UUID storyId) {
        Story s = requireVisible(me, storyId);
        StoryView.Id id = new StoryView.Id(s.getId(), me);
        if (!viewRepository.existsById(id)) {
            viewRepository.save(new StoryView(id, Instant.now()));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<StoryViewerResponse> getViewers(UUID me, UUID storyId) {
        Story s = storyRepository.findById(storyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!s.getAuthorId().equals(me)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        List<StoryView> views = viewRepository.findViewers(storyId, me);
        Map<UUID, UserSummary> users = userQueryApi.findSummaries(
                views.stream().map(v -> v.getId().getViewerId()).toList());
        return views.stream()
                .filter(v -> users.containsKey(v.getId().getViewerId()))
                .map(v -> new StoryViewerResponse(author(users.get(v.getId().getViewerId())), v.getViewedAt()))
                .toList();
    }

    // ------------------------------------------------------------------ helpers

    /** Tin còn hạn và mình được xem (tác giả là mình, bạn bè hoặc người mình theo dõi, không chặn nhau) */
    private Story requireVisible(UUID me, UUID storyId) {
        Story s = storyRepository.findById(storyId)
                .filter(x -> x.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        UUID author = s.getAuthorId();
        if (author.equals(me)) {
            return s;
        }
        boolean allowed = !graphQueryApi.findBlockedUserIds(me).contains(author)
                && (graphQueryApi.findFriendIds(me).contains(author) || graphQueryApi.findFollowingIds(me).contains(author));
        if (!allowed) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        return s;
    }

    private StoryAuthorResponse author(UserSummary u) {
        return new StoryAuthorResponse(u.userId(), u.username(), u.fullName(), fileQueryApi.urlOf(u.avatarFileId()));
    }

    private StoryResponse toResponse(Story s, UUID me, boolean viewed, Long viewCount) {
        return new StoryResponse(
                s.getId(), s.getAuthorId(),
                s.getFileId() == null ? null : fileQueryApi.urlOf(s.getFileId()),
                s.getMediaType(), s.getCaption(), s.getBackground(),
                s.getCreatedAt(), s.getExpiresAt(),
                viewed || s.getAuthorId().equals(me), viewCount);
    }
}
