package com.socialnetwork.module.file.internal.repository;

import java.util.List;

import org.springframework.data.repository.query.Param;

import org.springframework.data.jpa.repository.Query;

import org.springframework.data.jpa.repository.Modifying;

import com.socialnetwork.module.file.internal.entity.FileEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface FileRepository extends JpaRepository<FileEntity, UUID> {

    @Query("SELECT f FROM FileEntity f WHERE f.uploadedBy = :userId")
    List<FileEntity> findAllByUploader(@Param("userId") UUID userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM FileEntity f WHERE f.uploadedBy = :userId")
    int deleteAllByUploader(@Param("userId") UUID userId);
}
