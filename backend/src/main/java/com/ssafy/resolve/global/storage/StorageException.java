package com.ssafy.resolve.global.storage;

/** 저장소 입출력 실패 (디스크 오류 · 권한 등). 사용자 입력 문제가 아니라 서버 문제다. */
public class StorageException extends RuntimeException {

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
