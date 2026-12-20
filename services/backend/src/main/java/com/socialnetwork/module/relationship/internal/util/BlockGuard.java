package com.socialnetwork.module.relationship.internal.util;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.relationship.internal.repository.BlockRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class BlockGuard {

    private final BlockRepository blockRepository;

    /** Ném lỗi nếu 1 trong 2 người đang chặn người kia. */
    public void ensureNotBlocked(UUID me, UUID target) {
        if (blockRepository.existsByBlockerIdAndBlockedId(me, target)) {
            throw new BusinessException(ErrorCode.BLOCKING_USER);
        }
        if (blockRepository.existsByBlockerIdAndBlockedId(target, me)) {
            throw new BusinessException(ErrorCode.BLOCKED_BY_USER);
        }
    }
}