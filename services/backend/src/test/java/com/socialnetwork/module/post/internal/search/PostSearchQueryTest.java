package com.socialnetwork.module.post.internal.search;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PostSearchQueryTest {

    @Test
    void buildsPrefixQueryFromWords() {
        assertThat(PostSearchQuery.toTsQuery("Xin chào  các bạn"))
                .contains("xin:* & chào:* & các:* & bạn:*");
    }

    @Test
    void stripsTsQuerySyntaxAndPunctuation() {
        assertThat(PostSearchQuery.toTsQuery("a & b | !c ' : (d)"))
                .contains("a:* & b:* & c:* & d:*");
    }

    @Test
    void emptyWhenNoLettersOrDigits() {
        assertThat(PostSearchQuery.toTsQuery("  &|!  ")).isEmpty();
        assertThat(PostSearchQuery.toTsQuery(null)).isEmpty();
    }

    @Test
    void limitsNumberOfTermsAndDropsDuplicates() {
        assertThat(PostSearchQuery.toTsQuery("a a b c d e f g h"))
                .contains("a:* & b:* & c:* & d:* & e:* & f:*");
    }
}
