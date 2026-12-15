package com.ssafy.resolve.domain.board.image.dto;

/**
 * 검증 · 방향 보정 · 축소 · 재인코딩을 마친 저장용 이미지. 메타데이터(EXIF · XMP 등)는 남아 있지 않다.
 * @param extension   저장 확장자 (jpg | png)
 * @param contentType 저장 형식 (image/jpeg | image/png)
 */
public record ProcessedImage(
        byte[] bytes,
        String extension,
        String contentType,
        int width,
        int height,
        ImageFormat originalFormat
) {
}
