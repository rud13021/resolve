package com.ssafy.resolve.domain.board.image.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.resolve.domain.board.image.dto.ImageFormat;
import com.ssafy.resolve.domain.board.image.dto.ProcessedImage;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.zip.CRC32;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** 이미지 검증 · 방향 보정 · 축소 · 재인코딩 (docs/design/community_image.md 4단계) */
class ImageProcessorTest {

    private static final int MAX_EDGE = 2048;
    /** 1x1 무손실 WEBP (알파 포함) */
    private static final String WEBP_1X1 = "UklGRhoAAABXRUJQVlA4TA0AAAAvAAAAEAcQERGIiP4HAA==";

    private final ImageProcessor processor = new ImageProcessor();

    // ── 형식 판별 ──

    @Test
    void 시그니처로_JPEG_PNG_WEBP_를_판별한다() throws IOException {
        assertThat(ImageFormat.detect(jpeg(10, 10))).contains(ImageFormat.JPEG);
        assertThat(ImageFormat.detect(png(10, 10, false))).contains(ImageFormat.PNG);
        assertThat(ImageFormat.detect(Base64.getDecoder().decode(WEBP_1X1))).contains(ImageFormat.WEBP);
        assertThat(ImageFormat.detect("GIF89a....".getBytes(StandardCharsets.US_ASCII))).isEmpty();
        assertThat(ImageFormat.detect(new byte[0])).isEmpty();
    }

    @Test
    void 이미지가_아닌_파일은_Content_Type_과_상관없이_거절한다() {
        assertInvalid("<svg onload=alert(1)>".getBytes(StandardCharsets.UTF_8));
        assertInvalid("hello, 이건 텍스트 파일".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void 시그니처만_맞고_깨진_파일은_거절한다() {
        byte[] broken = new byte[64];
        System.arraycopy(new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A}, 0, broken, 0, 8);
        assertInvalid(broken);
        assertInvalid(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00, 0x01});
    }

    @Test
    void 가로세로가_너무_크면_디코딩하기_전에_거절한다() {
        assertInvalid(pngHeaderOnly(20_000, 20_000));
        assertInvalid(pngHeaderOnly(10_000, 5_000)); // 5,000만 화소
    }

    // ── 저장 형식 ──

    @Test
    void WEBP_를_읽어서_다시_저장한다() {
        ProcessedImage result = processor.process(Base64.getDecoder().decode(WEBP_1X1), MAX_EDGE);

        assertThat(result.originalFormat()).isEqualTo(ImageFormat.WEBP);
        assertThat(result.width()).isEqualTo(1);
        assertThat(result.height()).isEqualTo(1);
        assertThat(ImageFormat.detect(result.bytes())).isPresent().get().isNotEqualTo(ImageFormat.WEBP);
    }

    @Test
    void 투명도가_있으면_PNG_없으면_JPEG_로_저장한다() throws IOException {
        ProcessedImage alpha = processor.process(png(30, 20, true), MAX_EDGE);
        assertThat(alpha.extension()).isEqualTo("png");
        assertThat(alpha.contentType()).isEqualTo("image/png");
        assertThat(ImageFormat.detect(alpha.bytes())).contains(ImageFormat.PNG);

        ProcessedImage opaque = processor.process(png(30, 20, false), MAX_EDGE);
        assertThat(opaque.extension()).isEqualTo("jpg");
        assertThat(opaque.contentType()).isEqualTo("image/jpeg");
        assertThat(ImageFormat.detect(opaque.bytes())).contains(ImageFormat.JPEG);
    }

    @Test
    void 긴_변이_기준보다_크면_비율을_지켜_줄인다() throws IOException {
        ProcessedImage result = processor.process(jpeg(3000, 1500), MAX_EDGE);
        assertThat(result.width()).isEqualTo(2048);
        assertThat(result.height()).isEqualTo(1024);

        BufferedImage saved = ImageIO.read(new ByteArrayInputStream(result.bytes()));
        assertThat(saved.getWidth()).isEqualTo(2048);
        assertThat(saved.getHeight()).isEqualTo(1024);

        ProcessedImage small = processor.process(jpeg(800, 600), MAX_EDGE);
        assertThat(small.width()).isEqualTo(800);
        assertThat(small.height()).isEqualTo(600);
    }

    // ── 개인정보(EXIF) · 방향 ──

    @Test
    void EXIF_위치_정보가_든_사진도_저장_결과에는_EXIF_가_남지_않는다() throws IOException {
        byte[] withExif = withExif(jpeg(40, 20), 1, "GPS-SECRET-37.5665N-126.9780E");
        assertThat(contains(withExif, "Exif")).isTrue();
        assertThat(contains(withExif, "GPS-SECRET")).isTrue();

        ProcessedImage result = processor.process(withExif, MAX_EDGE);

        assertThat(contains(result.bytes(), "Exif")).isFalse();
        assertThat(contains(result.bytes(), "GPS-SECRET")).isFalse();
        assertThat(hasApp1Segment(result.bytes())).isFalse();
    }

