/**
 * Module auth: Xác thực.
 *
 * <p>Module khác chỉ được dùng các package đánh dấu {@code @NamedInterface} (api/...);
 * mọi thứ trong {@code internal} là riêng của module. Spring Modulith kiểm tra luật này
 * trong ModularityTest.
 */
@ApplicationModule(displayName = "Xác thực")
package com.socialnetwork.module.auth;

import org.springframework.modulith.ApplicationModule;
