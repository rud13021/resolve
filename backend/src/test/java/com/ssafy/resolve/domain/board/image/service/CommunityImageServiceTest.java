package com.ssafy.resolve.domain.board.image.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.board.image.dto.CommunityImage;
import com.ssafy.resolve.domain.board.image.dto.CommunityImageResponse;
import com.ssafy.resolve.domain.board.image.dto.ImageFormat;
import com.ssafy.resolve.domain.board.image.dto.ProcessedImage;
import com.ssafy.resolve.domain.board.image.mapper.CommunityImageMapper;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import com.ssafy.resolve.global.storage.StorageService;
import com.ssafy.resolve.global.storage.UploadProperties;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mock.web.MockMultipartFile;

/** 커뮤니티 이미지 업로드 · 보기 규칙. DB · 디스크 없이 모킹한다. */
class CommunityImageServiceTest {

    private static final Long ME = 1L;
    private static final UploadProperties PROPS = new UploadProperties("./uploads", 10, 2, 50, 30, 2048, 24, "-", false);

    private CommunityImageMapper mapper;
    private ImageProcessor processor;
    private StorageService storage;
    private MemberService memberService;
    private CommunityImageService service;

    @BeforeEach
    void setUp() {
        mapper = mock(CommunityImageMapper.class);
        processor = mock(ImageProcessor.class);
        storage = mock(StorageService.class);
        memberService = mock(MemberService.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-15T03:00:00Z"), ZoneId.of("Asia/Seoul"));
        service = new CommunityImageService(mapper, processor, storage, PROPS, memberService, clock);
        when(processor.process(any(), anyInt()))
                .thenReturn(new ProcessedImage(new byte[] {1, 2, 3}, "jpg", "image/jpeg", 1600, 1200, ImageFormat.WEBP));
        doAnswer(invocation -> {
            invocation.<CommunityImage>getArgument(0).setImageId(31L);
            return 1;
        }).when(mapper).insert(any());
    }

    private static MockMultipartFile file() {
        return new MockMultipartFile("image", "내 풀이.webp", "image/webp", new byte[] {9, 9, 9, 9});
    }

    private static void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(expected);
    }

    @Test
    void 올리면_날짜_폴더에_무작위_이름으로_저장하고_TEMP_로_기록한다() {
        CommunityImageResponse response = service.upload(ME, file());

        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(storage).save(key.capture(), eq(new byte[] {1, 2, 3}));
        assertThat(key.getValue()).matches("community/2026/12/[0-9a-f]{32}\\.jpg");
        assertThat(key.getValue()).doesNotContain("풀이");

        ArgumentCaptor<CommunityImage> row = ArgumentCaptor.forClass(CommunityImage.class);
        verify(mapper).insert(row.capture());
        assertThat(row.getValue().getMemberId()).isEqualTo(ME);
        assertThat(row.getValue().getStorageKey()).isEqualTo(key.getValue());
        assertThat(row.getValue().getOriginalType()).isEqualTo("WEBP");
        assertThat(row.getValue().getOriginalSize()).isEqualTo(4);
        assertThat(row.getValue().getByteSize()).isEqualTo(3);

        assertThat(response.imageId()).isEqualTo(31L);
        assertThat(response.url()).isEqualTo("/api/community/images/" + row.getValue().getFileName());
        assertThat(response.width()).isEqualTo(1600);
        assertThat(response.height()).isEqualTo(1200);
    }

    @Test
    void 탈퇴_회원은_올릴_수_없다() {
        doThrow(new BusinessException(ErrorCode.INACTIVE_MEMBER)).when(memberService).getActiveMember(ME);
        assertError(() -> service.upload(ME, file()), ErrorCode.INACTIVE_MEMBER);
        verify(storage, never()).save(anyString(), any());
    }

    @Test
    void 하루_업로드_수나_임시_이미지_수를_넘으면_429() {
        when(mapper.countRecentUploads(ME, 24)).thenReturn(50);
        assertError(() -> service.upload(ME, file()), ErrorCode.IMAGE_UPLOAD_LIMIT_EXCEEDED);

        when(mapper.countRecentUploads(ME, 24)).thenReturn(49);
        when(mapper.countTemp(ME)).thenReturn(30);
        assertError(() -> service.upload(ME, file()), ErrorCode.IMAGE_UPLOAD_LIMIT_EXCEEDED);
        verify(storage, never()).save(anyString(), any());
    }

    @Test
    void 빈_파일이나_없는_파일은_400_큰_파일은_413() {
        assertError(() -> service.upload(ME, null), ErrorCode.INVALID_IMAGE_FILE);
        assertError(() -> service.upload(ME, new MockMultipartFile("image", new byte[0])), ErrorCode.INVALID_IMAGE_FILE);
        assertError(() -> service.upload(ME, new MockMultipartFile("image", new byte[10 * 1024 * 1024 + 1])),
                ErrorCode.PAYLOAD_TOO_LARGE);
    }

    @Test
    void 기록을_남기지_못하면_저장한_파일을_지운다() {
        doThrow(new IllegalStateException("db down")).when(mapper).insert(any());

        assertThatThrownBy(() -> service.upload(ME, file())).isInstanceOf(IllegalStateException.class);

        ArgumentCaptor<String> saved = ArgumentCaptor.forClass(String.class);
        verify(storage).save(saved.capture(), any());
        verify(storage).delete(saved.getValue());
    }

    // ── 보기 ──

    @Test
    void 이름_형식이_틀리면_DB_를_보지_않고_404() {
        for (String name : new String[] {"../../etc/passwd", "abc.jpg", "3F2A9C0E5B7D41A8A2C4E6F8091B3D5C.jpg",
                "3f2a9c0e5b7d41a8a2c4e6f8091b3d5c.gif", "3f2a9c0e5b7d41a8a2c4e6f8091b3d5c.jpg.png"}) {
            assertError(() -> service.load(name), ErrorCode.IMAGE_NOT_FOUND);
        }
        verify(mapper, never()).findViewableByFileName(anyString());
    }

    @Test
    void 볼_수_없는_이미지나_파일이_없으면_404() {
        String name = "3f2a9c0e5b7d41a8a2c4e6f8091b3d5c.jpg";
        assertError(() -> service.load(name), ErrorCode.IMAGE_NOT_FOUND); // 숨김 · 지워짐 → 매퍼가 null

        when(mapper.findViewableByFileName(name)).thenReturn(
                CommunityImage.builder().storageKey("community/2026/12/" + name).contentType("image/jpeg").build());
        when(storage.load("community/2026/12/" + name)).thenReturn(Optional.empty());
        assertError(() -> service.load(name), ErrorCode.IMAGE_NOT_FOUND);

        when(storage.load("community/2026/12/" + name)).thenReturn(Optional.of(new ByteArrayResource(new byte[] {1})));
        assertThat(service.load(name).contentType()).isEqualTo("image/jpeg");
        verify(memberService, never()).getActiveMember(anyLong());
    }
}
