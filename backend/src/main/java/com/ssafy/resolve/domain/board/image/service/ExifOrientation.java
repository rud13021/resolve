package com.ssafy.resolve.domain.board.image.service;

/**
 * JPEG 의 EXIF Orientation(태그 0x0112) 만 읽는다. 재인코딩하면 EXIF 가 사라지므로 그 전에 픽셀을 돌려 두기 위해 쓴다.
 * 못 읽거나 없으면 1(정방향). 잘못된 파일이어도 예외를 던지지 않는다.
 */
final class ExifOrientation {

    private static final int TAG_ORIENTATION = 0x0112;

    private ExifOrientation() {
    }

    static int read(byte[] jpeg) {
        try {
            return readOrThrow(jpeg);
        } catch (RuntimeException e) {
            return 1;
        }
    }

    private static int readOrThrow(byte[] b) {
        if (b.length < 4 || u8(b, 0) != 0xFF || u8(b, 1) != 0xD8) {
            return 1;
        }
        int pos = 2;
        while (pos + 4 <= b.length) {
            if (u8(b, pos) != 0xFF) {
                return 1;
            }
            int marker = u8(b, pos + 1);
            if (marker == 0xD9 || marker == 0xDA) { // EOI · 영상 데이터 시작 → 더 이상 메타데이터 없음
                return 1;
            }
            int length = (u8(b, pos + 2) << 8) | u8(b, pos + 3);
            int data = pos + 4;
            if (marker == 0xE1 && length >= 8 && isExifHeader(b, data)) {
                return readTiff(b, data + 6, data + length - 2);
            }
            pos += 2 + length;
        }
        return 1;
    }

    private static boolean isExifHeader(byte[] b, int at) {
        return b[at] == 'E' && b[at + 1] == 'x' && b[at + 2] == 'i' && b[at + 3] == 'f' && b[at + 4] == 0 && b[at + 5] == 0;
    }

    private static int readTiff(byte[] b, int tiff, int end) {
        boolean little;
        if (b[tiff] == 'I' && b[tiff + 1] == 'I') {
            little = true;
        } else if (b[tiff] == 'M' && b[tiff + 1] == 'M') {
            little = false;
        } else {
            return 1;
        }
        if (u16(b, tiff + 2, little) != 42) {
            return 1;
        }
        int ifd = tiff + (int) u32(b, tiff + 4, little);
        int count = u16(b, ifd, little);
        for (int i = 0; i < count; i++) {
            int entry = ifd + 2 + i * 12;
            if (entry + 12 > end) {
                return 1;
            }
            if (u16(b, entry, little) == TAG_ORIENTATION) {
                int value = u16(b, entry + 8, little);
                return value >= 1 && value <= 8 ? value : 1;
            }
        }
        return 1;
    }

    private static int u8(byte[] b, int i) {
        return b[i] & 0xFF;
    }

    private static int u16(byte[] b, int i, boolean little) {
        return little ? u8(b, i) | (u8(b, i + 1) << 8) : (u8(b, i) << 8) | u8(b, i + 1);
    }

    private static long u32(byte[] b, int i, boolean little) {
        return little
                ? (long) u16(b, i, true) | ((long) u16(b, i + 2, true) << 16)
                : ((long) u16(b, i, false) << 16) | u16(b, i + 2, false);
    }
}
