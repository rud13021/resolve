package com.ssafy.resolve.domain.board.image.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.board.image.dto.CommunityImage;
import com.ssafy.resolve.domain.board.image.mapper.CommunityImageMapper;
import com.ssafy.resolve.global.storage.StorageException;
import com.ssafy.resolve.global.storage.StorageService;
import com.ssafy.resolve.global.storage.StoredFile;
import com.ssafy.resolve.global.storage.UploadProperties;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.Mockito;
import org.springframework.transaction.support.TransactionOperations;

/** 정리 작업: 파일 먼저 · 기록 나중, 실패하면 기록 유지 (docs/design/community_image.md 8단계) */
class CommunityImageCleanupJobTest {

    private static final Instant NOW = Instant.parse("2026-12-15T03:00:00Z");

    private CommunityImageMapper mapper;
    private StorageService storage;
    private CommunityImageCleanupJob job;

    @BeforeEach
    void setUp() {
        mapper = mock(CommunityImageMapper.class);
        storage = mock(StorageService.class);
        job = new CommunityImageCleanupJob(mapper, storage,
                new UploadProperties("./uploads", 10, 2, 50, 30, 2048, 24, "-", false),
                TransactionOperations.withoutTransaction(), Clock.fixed(NOW, ZoneId.of("Asia/Seoul")));
    }

    private static CommunityImage image(long id) {
        return CommunityImage.builder().imageId(id).storageKey("community/2026/12/" + id + ".jpg").build();
    }

    @Test
    void 정리_대상은_파일을_먼저_지우고_기록을_지운다() {
        when(mapper.findCleanupTargetIds(24, CommunityImageCleanupJob.BATCH_SIZE)).thenReturn(List.of(1L, 2L));
        when(mapper.findCleanableForUpdate(1L, 24)).thenReturn(image(1));
        when(mapper.findCleanableForUpdate(2L, 24)).thenReturn(image(2));

        assertThat(job.cleanUp()).isEqualTo(2);

        InOrder order = Mockito.inOrder(storage, mapper);
        order.verify(storage).delete("community/2026/12/1.jpg");
        order.verify(mapper).deleteById(1L);
        order.verify(storage).delete("community/2026/12/2.jpg");
        order.verify(mapper).deleteById(2L);
    }

    @Test
    void 그_사이_글에_붙은_이미지는_지우지_않는다() {
        when(mapper.findCleanupTargetIds(24, CommunityImageCleanupJob.BATCH_SIZE)).thenReturn(List.of(1L));
        when(mapper.findCleanableForUpdate(1L, 24)).thenReturn(null);

        assertThat(job.cleanUp()).isZero();
        verify(storage, never()).delete(anyString());
        verify(mapper, never()).deleteById(anyLong());
    }

    @Test
    void 파일을_못_지우면_기록을_남기고_다음_건으로_넘어간다() {
        when(mapper.findCleanupTargetIds(24, CommunityImageCleanupJob.BATCH_SIZE)).thenReturn(List.of(1L, 2L));
        when(mapper.findCleanableForUpdate(1L, 24)).thenReturn(image(1));
        when(mapper.findCleanableForUpdate(2L, 24)).thenReturn(image(2));
        doThrow(new StorageException("disk", new IOException("denied"))).when(storage).delete("community/2026/12/1.jpg");

        assertThat(job.cleanUp()).isEqualTo(1);
        verify(mapper, never()).deleteById(1L);
        verify(mapper).deleteById(2L);
    }

    @Test
    void 기록_없는_파일은_7일이_지난_것만_지운다() {
        Instant old = NOW.minus(Duration.ofDays(8));
        Instant recent = NOW.minus(Duration.ofDays(1));
        when(storage.list("community")).thenReturn(List.of(
                new StoredFile("community/2026/11/orphan.jpg", old),
                new StoredFile("community/2026/11/known.jpg", old),
                new StoredFile("community/2026/12/new.jpg", recent)));
        when(mapper.existsByStorageKey("community/2026/11/known.jpg")).thenReturn(true);

        assertThat(job.deleteOrphanFiles()).isEqualTo(1);
        verify(storage).delete("community/2026/11/orphan.jpg");
        verify(storage, never()).delete("community/2026/11/known.jpg");
        verify(storage, never()).delete("community/2026/12/new.jpg");
    }

    @Test
    void 기록_없는_파일_점검은_설정이_꺼져_있으면_아무것도_하지_않는다() {
        job.scheduledOrphanFileScan();
        verify(storage, never()).list(anyString());
    }
}
