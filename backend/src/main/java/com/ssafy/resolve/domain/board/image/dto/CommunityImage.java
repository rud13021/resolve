package com.ssafy.resolve.domain.board.image.dto;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** community_image 테이블 1행. boardId · commentId 는 둘 중 최대 하나만 채운다. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CommunityImage {

    public static final String STATUS_TEMP = "TEMP";
    public static final String STATUS_ATTACHED = "ATTACHED";

    private Long imageId;
    private Long memberId;
    private String fileName;
    private String storageKey;
    private String contentType;
    private int byteSize;
    private int width;
    private int height;
    private String originalType;
    private int originalSize;
    private Long boardId;
    private Long commentId;
    private String status;
    private LocalDateTime statusAt;
    private LocalDateTime createdAt;
}
