package com.ssafy.resolve.global.storage;

import java.util.List;
import java.util.Optional;
import org.springframework.core.io.Resource;

/**
 * 업로드 파일 저장소. 서비스는 파일 경로가 아니라 키(상대 경로 문자열, 예: community/2026/12/abc.jpg)만 다룬다.
 * 지금은 로컬 디스크(LocalStorageService)만 있고, 나중에 S3 등으로 바꿀 때 이 인터페이스의 구현을 추가한다.
 */
public interface StorageService {

    /** 키 위치에 저장한다. 같은 키가 있으면 덮어쓴다. 실패하면 StorageException */
    void save(String key, byte[] bytes);

    /** 키의 파일. 없으면 empty */
    Optional<Resource> load(String key);

    /** 키의 파일을 지운다. 이미 없으면 그대로 성공으로 본다. 지우지 못하면 StorageException */
    void delete(String key);

    /** prefix(폴더 키) 아래의 모든 파일. 폴더가 없으면 빈 목록. 실패하면 StorageException */
    List<StoredFile> list(String prefix);
}