    @Test
    void EXIF_방향_6_사진은_시계방향으로_돌려서_저장한다() throws IOException {
        // 왼쪽 절반 빨강 · 오른쪽 절반 파랑인 40x20 → 90도 돌리면 20x40, 위가 빨강 · 아래가 파랑
        ProcessedImage result = processor.process(withExif(jpeg(40, 20), 6, "x"), MAX_EDGE);

        assertThat(result.width()).isEqualTo(20);
        assertThat(result.height()).isEqualTo(40);
        BufferedImage saved = ImageIO.read(new ByteArrayInputStream(result.bytes()));
        assertThat(new Color(saved.getRGB(10, 5)).getRed()).isGreaterThan(200);
        assertThat(new Color(saved.getRGB(10, 35)).getBlue()).isGreaterThan(200);
    }

    @Test
    void 방향_보정은_8가지_모두_가로세로를_맞게_바꾼다() {
        BufferedImage source = new BufferedImage(4, 2, BufferedImage.TYPE_INT_RGB);
        for (int o = 1; o <= 8; o++) {
            BufferedImage oriented = ImageProcessor.orient(source, o);
            boolean swapped = o >= 5;
            assertThat(oriented.getWidth()).as("orientation %d", o).isEqualTo(swapped ? 2 : 4);
            assertThat(oriented.getHeight()).as("orientation %d", o).isEqualTo(swapped ? 4 : 2);
        }
    }

    // ── 도우미 ──

    private void assertInvalid(byte[] bytes) {
        assertThatThrownBy(() -> processor.process(bytes, MAX_EDGE))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_IMAGE_FILE);
    }

    /** 왼쪽 절반 빨강 · 오른쪽 절반 파랑 */
    private static byte[] jpeg(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, width / 2, height);
        g.setColor(Color.BLUE);
        g.fillRect(width / 2, 0, width - width / 2, height);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "jpeg", out);
        return out.toByteArray();
    }

    private static byte[] png(int width, int height, boolean alpha) throws IOException {
        BufferedImage image = new BufferedImage(width, height,
                alpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(alpha ? new Color(0, 128, 0, 100) : Color.GREEN);
        g.fillRect(0, 0, width, height);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    /** IHDR 만 있는 PNG (실제 픽셀 데이터 없음) — 헤더의 가로세로만으로 거절되는지 본다. */
    private static byte[] pngHeaderOnly(int width, int height) {
        ByteBuffer ihdr = ByteBuffer.allocate(13).putInt(width).putInt(height)
                .put((byte) 8).put((byte) 2).put((byte) 0).put((byte) 0).put((byte) 0);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A});
        out.writeBytes(chunk("IHDR", ihdr.array()));
        out.writeBytes(chunk("IEND", new byte[0]));
        return out.toByteArray();
    }

    private static byte[] chunk(String type, byte[] data) {
        byte[] typeBytes = type.getBytes(StandardCharsets.US_ASCII);
        CRC32 crc = new CRC32();
        crc.update(typeBytes);
        crc.update(data);
        return ByteBuffer.allocate(12 + data.length).putInt(data.length).put(typeBytes).put(data)
                .putInt((int) crc.getValue()).array();
    }

    /** SOI 바로 뒤에 Orientation 태그와 표시용 문자열(GPS 대신)을 담은 APP1 Exif 를 끼워 넣는다. (빅엔디언 TIFF) */
    private static byte[] withExif(byte[] jpeg, int orientation, String marker) {
        byte[] text = marker.getBytes(StandardCharsets.US_ASCII);
        ByteBuffer tiff = ByteBuffer.allocate(8 + 2 + 12 + 4 + text.length);
        tiff.put((byte) 'M').put((byte) 'M').putShort((short) 42).putInt(8); // 헤더 · IFD0 위치
        tiff.putShort((short) 1); // 항목 1개
        tiff.putShort((short) 0x0112).putShort((short) 3).putInt(1).putShort((short) orientation).putShort((short) 0);
        tiff.putInt(0); // 다음 IFD 없음
        tiff.put(text);
        byte[] exif = ByteBuffer.allocate(6 + tiff.capacity()).put("Exif".getBytes(StandardCharsets.US_ASCII))
                .put((byte) 0).put((byte) 0).put(tiff.array()).array();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(0xFF);
        out.write(0xD8);
        out.write(0xFF);
        out.write(0xE1);
        int length = exif.length + 2;
        out.write(length >> 8);
        out.write(length & 0xFF);
        out.writeBytes(exif);
        out.write(jpeg, 2, jpeg.length - 2);
        return out.toByteArray();
    }

    private static boolean contains(byte[] bytes, String text) {
        return new String(bytes, StandardCharsets.ISO_8859_1).contains(text);
    }

    private static boolean hasApp1Segment(byte[] jpeg) {
        int pos = 2;
        while (pos + 4 <= jpeg.length && (jpeg[pos] & 0xFF) == 0xFF) {
            int marker = jpeg[pos + 1] & 0xFF;
            if (marker == 0xE1) {
                return true;
            }
            if (marker == 0xDA) {
                return false;
            }
            pos += 2 + (((jpeg[pos + 2] & 0xFF) << 8) | (jpeg[pos + 3] & 0xFF));
        }
        return false;
    }
}
