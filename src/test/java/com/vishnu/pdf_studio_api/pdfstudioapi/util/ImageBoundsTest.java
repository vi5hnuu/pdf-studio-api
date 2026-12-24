package com.vishnu.pdf_studio_api.pdfstudioapi.util;

import com.vishnu.pdf_studio_api.pdfstudioapi.exception.ApiException;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class ImageBoundsTest {

    private static byte[] png(int width, int height) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_BYTE_BINARY), "png", out);
        return out.toByteArray();
    }

    @Test
    void aSmallFileDeclaringAHugeCanvasIsRejectedBeforeDecoding() throws Exception {
        // A tiny file can still decode to an enormous bitmap; the byte cap alone let it through.
        byte[] wide = png(ImageBounds.MAX_SIDE + 1, 1);
        ApiException thrown = assertThrows(ApiException.class,
                () -> ImageBounds.requireWithinLimit(wide, "An image mark"));
        assertTrue(thrown.getMessage().contains("pixels"), thrown.getMessage());
    }

    @Test
    void anOrdinaryImagePassesAndGarbageIsNotAnImage() throws Exception {
        assertDoesNotThrow(() -> ImageBounds.requireWithinLimit(png(40, 20), "A signature"));
        assertThrows(ApiException.class,
                () -> ImageBounds.requireWithinLimit(new byte[]{1, 2, 3, 4}, "A signature"));
    }
}
