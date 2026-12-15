/**
 * Module notification: Thông báo.
 *
 * <p>Module khác chỉ được dùng các package đánh dấu {@code @NamedInterface} (api/...);
 * mọi thứ trong {@code internal} là riêng của module. Spring Modulith kiểm tra luật này
 * trong ModularityTest.
 */
@ApplicationModule(displayName = "Thông báo")
package com.socialnetwork.module.notification;

import org.springframework.modulith.ApplicationModule;
