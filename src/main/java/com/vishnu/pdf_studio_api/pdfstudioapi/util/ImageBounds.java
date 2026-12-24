package com.vishnu.pdf_studio_api.pdfstudioapi.util;

import com.vishnu.pdf_studio_api.pdfstudioapi.exception.ApiException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;

/**
 * Checks an uploaded image's pixel dimensions before it is decoded.
 *
 * <p>A byte cap alone does not bound memory: a few hundred kilobytes of PNG can declare a
 * 50 000 x 50 000 canvas, which decodes to gigabytes. The header is read without the pixels.
 */
public final class ImageBounds {

    /** Generous for a signature or a placed picture; far below what threatens the heap. */
    public static final int MAX_SIDE = 4000;

    private ImageBounds() {
    }

    /**
     * Rejects [bytes] as a client error when no reader understands them or either side exceeds
     * {@link #MAX_SIDE}. [subject] starts the message, e.g. "An image mark".
     */
    public static void requireWithinLimit(byte[] bytes, String subject) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = in == null ? null : ImageIO.getImageReaders(in);
            if (readers == null || !readers.hasNext()) {
                throw ApiException.badRequest(subject + " is not a valid image.");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width > MAX_SIDE || height > MAX_SIDE) {
                    throw ApiException.badRequest(subject + " is " + width + "x" + height
                            + " pixels; the limit is " + MAX_SIDE + "x" + MAX_SIDE + ".");
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException unreadable) {
            throw ApiException.badRequest(subject + " is not a valid image.");
        }
    }
}
