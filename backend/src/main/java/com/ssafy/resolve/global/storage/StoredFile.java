package com.ssafy.resolve.global.storage;

import java.time.Instant;

/** 저장소에 있는 파일 하나 (기록 없는 파일 점검용) */
public record StoredFile(String key, Instant lastModified) {
}
