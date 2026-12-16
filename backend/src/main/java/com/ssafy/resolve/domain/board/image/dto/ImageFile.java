package com.ssafy.resolve.domain.board.image.dto;

import org.springframework.core.io.Resource;

/** 보기 API 가 내려 줄 파일과 형식 */
public record ImageFile(Resource resource, String contentType) {
}
