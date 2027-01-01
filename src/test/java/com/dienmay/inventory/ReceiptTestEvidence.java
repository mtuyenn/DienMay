package com.dienmay.inventory;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Base64;
import javax.imageio.ImageIO;

final class ReceiptTestEvidence {
    private ReceiptTestEvidence() {}

    static byte[] png(boolean signed) {
        var image = new BufferedImage(420, 140, BufferedImage.TYPE_INT_ARGB);
        if (signed) {
            var pen = image.createGraphics();
            pen.setColor(java.awt.Color.BLACK);
            pen.drawPolyline(new int[]{20, 60, 54, 110}, new int[]{95, 36, 80, 52}, 4);
            pen.dispose();
        }
        try (var out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String dataUrl(boolean signed) {
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(png(signed));
    }
}
