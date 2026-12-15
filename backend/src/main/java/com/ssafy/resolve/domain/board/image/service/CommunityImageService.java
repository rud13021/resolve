package com.ssafy.resolve.domain.board.image.service;

import com.ssafy.resolve.domain.board.image.dto.CommunityImage;
import com.ssafy.resolve.domain.board.image.dto.CommunityImageResponse;
import com.ssafy.resolve.domain.board.image.dto.ImageFile;
import com.ssafy.resolve.domain.board.image.dto.ImageTarget;
import com.ssafy.resolve.domain.board.image.dto.ProcessedImage;
import com.ssafy.resolve.domain.board.image.mapper.CommunityImageMapper;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import com.ssafy.resolve.global.storage.StorageService;
import com.ssafy.resolve.global.storage.UploadProperties;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * 커뮤니티 글 · 댓글 이미지 (docs/design/community_image.md)
 * 업로드한 이미지는 TEMP 로 기록되고, 글 · 댓글을 저장할 때 본문에 쓰인 것만 ATTACHED 로 바뀐다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CommunityImageService {

    /** 보기 URL 앞부분. 본문 표기 · 응답 url 이 이 경로를 쓴다. */
    public static final String URL_PREFIX = "/api/community/images/";
    /** 보기 URL 의 파일 이름 (32자리 소문자 hex + jpg | png) */
    public static final Pattern FILE_NAME = Pattern.compile("[0-9a-f]{32}\\.(?:jpg|png)");
    /**
     * 본문 이미지 표기. 화면(MathContent)과 같은 규칙이다. 설명 100자 이내(줄바꿈 · ] 불가), 주소는 우리 서버 이미지 경로만.
     * 맞지 않는 표기(외부 URL 등)는 검사하지 않고 글자 그대로 남는다.
     */
    public static final Pattern IMAGE_MARKUP = Pattern.compile(
            "!\\[[^\\]\\n]{0,100}]\\(/api/community/images/([0-9a-f]{32}\\.(?:jpg|png))\\)");
    private static final long MAX_UPLOAD_BYTES = 10L * 1024 * 1024;
    private static final int DAILY_WINDOW_HOURS = 24;

    private final CommunityImageMapper communityImageMapper;
    private final ImageProcessor imageProcessor;
    private final StorageService storageService;
    private final UploadProperties uploadProperties;
    private final MemberService memberService;
    private final Clock clock;

    /** 이미지 업로드 → TEMP 로 기록하고 본문에 넣을 url 을 돌려준다. */
    public CommunityImageResponse upload(Long memberId, MultipartFile file) {
        memberService.getActiveMember(memberId);
        if (communityImageMapper.countRecentUploads(memberId, DAILY_WINDOW_HOURS) >= uploadProperties.dailyLimit()
                || communityImageMapper.countTemp(memberId) >= uploadProperties.tempLimit()) {
            throw new BusinessException(ErrorCode.IMAGE_UPLOAD_LIMIT_EXCEEDED);
        }
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_IMAGE_FILE);
        }
        if (file.getSize() > MAX_UPLOAD_BYTES) {
            throw new BusinessException(ErrorCode.PAYLOAD_TOO_LARGE);
        }
        byte[] original;
        try {
            original = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.INVALID_IMAGE_FILE);
        }

        ProcessedImage processed = imageProcessor.process(original, uploadProperties.maxLongEdge());
        String fileName = UUID.randomUUID().toString().replace("-", "") + "." + processed.extension();
        LocalDate today = LocalDate.now(clock);
        String storageKey = String.format("community/%d/%02d/%s", today.getYear(), today.getMonthValue(), fileName);

        storageService.save(storageKey, processed.bytes());
        CommunityImage image = CommunityImage.builder()
                .memberId(memberId)
                .fileName(fileName)
                .storageKey(storageKey)
                .contentType(processed.contentType())
                .byteSize(processed.bytes().length)
                .width(processed.width())
                .height(processed.height())
                .originalType(processed.originalFormat().name())
                .originalSize((int) file.getSize())
                .build();
        try {
            communityImageMapper.insert(image);
        } catch (RuntimeException e) {
            // 기록을 남기지 못했으면 방금 저장한 파일도 지운다. (기록 없는 파일이 남지 않게)
            try {
                storageService.delete(storageKey);
            } catch (RuntimeException deleteError) {
                log.warn("업로드 기록 실패 후 파일을 지우지 못했습니다: {}", storageKey, deleteError);
            }
            throw e;
        }
        return new CommunityImageResponse(image.getImageId(), URL_PREFIX + fileName,
                processed.width(), processed.height());
    }

    /** 보기 API. 이름 형식이 틀렸거나, 기록 · 파일이 없거나, 숨김 · 지워진 글의 이미지면 404 */
    public ImageFile load(String fileName) {
        if (fileName == null || !FILE_NAME.matcher(fileName).matches()) {
            throw new BusinessException(ErrorCode.IMAGE_NOT_FOUND);
        }
        CommunityImage image = communityImageMapper.findViewableByFileName(fileName);
        if (image == null) {
            throw new BusinessException(ErrorCode.IMAGE_NOT_FOUND);
        }
        return storageService.load(image.getStorageKey())
                .map(resource -> new ImageFile(resource, image.getContentType()))
                .orElseThrow(() -> new BusinessException(ErrorCode.IMAGE_NOT_FOUND));
    }

    /**
     * 게시글 · 댓글 저장(작성 · 수정) 직후 같은 트랜잭션에서 부른다. 본문에 쓰인 이미지만 이 대상에 붙이고, 빠진 이미지는 떼어 낸다.
     * - 개수 초과 → 400 TOO_MANY_IMAGES (같은 이미지를 두 번 써도 1장)
     * - 없는 이미지 · 남이 올린 이미지 · 다른 글/댓글에 붙은 이미지 · 지워진 글의 이미지 → 400 INVALID_IMAGE_REFERENCE
     * 예외가 나면 글 · 댓글 저장도 함께 롤백된다.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void syncImages(Long memberId, ImageTarget target, String content) {
        Set<String> fileNames = extractFileNames(content);
        int limit = target.isBoard() ? uploadProperties.maxBoardImages() : uploadProperties.maxCommentImages();
        if (fileNames.size() > limit) {
            throw new BusinessException(ErrorCode.TOO_MANY_IMAGES,
                    String.format("이미지는 %s에 %d장까지 넣을 수 있어요.", target.label(), limit), "content");
        }

        List<CommunityImage> used = fileNames.isEmpty() ? List.of()
                : communityImageMapper.findByFileNamesForUpdate(fileNames);
        Map<String, CommunityImage> byName = used.stream()
                .collect(Collectors.toMap(CommunityImage::getFileName, Function.identity()));
        List<Long> toAttach = new ArrayList<>();
        for (String fileName : fileNames) {
            CommunityImage image = byName.get(fileName);
            if (image == null || !image.getMemberId().equals(memberId)) {
                throw new BusinessException(ErrorCode.INVALID_IMAGE_REFERENCE);
            }
            if (CommunityImage.STATUS_TEMP.equals(image.getStatus())) {
                toAttach.add(image.getImageId());
            } else if (!target.owns(image)) {
                // 다른 글 · 댓글에 붙어 있거나, 붙어 있던 글이 지워진(대상 NULL) 이미지
                throw new BusinessException(ErrorCode.INVALID_IMAGE_REFERENCE);
            }
        }

        List<Long> toDetach = communityImageMapper.findAttachedForUpdate(target.boardId(), target.commentId()).stream()
                .filter(image -> !fileNames.contains(image.getFileName()))
                .map(CommunityImage::getImageId)
                .toList();
        if (!toDetach.isEmpty()) {
            communityImageMapper.detach(toDetach);
        }
        if (!toAttach.isEmpty()) {
            communityImageMapper.attach(toAttach, target.boardId(), target.commentId());
        }
    }

    /** 본문의 이미지 표기에서 파일 이름을 순서대로, 중복 없이 뽑는다. */
    public static Set<String> extractFileNames(String content) {
        Set<String> names = new LinkedHashSet<>();
        if (content == null) {
            return names;
        }
        Matcher matcher = IMAGE_MARKUP.matcher(content);
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        return names;
    }
}
