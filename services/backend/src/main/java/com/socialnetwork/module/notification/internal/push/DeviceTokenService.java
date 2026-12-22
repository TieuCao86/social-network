package com.socialnetwork.module.notification.internal.push;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DeviceTokenService {

    private final DeviceTokenRepository repository;

    /** 1 token = 1 thiết bị. Đăng nhập tài khoản khác trên cùng máy thì chuyển token sang người mới. */
    @Transactional
    public void register(UUID me, String token, String platform) {
        DeviceToken t = repository.findByToken(token)
                .orElseGet(() -> DeviceToken.builder().token(token).build());
        t.setUserId(me);
        t.setPlatform(platform);
        repository.save(t);
    }

    @Transactional
    public void unregister(UUID me, String token) {
        repository.deleteByTokenAndUserId(token, me);
    }
}