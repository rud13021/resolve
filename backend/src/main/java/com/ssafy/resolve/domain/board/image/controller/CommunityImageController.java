package com.ssafy.resolve.domain.board.image.controller;

import com.ssafy.resolve.domain.board.image.dto.CommunityImageResponse;
import com.ssafy.resolve.domain.board.image.dto.ImageFile;
import com.ssafy.resolve.domain.board.image.service.CommunityImageService;
import com.ssafy.resolve.global.auth.LoginMember;
import com.ssafy.resolve.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "커뮤니티 - 이미지", description = "게시글 · 댓글 본문 이미지 업로드 · 보기 (F1314 ~ F1315)")
@RestController
@RequestMapping("/api/community/images")
@RequiredArgsConstructor
public class CommunityImageController {

    /** 같은 URL 의 내용은 바뀌지 않지만, 관리자 숨김이 1시간 안에 반영되도록 짧게 둔다. */
    private static final CacheControl CACHE = CacheControl.maxAge(Duration.ofHours(1)).cachePublic();

    private final CommunityImageService communityImageService;

    @Operation(summary = "이미지 업로드",
            description = "JPG · PNG · WEBP (최대 10MB). 서버가 위치 정보 등 메타데이터를 지우고 긴 변 2048px 이하로 줄여 저장합니다. "
                    + "응답의 url 을 본문에 ![설명](url) 로 넣으면 글 · 댓글을 저장할 때 연결됩니다. "
                    + "24시간 안에 글에 붙이지 않으면 지워집니다.")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CommunityImageResponse> upload(@LoginMember Long memberId,
                                                      @RequestPart(value = "image", required = false) MultipartFile image) {
        return ApiResponse.ok(communityImageService.upload(memberId, image), "이미지를 올렸어요.");
    }

    @Operation(summary = "이미지 보기",
            description = "비로그인도 볼 수 있습니다. 숨긴 글 · 댓글, 지워진 글의 이미지는 404 입니다.")
    @GetMapping("/{fileName}")
    public ResponseEntity<Resource> view(@PathVariable String fileName) {
        ImageFile file = communityImageService.load(fileName);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .cacheControl(CACHE)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'")
                .body(file.resource());
    }
}
