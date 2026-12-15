package com.ssafy.resolve.global.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalStorageServiceTest {

    @TempDir
    Path dir;

    LocalStorageService storage;

    @BeforeEach
    void setUp() {
        storage = new LocalStorageService(new UploadProperties(dir.toString(), 10, 2, 50, 30, 2048, 24, "-", false));
    }

    @Test
    void 저장하면_날짜_폴더가_만들어지고_임시_파일은_남지_않는다() throws IOException {
        storage.save("community/2026/12/abc.jpg", new byte[] {1, 2, 3});

        Path saved = dir.resolve("community/2026/12/abc.jpg");
        assertThat(Files.readAllBytes(saved)).containsExactly(1, 2, 3);
        try (Stream<Path> files = Files.list(saved.getParent())) {
            assertThat(files).containsExactly(saved);
        }
        assertThat(storage.load("community/2026/12/abc.jpg")).isPresent();
    }

    @Test
    void 루트_밖을_가리키는_키는_거절한다() {
        for (String key : new String[] {"../evil.jpg", "community/../../evil.jpg", "/etc/passwd", "", " ", "a\0b"}) {
            assertThatThrownBy(() -> storage.save(key, new byte[] {1}))
                    .as(key).isInstanceOf(IllegalArgumentException.class);
        }
        assertThatThrownBy(() -> storage.load("../x")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 없는_파일은_load_가_비고_delete_는_성공한다() {
        assertThat(storage.load("community/none.jpg")).isEmpty();
        storage.delete("community/none.jpg");
    }

    @Test
    void 지우면_파일이_사라진다() {
        storage.save("community/a.png", new byte[] {9});
        storage.delete("community/a.png");
        assertThat(storage.load("community/a.png")).isEmpty();
    }

    @Test
    void 폴더_아래_파일_목록을_키로_돌려준다() {
        storage.save("community/2026/11/a.jpg", new byte[] {1});
        storage.save("community/2026/12/b.png", new byte[] {2});

        assertThat(storage.list("community")).extracting(StoredFile::key)
                .containsExactlyInAnyOrder("community/2026/11/a.jpg", "community/2026/12/b.png");
        assertThat(storage.list("none")).isEmpty();
    }
}
