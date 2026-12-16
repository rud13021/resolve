package com.ssafy.resolve.global.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 커뮤니티 이미지 업로드 설정 (application.yml 의 app.upload). docs/design/community_image.md 1 · 2 · 8단계
 *
 * @param dir                저장 루트 폴더 (git 제외). 기본 ./uploads
 * @param maxBoardImages     게시글 1개에 넣을 수 있는 이미지 수
 * @param maxCommentImages   댓글 1개에 넣을 수 있는 이미지 수
 * @param dailyLimit         회원 1명이 24시간 동안 올릴 수 있는 이미지 수
 * @param tempLimit          회원 1명이 글에 붙이지 않은 채(TEMP) 쌓아 둘 수 있는 이미지 수
 * @param maxLongEdge        저장할 때 긴 변 최대 px (넘으면 줄인다)
 * @param tempRetentionHours TEMP 이미지를 정리하기 전까지 두는 시간
 * @param cleanupCron        정리 작업 실행 주기 (Spring cron)
 * @param orphanFileScan     기록 없는 파일 점검을 켤지 (기본 false)
 */
@ConfigurationProperties(prefix = "app.upload")
public record UploadProperties(
        String dir,
        int maxBoardImages,
        int maxCommentImages,
        int dailyLimit,
        int tempLimit,
        int maxLongEdge,
        int tempRetentionHours,
        String cleanupCron,
        boolean orphanFileScan
) {
}
