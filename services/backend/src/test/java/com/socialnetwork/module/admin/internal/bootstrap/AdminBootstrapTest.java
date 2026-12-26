package com.socialnetwork.module.admin.internal.bootstrap;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AdminBootstrapTest {

    @Test
    void parse_normalizesAndSkipsInvalid() {
        assertThat(AdminBootstrap.parse(" A@b.com, ,c@d.vn,a@B.com, khongphaiemail "))
                .containsExactly("a@b.com", "c@d.vn");
        assertThat(AdminBootstrap.parse("")).isEmpty();
        assertThat(AdminBootstrap.parse(null)).isEmpty();
    }
}
