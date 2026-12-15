/**
 * Module relationship: Quan hệ (bạn bè, follow, chặn).
 *
 * <p>Module khác chỉ được dùng các package đánh dấu {@code @NamedInterface} (api/...);
 * mọi thứ trong {@code internal} là riêng của module. Spring Modulith kiểm tra luật này
 * trong ModularityTest.
 */
@ApplicationModule(displayName = "Quan hệ (bạn bè, follow, chặn)")
package com.socialnetwork.module.relationship;

import org.springframework.modulith.ApplicationModule;
