package dev.aqua.client.social.video;

import org.jetbrains.annotations.Nullable;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/** Pictures to JPEG and back. Slow enough to stay away from the render thread. */
public final class Jpeg {
    private Jpeg() {}

    public static byte[] encode(Frame f, float quality) throws IOException {
        BufferedImage img = new BufferedImage(f.width(), f.height(), BufferedImage.TYPE_INT_RGB);
        img.setRGB(0, 0, f.width(), f.height(), f.rgb(), 0, f.width());
        ImageWriter w = ImageIO.getImageWritersByFormatName("jpeg").next();
        try {
            ImageWriteParam p = w.getDefaultWriteParam();
            p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            p.setCompressionQuality(quality);
            ByteArrayOutputStream out = new ByteArrayOutputStream(32 * 1024);
            try (MemoryCacheImageOutputStream s = new MemoryCacheImageOutputStream(out)) {
                w.setOutput(s);
                w.write(null, new IIOImage(img, null, null), p);
            }
            return out.toByteArray();
        } finally {
            w.dispose();
        }
    }

    /** Encodes with as much quality as fits into {@code max} bytes. */
    public static byte[] encodeWithin(Frame f, int max) throws IOException {
        byte[] b = null;
        for (float q : new float[]{0.88f, 0.75f, 0.6f, 0.45f, 0.3f, 0.15f}) {
            b = encode(f, q);
            if (b.length <= max) {
                return b;
            }
        }
        throw new IOException("Picture too large: " + b.length);
    }

    /** Reads a JPEG no larger than the given size; null for anything else. The size is checked before it is unpacked. */
    @Nullable
    public static Frame decode(byte[] data, int maxWidth, int maxHeight) {
        if (data.length < 4 || (data[0] & 255) != 0xFF || (data[1] & 255) != 0xD8) {
            return null;
        }
        ImageReader r = ImageIO.getImageReadersByFormatName("jpeg").next();
        try (MemoryCacheImageInputStream in = new MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
            r.setInput(in, true, true);
            int w = r.getWidth(0), h = r.getHeight(0);
            if (w < 1 || h < 1 || w > maxWidth || h > maxHeight) {
                return null;
            }
            return new Frame(w, h, r.read(0).getRGB(0, 0, w, h, null, 0, w));
        } catch (IOException | RuntimeException e) {
            return null;
        } finally {
            r.dispose();
        }
    }
}
