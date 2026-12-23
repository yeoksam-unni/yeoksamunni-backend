package com.yeoksamunni.face.service;

import com.yeoksamunni.common.exception.ApiException;
import com.yeoksamunni.common.exception.BadRequestException;
import org.springframework.http.HttpStatus;

import java.util.Arrays;
import java.util.Base64;

// AI 서버로 넘기기 전에 사진의 형식과 크기를 확인.
// 용량이 작아도 펼치면 몇 GB가 되는 사진이 있어서, 사진을 열지 않고 파일 앞부분에 적힌 크기만 읽음.
// 앞부분이 조금이라도 규격과 다르면 거절 (여기와 AI 서버가 크기를 다르게 읽으면 검사를 피할 수 있음)
public final class PhotoCheck {

    static final int MAX_SIDE = 2048; // 화면이 줄여서 보내는 크기 (frontend/src/face/photo.js의 MAX_SIZE)

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final int IHDR = 0x49484452;
    private static final int IDAT = 0x49444154;

    private PhotoCheck() {
    }

    // JSON에 글자로 담긴 사진
    public static void check(String base64) {
        try {
            check(Base64.getDecoder().decode(base64));
        } catch (IllegalArgumentException e) {
            throw unreadable();
        }
    }

    public static void check(byte[] photo) {
        long[] size;
        try {
            size = isPng(photo) ? pngSize(photo) : jpegSize(photo);
        } catch (ArrayIndexOutOfBoundsException e) { // 중간에 잘린 파일
            throw unreadable();
        }
        if (size[0] < 1 || size[1] < 1) {
            throw unreadable();
        }
        if (size[0] > MAX_SIDE || size[1] > MAX_SIDE) {
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "PHOTO_TOO_LARGE",
                    "사진이 너무 커요. 가로세로 " + MAX_SIDE + "픽셀 이하로 줄여서 올려주세요");
        }
    }

    private static boolean isPng(byte[] b) {
        return b.length > PNG.length && Arrays.equals(b, 0, PNG.length, PNG, 0, PNG.length);
    }

    // PNG: 첫 조각(IHDR)에 크기가 있음. 사진 내용(IDAT) 전에 IHDR이 또 나오면 거절
    private static long[] pngSize(byte[] b) {
        int at = PNG.length;
        if (int32(b, at) != 13 || int32(b, at + 4) != IHDR) {
            throw unreadable();
        }
        long[] size = {uint32(b, at + 8), uint32(b, at + 12)};
        while (true) {
            long next = at + 12 + uint32(b, at); // 길이 4 + 이름 4 + 내용 + 검사값 4
            if (next >= b.length) {
                throw unreadable();
            }
            at = (int) next;
            int name = int32(b, at + 4);
            if (name == IDAT) {
                return size;
            }
            if (name == IHDR) {
                throw unreadable();
            }
        }
    }

    // JPEG: 조각을 차례로 넘기며 크기가 적힌 조각(SOF)을 찾음. 사진 내용(SOS) 전에 정확히 한 번 나와야 함
    private static long[] jpegSize(byte[] b) {
        if (b[0] != (byte) 0xFF || b[1] != (byte) 0xD8) {
            throw unreadable();
        }
        long[] size = null;
        int at = 2;
        while (true) {
            if (b[at] != (byte) 0xFF) {
                throw unreadable();
            }
            int marker = b[at + 1] & 0xFF;
            int length = uint16(b, at + 2);
            if (marker < 0xC0 || marker >= 0xD0 && marker <= 0xD9 || marker == 0xFF || length < 2) { // 내용이 없는 조각은 여기 나올 수 없음
                throw unreadable();
            }
            if (marker == 0xDA) {
                if (size == null) {
                    throw unreadable();
                }
                return size;
            }
            if (marker <= 0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC) { // SOF (C4, C8, CC는 다른 조각)
                if (size != null) {
                    throw unreadable();
                }
                size = new long[]{uint16(b, at + 7), uint16(b, at + 5)};
            }
            at += 2 + length;
        }
    }

    private static int uint16(byte[] b, int at) {
        return (b[at] & 0xFF) << 8 | b[at + 1] & 0xFF;
    }

    private static int int32(byte[] b, int at) {
        return uint16(b, at) << 16 | uint16(b, at + 2);
    }

    private static long uint32(byte[] b, int at) {
        return int32(b, at) & 0xFFFFFFFFL;
    }

    private static BadRequestException unreadable() {
        return new BadRequestException("사진을 읽을 수 없어요. JPG나 PNG 사진으로 다시 올려주세요");
    }
}
