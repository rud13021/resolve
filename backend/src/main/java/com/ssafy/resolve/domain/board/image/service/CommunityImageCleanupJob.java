package com.ssafy.resolve.domain.board.image.service;

import com.ssafy.resolve.domain.board.image.dto.CommunityImage;
import com.ssafy.resolve.domain.board.image.mapper.CommunityImageMapper;
import com.ssafy.resolve.global.storage.StorageService;
import com.ssafy.resolve.global.storage.StoredFile;
import com.ssafy.resolve.global.storage.UploadProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionOperations;

/**
 * 커뮤니티 이미지 정리 (docs/design/community_image.md 8단계)
 * - 매시(app.upload.cleanup-cron): 업로드만 하고 안 쓴 · 수정으로 빠진 지 24시간 지난 TEMP, 글 · 댓글이 지워진 이미지를 지운다.
 * - 한 건씩 짧은 트랜잭션에서 "조건 다시 확인 + 잠금 → 파일 삭제 → 기록 삭제" 순서로 지운다.
 *   파일을 못 지우면 기록을 남겨 다음에 다시 시도하고, 파일만 지워지고 기록이 남으면 다음에 기록을 지운다.
 *   (기록을 먼저 지우면 파일 경로를 잃어 파일이 영영 남는다)
 * - (기본 꺼 둠) 주 1회 기록 없는 파일 점검: 7일 넘은 파일 중 기록이 없는 것을 지운다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CommunityImageCleanupJob {

    static final int BATCH_SIZE = 200;
    static final String PREFIX = "community";
    static final Duration ORPHAN_FILE_AGE = Duration.ofDays(7);

    private final CommunityImageMapper communityImageMapper;
    private final StorageService storageService;
    private final UploadProperties uploadProperties;
    private final TransactionOperations transactionOperations;
    private final Clock clock;

    @Scheduled(cron = "${app.upload.cleanup-cron}")
    public void scheduledCleanUp() {
        int deleted = cleanUp();
        if (deleted > 0) {
            log.info("커뮤니티 이미지 {}건을 정리했습니다.", deleted);
        }
    }

    /** 정리 대상을 한 번에 최대 BATCH_SIZE 건 지운다. 지운 건수를 돌려준다. */
    public int cleanUp() {
        int hours = uploadProperties.tempRetentionHours();
        List<Long> ids = communityImageMapper.findCleanupTargetIds(hours, BATCH_SIZE);
        int deleted = 0;
        for (Long imageId : ids) {
            try {
                if (Boolean.TRUE.equals(transactionOperations.execute(status -> cleanOne(imageId, hours)))) {
                    deleted++;
                }
            } catch (RuntimeException e) {
                // 파일 삭제 실패 등 → 기록은 롤백되어 남고 다음 실행 때 다시 시도한다.
                log.warn("커뮤니티 이미지 {} 를 정리하지 못했습니다. 다음에 다시 시도합니다.", imageId, e);
            }
        }
        return deleted;
    }

    private boolean cleanOne(Long imageId, int hours) {
        CommunityImage image = communityImageMapper.findCleanableForUpdate(imageId, hours);
        if (image == null) {
            return false; // 그 사이 글에 붙었거나 이미 지워짐
        }
        storageService.delete(image.getStorageKey()); // 이미 없는 파일은 성공으로 본다.
        communityImageMapper.deleteById(imageId);
        return true;
    }

    @Scheduled(cron = "0 30 4 * * SUN")
    public void scheduledOrphanFileScan() {
        if (!uploadProperties.orphanFileScan()) {
            return;
        }
        int deleted = deleteOrphanFiles();
        if (deleted > 0) {
            log.info("기록 없는 커뮤니티 이미지 파일 {}개를 지웠습니다.", deleted);
        }
    }

    /** 7일 넘었는데 기록이 없는 파일을 지운다. (업로드 중 서버가 죽음 · 회원 행 실제 삭제 등) 지운 개수를 돌려준다. */
    public int deleteOrphanFiles() {
        Instant threshold = clock.instant().minus(ORPHAN_FILE_AGE);
        int deleted = 0;
        for (StoredFile file : storageService.list(PREFIX)) {
            if (!file.lastModified().isBefore(threshold) || communityImageMapper.existsByStorageKey(file.key())) {
                continue;
            }
            try {
                storageService.delete(file.key());
                deleted++;
            } catch (RuntimeException e) {
                log.warn("기록 없는 파일 {} 을 지우지 못했습니다.", file.key(), e);
            }
        }
        return deleted;
    }
}
