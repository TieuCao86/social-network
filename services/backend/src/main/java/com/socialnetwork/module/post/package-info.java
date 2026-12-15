/**
 * Module post: Bài viết và reaction.
 *
 * <p>Module khác chỉ được dùng các package đánh dấu {@code @NamedInterface} (api/...);
 * mọi thứ trong {@code internal} là riêng của module. Spring Modulith kiểm tra luật này
 * trong ModularityTest.
 */
@ApplicationModule(displayName = "Bài viết và reaction")
package com.socialnetwork.module.post;

import org.springframework.modulith.ApplicationModule;
