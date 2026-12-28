package com.socialnetwork.module.user.internal.repository;

import com.socialnetwork.module.user.internal.entity.UserSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

import java.util.Optional;
import java.util.UUID;

public interface UserSettingRepository
        extends JpaRepository<UserSetting, UUID> {

    Optional<UserSetting> findByUserId(UUID userId);

    boolean existsByUserId(UUID userId);

    @Query("SELECT s.userId FROM UserSetting s WHERE s.searchable = false")
    List<UUID> findUserIdsHiddenFromSearch();

    List<UserSetting> findByUserIdIn(Collection<UUID> userIds);
}