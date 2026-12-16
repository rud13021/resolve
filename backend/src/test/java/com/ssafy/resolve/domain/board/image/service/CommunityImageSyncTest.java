package com.ssafy.resolve.domain.board.image.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.board.image.dto.CommunityImage;
import com.ssafy.resolve.domain.board.image.dto.ImageTarget;
import com.ssafy.resolve.domain.board.image.mapper.CommunityImageMapper;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import com.ssafy.resolve.global.storage.StorageService;
import com.ssafy.resolve.global.storage.UploadProperties;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 게시글 · 댓글 저장 시 본문 이미지 연결 규칙 (docs/design/community_image.md 5단계) */
class CommunityImageSyncTest {

    private static final Long ME = 1L;
    private static final Long OTHER = 2L;
    private static final Long BOARD_ID = 100L;
    private static final ImageTarget BOARD = ImageTarget.board(BOARD_ID);

    private CommunityImageMapper mapper;
    private CommunityImageService service;

    @BeforeEach
    void setUp() {
        mapper = mock(CommunityImageMapper.class);
        service = new CommunityImageService(mapper, mock(ImageProcessor.class), mock(StorageService.class),
                new UploadProperties("./uploads", 10, 2, 50, 30, 2048, 24, "-", false), mock(MemberService.class),
                Clock.systemDefaultZone());
    }

    private static String name(int n) {
        return String.format("%032x.jpg", n);
    }

    private static String markup(int n) {
        return "![사진](/api/community/images/" + name(n) + ")";
    }

    private static CommunityImage image(int n, Long owner, String status, Long boardId, Long commentId) {
        return CommunityImage.builder().imageId((long) n).fileName(name(n)).memberId(owner).status(status)
                .boardId(boardId).commentId(commentId).build();
    }

    private static CommunityImage temp(int n) {
        return image(n, ME, CommunityImage.STATUS_TEMP, null, null);
    }

