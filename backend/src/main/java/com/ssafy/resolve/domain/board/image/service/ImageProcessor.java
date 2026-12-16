package com.ssafy.resolve.domain.board.image.service;

import com.ssafy.resolve.domain.board.image.dto.ImageFormat;
import com.ssafy.resolve.domain.board.image.dto.ProcessedImage;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import org.springframework.stereotype.Component;

/**
 * 업로드 이미지 검증 · 정리 (docs/design/community_image.md 4단계)
 * 1. 시그니처로 형식 판별 (JPEG · PNG · WEBP) → 2. 디코딩 전에 가로세로 확인 (압축 폭탄 방지) → 3. 실제 디코딩
 * → 4. 긴 변 축소 → 5. JPEG EXIF 방향 보정 → 6. 재인코딩 (투명도 있으면 PNG, 없으면 JPEG 0.85)
 * 픽셀만 다시 저장하므로 EXIF(GPS · 기기 정보) · XMP 같은 메타데이터는 남지 않는다.
 * WEBP 읽기는 TwelveMonkeys imageio-webp 플러그인이 ImageIO 에 붙여 준다.
 */
@Component
public class ImageProcessor {

    static final int MAX_EDGE = 12_000;
    static final long MAX_PIXELS = 40_000_000L;
    private static final float JPEG_QUALITY = 0.85f;

    static {
        // 디코딩용 임시 파일을 만들지 않는다.
        ImageIO.setUseCache(false);
    }

    public ProcessedImage process(byte[] bytes, int maxLongEdge) {
        ImageFormat format = ImageFormat.detect(bytes)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_IMAGE_FILE));

        BufferedImage image = decode(bytes);
        image = resize(image, maxLongEdge);
        if (format == ImageFormat.JPEG) {
            image = orient(image, ExifOrientation.read(bytes));
        }

        boolean alpha = image.getColorModel().hasAlpha();
        byte[] encoded = alpha ? encodePng(image) : encodeJpeg(image);
        return new ProcessedImage(encoded, alpha ? "png" : "jpg", alpha ? "image/png" : "image/jpeg",
                image.getWidth(), image.getHeight(), format);
    }

    private BufferedImage decode(byte[] bytes) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = in == null ? null : ImageIO.getImageReaders(in);
            if (readers == null || !readers.hasNext()) {
                throw new BusinessException(ErrorCode.INVALID_IMAGE_FILE);
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || width > MAX_EDGE || height > MAX_EDGE
                        || (long) width * height > MAX_PIXELS) {
                    throw new BusinessException(ErrorCode.INVALID_IMAGE_FILE);
                }
                BufferedImage image = reader.read(0);
                if (image == null) {
                    throw new BusinessException(ErrorCode.INVALID_IMAGE_FILE);
                }
                return image;
            } finally {
                reader.dispose();
            }
        } catch (BusinessException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            // 깨진 파일 · 시그니처만 흉내 낸 파일 · 지원하지 않는 세부 형식(CMYK JPEG 등)
            throw new BusinessException(ErrorCode.INVALID_IMAGE_FILE);
        }
    }

    /** 긴 변이 maxLongEdge 보다 크면 비율을 지켜 줄인다. 크게 줄일 때는 절반씩 여러 번 줄여 계단 현상을 줄인다. */
    static BufferedImage resize(BufferedImage source, int maxLongEdge) {
        int width = source.getWidth();
        int height = source.getHeight();
        int longEdge = Math.max(width, height);
        if (longEdge <= maxLongEdge) {
            return source;
        }
        double scale = (double) maxLongEdge / longEdge;
        int targetWidth = Math.max(1, (int) Math.round(width * scale));
        int targetHeight = Math.max(1, (int) Math.round(height * scale));
        int type = source.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;

        BufferedImage current = source;
        int w = width;
        int h = height;
        do {
            w = Math.max(targetWidth, w / 2);
            h = Math.max(targetHeight, h / 2);
            BufferedImage next = new BufferedImage(w, h, type);
            Graphics2D g = next.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(current, 0, 0, w, h, null);
            g.dispose();
            current = next;
        } while (w != targetWidth || h != targetHeight);
        return current;
    }

    /** EXIF Orientation(1 ~ 8)에 맞게 픽셀을 돌리거나 뒤집는다. 5 ~ 8 은 가로세로가 바뀐다. */
    static BufferedImage orient(BufferedImage source, int orientation) {
        if (orientation <= 1 || orientation > 8) {
            return source;
        }
        int w = source.getWidth();
        int h = source.getHeight();
        boolean swap = orientation >= 5;
        int dw = swap ? h : w;
        int dh = swap ? w : h;
        int type = source.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        int[] src = source.getRGB(0, 0, w, h, null, 0, w);
        int[] dst = new int[dw * dh];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int dx;
                int dy;
                switch (orientation) {
                    case 2 -> { dx = w - 1 - x; dy = y; }
                    case 3 -> { dx = w - 1 - x; dy = h - 1 - y; }
                    case 4 -> { dx = x; dy = h - 1 - y; }
                    case 5 -> { dx = y; dy = x; }
                    case 6 -> { dx = h - 1 - y; dy = x; }
                    case 7 -> { dx = h - 1 - y; dy = w - 1 - x; }
                    default -> { dx = y; dy = w - 1 - x; } // 8
                }
                dst[dy * dw + dx] = src[y * w + x];
            }
        }
        BufferedImage result = new BufferedImage(dw, dh, type);
        result.setRGB(0, 0, dw, dh, dst, 0, dw);
        return result;
    }

    private static byte[] encodePng(BufferedImage image) {
        BufferedImage argb = convert(image, BufferedImage.TYPE_INT_ARGB);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            if (!ImageIO.write(argb, "png", out)) {
                throw new IllegalStateException("PNG writer 가 없습니다.");
            }
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("PNG 로 저장하지 못했습니다.", e);
        }
    }

    private static byte[] encodeJpeg(BufferedImage image) {
        BufferedImage rgb = convert(image, BufferedImage.TYPE_INT_RGB);
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(JPEG_QUALITY);
            writer.setOutput(ios);
            writer.write(null, new IIOImage(rgb, null, null), param);
            ios.flush();
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("JPEG 로 저장하지 못했습니다.", e);
        } finally {
            writer.dispose();
        }
    }

    private static BufferedImage convert(BufferedImage image, int type) {
        if (image.getType() == type) {
            return image;
        }
        BufferedImage converted = new BufferedImage(image.getWidth(), image.getHeight(), type);
        Graphics2D g = converted.createGraphics();
        g.drawImage(image, 0, 0, null);
        g.dispose();
        return converted;
    }
}
