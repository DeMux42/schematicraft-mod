package com.schematicraft.upload;

import com.schematicraft.lib.client.gui.Words;
import com.schematicraft.lib.core.PngFile;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.FileImageOutputStream;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

final class Screenshots {
    private static final float JPEG_QUALITY = 0.92f;

    private Screenshots() {}

    static BufferedImage read(Path png) {
        BufferedImage image = null;
        IOException cause = null;
        try {
            if (PngFile.isComplete(png)) image = ImageIO.read(png.toFile());
        } catch (IOException e) {
            cause = e;
        }
        if (image == null) throw new IllegalStateException(Words.UNREADABLE_SCREENSHOT, cause);
        return image;
    }

    static void writeJpeg(BufferedImage image, Path target) throws IOException {
        BufferedImage opaque = new BufferedImage(
                image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = opaque.createGraphics();
        try {
            graphics.drawImage(image, 0, 0, null);
        } finally {
            graphics.dispose();
        }
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
        try (FileImageOutputStream out = new FileImageOutputStream(target.toFile())) {
            ImageWriteParam quality = writer.getDefaultWriteParam();
            quality.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            quality.setCompressionQuality(JPEG_QUALITY);
            writer.setOutput(out);
            writer.write(null, new IIOImage(opaque, null, null), quality);
        } finally {
            writer.dispose();
        }
    }
}
