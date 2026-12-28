package com.socialnetwork.common.text;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MentionParserTest {

    @Test
    void extractsUsernamesLowercasedAndUnique() {
        assertThat(MentionParser.extract("Chào @AnhThu và @bao_99, @anhthu nữa"))
                .containsExactly("anhthu", "bao_99");
    }

    @Test
    void ignoresEmailsAndTrailingDots() {
        assertThat(MentionParser.extract("Mail a@b.com cho @minh.")).containsExactly("minh");
    }

    @Test
    void emptyForNullOrNoMention() {
        assertThat(MentionParser.extract(null)).isEmpty();
        assertThat(MentionParser.extract("không có ai")).isEmpty();
        assertThat(MentionParser.extract("@a")).isEmpty(); // quá ngắn
    }
}
