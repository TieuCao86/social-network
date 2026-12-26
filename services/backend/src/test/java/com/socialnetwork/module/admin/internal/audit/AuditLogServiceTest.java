package com.socialnetwork.module.admin.internal.audit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditLogServiceTest {

    @Mock AuditLogRepository repository;
    @InjectMocks AuditLogService service;

    @Test
    void record_savesAndTruncatesDetail() {
        UUID actor = UUID.randomUUID();
        service.record(actor, "REPORT_STATUS_CHANGED", "REPORT", "r1", "x".repeat(1500));

        verify(repository).save(argThat((AuditLog l) -> l.getActorId().equals(actor)
                && l.getDetail().length() == AuditLogService.MAX_DETAIL
                && l.getAction().equals("REPORT_STATUS_CHANGED")));
    }

    @Test
    void record_neverThrows() {
        when(repository.save(any())).thenThrow(new RuntimeException("db down"));

        service.record(null, "A", null, null, null); // không ném lỗi
    }

    @Test
    void cut_handlesNull() {
        assertThat(AuditLogService.cut(null, 5)).isNull();
        assertThat(AuditLogService.cut("abcdef", 3)).isEqualTo("abc");
    }
}
