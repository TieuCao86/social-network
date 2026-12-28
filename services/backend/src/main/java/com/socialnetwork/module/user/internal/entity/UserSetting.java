package com.socialnetwork.module.user.internal.entity;

import com.socialnetwork.common.entity.BaseChildEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.UUID;

@Entity
@Table(schema = "identity", name = "user_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class UserSetting extends BaseChildEntity {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Builder.Default
    @Column(nullable = false)
    private boolean privateAccount = false;

    @Builder.Default
    @Column(nullable = false)
    private boolean allowTagging = true;

    @Builder.Default
    @Column(nullable = false, length = 10)
    private String language = "vi";

    @Builder.Default
    @Column(nullable = false, length = 20)
    private String theme = "SYSTEM";

    /** Ai được nhắn tin cho mình: EVERYONE | FRIENDS | NOBODY */
    @Builder.Default
    @Column(name = "message_privacy", nullable = false, length = 20)
    private String messagePrivacy = "EVERYONE";

    /** false: không xuất hiện trong kết quả tìm kiếm người */
    @Builder.Default
    @Column(nullable = false)
    private boolean searchable = true;

    @Builder.Default
    @Column(name = "notify_reactions", nullable = false)
    private boolean notifyReactions = true;

    @Builder.Default
    @Column(name = "notify_comments", nullable = false)
    private boolean notifyComments = true;

    @Builder.Default
    @Column(name = "notify_friend_requests", nullable = false)
    private boolean notifyFriendRequests = true;

    @Builder.Default
    @Column(name = "notify_followers", nullable = false)
    private boolean notifyFollowers = true;

    @Builder.Default
    @Column(name = "notify_mentions", nullable = false)
    private boolean notifyMentions = true;

    @Builder.Default
    @Column(name = "notify_shares", nullable = false)
    private boolean notifyShares = true;
}