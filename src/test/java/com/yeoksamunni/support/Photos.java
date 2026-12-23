package com.yeoksamunni.support;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;

// 테스트용 사진 (까만 그림)
public final class Photos {

    private Photos() {
    }

    // format: jpg, png, gif, bmp
    public static byte[] of(String format, int width, int height) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), format, out);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return out.toByteArray();
    }

    public static String base64(String format, int width, int height) {
        return Base64.getEncoder().encodeToString(of(format, width, height));
    }
}
