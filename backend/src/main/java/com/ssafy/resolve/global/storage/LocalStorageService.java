package com.ssafy.resolve.global.storage;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 로컬 디스크 저장소. 루트는 app.upload.dir.
 * - 키를 루트 아래 경로로 바꿀 때 루트 밖(../ · 절대 경로)이면 거절한다. (경로 조작 방지는 이 클래스 한 곳에서만 한다)
 * - 같은 폴더에 임시 파일로 쓴 뒤 옮겨서, 반쯤 쓰인 파일이 보이지 않게 한다.
 */
@Component
public class LocalStorageService implements StorageService {

    private final Path root;

    public LocalStorageService(UploadProperties properties) {
        this.root = Paths.get(properties.dir()).toAbsolutePath().normalize();
    }

    @Override
    public void save(String key, byte[] bytes) {
        Path target = resolve(key);
        Path temp = null;
        try {
            Files.createDirectories(target.getParent());
            temp = Files.createTempFile(target.getParent(), ".upload-", ".tmp");
            Files.write(temp, bytes);
            try {
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            deleteQuietly(temp);
            throw new StorageException("파일을 저장하지 못했습니다: " + key, e);
        }
    }

    @Override
    public Optional<Resource> load(String key) {
        Path path = resolve(key);
        return Files.isRegularFile(path) ? Optional.of(new FileSystemResource(path)) : Optional.empty();
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException e) {
            throw new StorageException("파일을 지우지 못했습니다: " + key, e);
        }
    }

    @Override
    public List<StoredFile> list(String prefix) {
        Path dir = resolve(prefix);
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> paths = Files.walk(dir)) {
            return paths.filter(Files::isRegularFile)
                    .map(path -> new StoredFile(root.relativize(path).toString().replace('\\', '/'), lastModified(path)))
                    .toList();
        } catch (IOException e) {
            throw new StorageException("파일 목록을 읽지 못했습니다: " + prefix, e);
        }
    }

    private static Instant lastModified(Path path) {
        try {
            return Files.getLastModifiedTime(path).toInstant();
        } catch (IOException e) {
            throw new StorageException("파일 시각을 읽지 못했습니다: " + path, e);
        }
    }

    /** 키 → 루트 아래 실제 경로. 비었거나 절대 경로이거나 루트 밖을 가리키면 IllegalArgumentException */
    Path resolve(String key) {
        if (!StringUtils.hasText(key) || key.startsWith("/") || key.startsWith("\\") || key.contains("\0")) {
            throw new IllegalArgumentException("잘못된 저장소 키입니다.");
        }
        Path path = root.resolve(key).normalize();
        if (!path.startsWith(root) || path.equals(root)) {
            throw new IllegalArgumentException("잘못된 저장소 키입니다.");
        }
        return path;
    }

    Path root() {
        return root;
    }

    private static void deleteQuietly(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // 임시 파일 정리 실패는 저장 실패 원인보다 덜 중요하다.
        }
    }
}
