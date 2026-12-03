package com.example.isekaistatus.client.datapad;

import com.mojang.blaze3d.platform.NativeImage;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** แปลงรูปสำหรับ IG: ย่อ + บีบเป็น JPEG ก่อนอัปโหลด */
public final class ImageUtil {
    public static final int MAX_SIDE = 720;

    public static BufferedImage fromFile(Path path) throws Exception {
        if (Files.size(path) > 30L * 1024 * 1024) throw new Exception("ไฟล์ใหญ่เกิน 30MB");
        BufferedImage img = ImageIO.read(path.toFile());
        if (img == null) throw new Exception("รองรับเฉพาะ PNG / JPG / BMP / GIF");
        return img;
    }

    public static BufferedImage fromNative(NativeImage ni) {
        int w = ni.getWidth(), h = ni.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int p = ni.getPixelRGBA(x, y); // ABGR
                int r = p & 0xFF, g = (p >> 8) & 0xFF, b = (p >> 16) & 0xFF;
                out.setRGB(x, y, (r << 16) | (g << 8) | b);
            }
        return out;
    }

    public static BufferedImage scaled(BufferedImage src, int maxSide) {
        int w = src.getWidth(), h = src.getHeight();
        double k = Math.min(1.0, maxSide / (double) Math.max(w, h));
        int nw = Math.max(1, (int) Math.round(w * k)), nh = Math.max(1, (int) Math.round(h * k));
        BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setColor(java.awt.Color.BLACK);
        g.fillRect(0, 0, nw, nh);
        g.drawImage(src, 0, 0, nw, nh, null);
        g.dispose();
        return out;
    }

    public static byte[] toJpeg(BufferedImage src, int maxBytes) throws Exception {
        BufferedImage img = scaled(src, MAX_SIDE);
        float q = 0.86f;
        byte[] out;
        do {
            out = writeJpeg(img, q);
            q -= 0.12f;
        } while (out.length > maxBytes && q > 0.2f);
        if (out.length > maxBytes) out = writeJpeg(scaled(img, 400), 0.6f);
        return out;
    }

    private static byte[] writeJpeg(BufferedImage img, float quality) throws Exception {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(bos)) {
            writer.setOutput(ios);
            ImageWriteParam p = writer.getDefaultWriteParam();
            p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            p.setCompressionQuality(quality);
            writer.write(null, new IIOImage(img, null, null), p);
        } finally {
            writer.dispose();
        }
        return bos.toByteArray();
    }

    public static NativeImage toNative(BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        NativeImage ni = new NativeImage(NativeImage.Format.RGBA, w, h, false);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int rgb = img.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
                ni.setPixelRGBA(x, y, 0xFF000000 | (b << 16) | (g << 8) | r);
            }
        return ni;
    }

    public static BufferedImage decode(byte[] data) throws Exception {
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(data));
        if (img == null) throw new Exception("decode failed");
        return img;
    }

    private ImageUtil() {}
}
