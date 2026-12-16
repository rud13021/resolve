package com.ssafy.resolve.domain.board.image.dto;

/**
 * 업로드 결과. url 은 본문에 그대로 넣을 상대 경로다. 예) ![사진](/api/community/images/3f2a….jpg)
 */
public record CommunityImageResponse(Long imageId, String url, int width, int height) {
}
