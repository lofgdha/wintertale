package dev.wintertale.client;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

/** Turns a photo from the disk into a small JPEG for the server, and that JPEG into textures. Knows nothing of the game. */
final class PhotoFile {
    private static final int SIDE = 1024;
    /** What the server sends is not trusted: a tiny file may claim to be a gigantic picture. */
    private static final int MAX_SIDE = 2048;
    private static final int SMALLEST = 48;
    private static final int READ_SIDE = 4096;

    /** One picture in several sizes, each a PNG, the largest first. */
    record Levels(float ratio, List<byte[]> pngs) {}

    private PhotoFile() {}

    /** The message of the exception is shown to the player. */
    static byte[] prepare(Path file, int maxBytes) throws IOException {
        byte[] bytes;
        try {
            bytes = Files.readAllBytes(file);
        } catch (IOException e) {
            throw new IOException("Не получилось прочитать файл", e);
        }
        BufferedImage image = turn(read(bytes, Integer.MAX_VALUE), orientation(bytes));
        double scale = Math.min(1, (double) SIDE / Math.max(image.getWidth(), image.getHeight()));
        image = resize(image, Math.max(1, (int) Math.round(image.getWidth() * scale)), Math.max(1, (int) Math.round(image.getHeight() * scale)));
        for (float quality = 0.92F; quality > 0.3F; quality -= 0.12F) {
            byte[] jpeg = write(image, quality);
            if (jpeg.length <= maxBytes) {
                return jpeg;
            }
        }
        throw new IOException("Картинка слишком большая");
    }

    static Levels levels(byte[] jpeg) throws IOException {
        BufferedImage image = read(jpeg, MAX_SIDE);
        float ratio = (float) image.getWidth() / image.getHeight();
        List<byte[]> pngs = new ArrayList<>();
        while (true) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            pngs.add(out.toByteArray());
            if (Math.max(image.getWidth(), image.getHeight()) / 2 < SMALLEST) {
                return new Levels(ratio, pngs);
            }
            image = resize(image, Math.max(1, image.getWidth() / 2), Math.max(1, image.getHeight() / 2));
        }
    }

    private static BufferedImage read(byte[] bytes, int maxSide) throws IOException {
        ImageIO.setUseCache(false);
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IOException("Подходят только JPG и PNG");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, false);
                int longest = Math.max(reader.getWidth(0), reader.getHeight(0));
                if (longest > maxSide) {
                    throw new IOException("Картинка слишком большая");
                }
                ImageReadParam param = reader.getDefaultReadParam();
                int step = Math.max(1, longest / READ_SIDE);
                param.setSourceSubsampling(step, step, 0, 0);
                return reader.read(0, param);
            } catch (IOException e) {
                throw e;
            } catch (RuntimeException e) {
                throw new IOException("Не получилось открыть картинку", e);
            } finally {
                reader.dispose();
            }
        }
    }

    /** Halves step by step, which keeps details clean. Drawing also brings wide phone colours to sRGB. */
    private static BufferedImage resize(BufferedImage image, int width, int height) {
        BufferedImage current = image;
        do {
            int w = Math.max(width, current.getWidth() / 2);
            int h = Math.max(height, current.getHeight() / 2);
            BufferedImage next = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = next.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(current, 0, 0, w, h, Color.WHITE, null);
            graphics.dispose();
            current = next;
        } while (current.getWidth() != width || current.getHeight() != height);
        return current;
    }

    private static byte[] write(BufferedImage image, float quality) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ImageOutputStream output = ImageIO.createImageOutputStream(bytes)) {
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(quality);
            writer.setOutput(output);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }

    /** Phones store a photo lying on its side and only note how to turn it. */
    private static BufferedImage turn(BufferedImage image, int orientation) {
        if (orientation < 2 || orientation > 8) {
            return image;
        }
        int w = image.getWidth();
        int h = image.getHeight();
        AffineTransform transform = switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, h, w);
            default -> new AffineTransform(0, -1, 1, 0, 0, w);
        };
        boolean swap = orientation > 4;
        BufferedImage turned = new BufferedImage(swap ? h : w, swap ? w : h, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = turned.createGraphics();
        graphics.drawImage(image, transform, null);
        graphics.dispose();
        return turned;
    }

    /** The EXIF orientation of a JPEG, 1 if there is none. */
    private static int orientation(byte[] b) {
        int at = 2;
        while (at + 10 < b.length && (b[at] & 255) == 0xFF && (b[at + 1] & 255) != 0xDA) {
            int length = (b[at + 2] & 255) << 8 | b[at + 3] & 255;
            if ((b[at + 1] & 255) == 0xE1 && b[at + 4] == 'E' && b[at + 5] == 'x' && b[at + 6] == 'i' && b[at + 7] == 'f') {
                int tiff = at + 10;
                if (tiff + 8 > b.length) {
                    return 1;
                }
                boolean little = b[tiff] == 'I';
                int directory = tiff + number(b, tiff + 4, 4, little);
                int count = number(b, directory, 2, little);
                for (int i = 0; i < count; i++) {
                    int entry = directory + 2 + i * 12;
                    if (number(b, entry, 2, little) == 0x0112) {
                        return number(b, entry + 8, 2, little);
                    }
                }
                return 1;
            }
            at += 2 + length;
        }
        return 1;
    }

    private static int number(byte[] b, int at, int size, boolean little) {
        if (at < 0 || at + size > b.length) {
            return 0;
        }
        int value = 0;
        for (int i = 0; i < size; i++) {
            value = value << 8 | b[little ? at + size - 1 - i : at + i] & 255;
        }
        return value;
    }
}
