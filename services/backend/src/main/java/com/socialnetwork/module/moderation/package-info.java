/**
 * Module moderation: Báo cáo vi phạm (bài viết, trang cá nhân) và xử lý của admin.
 *
 * <p>Module khác chỉ được dùng các package đánh dấu {@code @NamedInterface} (api/...);
 * mọi thứ trong {@code internal} là riêng của module. Spring Modulith kiểm tra luật này
 * trong ModularityTest.
 */
@ApplicationModule(displayName = "Kiểm duyệt")
package com.socialnetwork.module.moderation;

import org.springframework.modulith.ApplicationModule;