    private static void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(expected);
    }

    @Test
    void 본문에_쓴_내_임시_이미지를_글에_붙인다() {
        when(mapper.findByFileNamesForUpdate(anyCollection())).thenReturn(List.of(temp(1), temp(2)));

        service.syncImages(ME, BOARD, "풀이\n" + markup(1) + "\n설명\n" + markup(2));

        verify(mapper).attach(List.of(1L, 2L), BOARD_ID, null);
        verify(mapper, never()).detach(anyCollection());
    }

    @Test
    void 댓글에는_comment_id_로_붙인다() {
        when(mapper.findByFileNamesForUpdate(anyCollection())).thenReturn(List.of(temp(1)));

        service.syncImages(ME, ImageTarget.comment(7L), markup(1));

        verify(mapper).attach(List.of(1L), null, 7L);
    }

    @Test
    void 남이_올린_이미지나_없는_이미지는_거부한다() {
        when(mapper.findByFileNamesForUpdate(anyCollection()))
                .thenReturn(List.of(image(1, OTHER, CommunityImage.STATUS_TEMP, null, null)));
        assertError(() -> service.syncImages(ME, BOARD, markup(1)), ErrorCode.INVALID_IMAGE_REFERENCE);

        when(mapper.findByFileNamesForUpdate(anyCollection())).thenReturn(List.of());
        assertError(() -> service.syncImages(ME, BOARD, markup(1)), ErrorCode.INVALID_IMAGE_REFERENCE);
        verify(mapper, never()).attach(anyCollection(), any(), any());
    }

    @Test
    void 다른_글에_붙은_이미지나_지워진_글의_이미지는_거부한다() {
        when(mapper.findByFileNamesForUpdate(anyCollection()))
                .thenReturn(List.of(image(1, ME, CommunityImage.STATUS_ATTACHED, 999L, null)));
        assertError(() -> service.syncImages(ME, BOARD, markup(1)), ErrorCode.INVALID_IMAGE_REFERENCE);

        when(mapper.findByFileNamesForUpdate(anyCollection()))
                .thenReturn(List.of(image(1, ME, CommunityImage.STATUS_ATTACHED, null, null)));
        assertError(() -> service.syncImages(ME, BOARD, markup(1)), ErrorCode.INVALID_IMAGE_REFERENCE);

        // 댓글에 붙은 이미지를 글에 쓰는 것도 거부
        when(mapper.findByFileNamesForUpdate(anyCollection()))
                .thenReturn(List.of(image(1, ME, CommunityImage.STATUS_ATTACHED, null, 5L)));
        assertError(() -> service.syncImages(ME, BOARD, markup(1)), ErrorCode.INVALID_IMAGE_REFERENCE);
    }

    @Test
    void 이미_이_글에_붙은_이미지는_그대로_두고_수정으로_빠진_이미지는_뗀다() {
        CommunityImage kept = image(1, ME, CommunityImage.STATUS_ATTACHED, BOARD_ID, null);
        CommunityImage removed = image(2, ME, CommunityImage.STATUS_ATTACHED, BOARD_ID, null);
        when(mapper.findByFileNamesForUpdate(anyCollection())).thenReturn(List.of(kept, temp(3)));
        when(mapper.findAttachedForUpdate(BOARD_ID, null)).thenReturn(List.of(kept, removed));

        service.syncImages(ME, BOARD, markup(1) + markup(3));

        verify(mapper).detach(List.of(2L));
        verify(mapper).attach(List.of(3L), BOARD_ID, null);
    }

    @Test
    void 이미지를_모두_지우면_DB_조회_없이_전부_뗀다() {
        when(mapper.findAttachedForUpdate(BOARD_ID, null))
                .thenReturn(List.of(image(1, ME, CommunityImage.STATUS_ATTACHED, BOARD_ID, null)));

        service.syncImages(ME, BOARD, "이미지 없는 본문");

        verify(mapper, never()).findByFileNamesForUpdate(anyCollection());
        verify(mapper).detach(List.of(1L));
    }

    @Test
    void 개수를_넘으면_거부하고_같은_이미지_두_번은_1장으로_센다() {
        StringBuilder eleven = new StringBuilder();
        IntStream.rangeClosed(1, 11).forEach(n -> eleven.append(markup(n)).append('\n'));
        assertThatThrownBy(() -> service.syncImages(ME, BOARD, eleven.toString()))
                .isInstanceOf(BusinessException.class)
                .hasMessage("이미지는 게시글에 10장까지 넣을 수 있어요.")
                .extracting("errorCode").isEqualTo(ErrorCode.TOO_MANY_IMAGES);

        assertThatThrownBy(() -> service.syncImages(ME, ImageTarget.comment(7L), markup(1) + markup(2) + markup(3)))
                .hasMessage("이미지는 댓글에 2장까지 넣을 수 있어요.");

        List<CommunityImage> ten = new ArrayList<>();
        IntStream.rangeClosed(1, 10).forEach(n -> ten.add(temp(n)));
        when(mapper.findByFileNamesForUpdate(anyCollection())).thenReturn(ten);
        service.syncImages(ME, BOARD, eleven.toString().replace(markup(11), markup(1)));
        verify(mapper).attach(LongRange.of(1, 10), BOARD_ID, null);
    }

    @Test
    void 외부_주소나_형식이_틀린_표기는_무시한다() {
        String content = "![x](https://example.com/a.png) ![x](javascript:alert(1)) "
                + "![x](/api/community/images/" + name(1).toUpperCase() + ") "
                + "![줄\n바꿈](/api/community/images/" + name(2) + ") "
                + "![a]b](/api/community/images/" + name(3) + ") "
                + "[링크](/api/community/images/" + name(4) + ")";

        assertThat(CommunityImageService.extractFileNames(content)).isEmpty();
        service.syncImages(ME, BOARD, content);
        verify(mapper, never()).findByFileNamesForUpdate(anyCollection());
        verify(mapper, never()).attach(anyCollection(), any(), any());
    }

    @Test
    void 표기에서_파일_이름을_순서대로_중복_없이_뽑는다() {
        String png = name(3).replace("jpg", "png");
        String content = markup(2) + "글" + markup(1) + markup(2) + "![](/api/community/images/" + png + ")";

        assertThat(CommunityImageService.extractFileNames(content)).containsExactly(name(2), name(1), png);
    }

    /** 1L ~ n L 목록 */
    private static final class LongRange {
        static List<Long> of(int from, int to) {
            return IntStream.rangeClosed(from, to).mapToObj(i -> (long) i).toList();
        }
    }
}
