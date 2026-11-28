package com.ahmedreda.flm.reporting;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;

/**
 * Converts actual browser screenshots into a GIF. It never enters credentials or drives the page.
 * RunArtifacts decides WHEN capture is safe. This class only resizes, labels, stores and encodes images.
 * The GIF metadata helpers below follow the standard ImageIO GIF format; business tests need not edit them.
 */
public final class FailureGif {
    private static final int MAX_FRAMES = 240;
    private static final int WIDTH = 960;
    private static final int HEIGHT = 720;
    private static final int CAPTION_HEIGHT = 60;
    private static final int FRAME_DELAY_CENTISECONDS = 80; // GIF time unit: 80 / 100 = 0.8 seconds.

    // Keep compressed PNGs instead of hundreds of full-size BufferedImages in memory.
    private final ArrayDeque<byte[]> frames = new ArrayDeque<>();
    private WebDriver browser;

    /** Use this test browser as the source of future screenshots. */
    public void start(WebDriver browser) {
        this.browser = browser;
    }

    /** Capture one screenshot from the browser and add the supplied caption. */
    public void capture(String caption) throws IOException {
        if (browser == null) {
            return;
        }
        byte[] png = ((TakesScreenshot) browser).getScreenshotAs(OutputType.BYTES);
        BufferedImage screenshot = ImageIO.read(new ByteArrayInputStream(png));
        if (screenshot == null) {
            throw new IOException("SCREENSHOT_NOT_PNG");
        }
        addFrame(screenshot, caption);
    }

    /** Resize and store one frame; keep only the most recent frames when full. */
    void addFrame(BufferedImage screenshot, String caption) throws IOException {
        BufferedImage frame = labelledFrame(screenshot, caption);
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(frame, "png", png);
        if (frames.size() == MAX_FRAMES) {
            frames.removeFirst(); // Long runs retain the most recent browser states.
        }
        frames.addLast(png.toByteArray());
    }

    /** Fit the screenshot below a caption without changing its aspect ratio. */
    private BufferedImage labelledFrame(BufferedImage screenshot, String caption) {
        BufferedImage frame = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = frame.createGraphics();
        try {
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, WIDTH, HEIGHT);
            double scale = Math.min((double) WIDTH / screenshot.getWidth(),
                (double) (HEIGHT - CAPTION_HEIGHT) / screenshot.getHeight());
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(screenshot, 0, CAPTION_HEIGHT,
                (int) (screenshot.getWidth() * scale), (int) (screenshot.getHeight() * scale), null);
            drawCaption(graphics, caption);
        } finally {
            graphics.dispose();
        }
        return frame;
    }

    /** Draw a short step title above the browser screenshot. */
    private void drawCaption(Graphics2D graphics, String caption) {
        graphics.setColor(new Color(32, 48, 71));
        graphics.fillRect(0, 0, WIDTH, CAPTION_HEIGHT);
        graphics.setColor(Color.WHITE);
        graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
        if (caption.length() > 105) {
            caption = caption.substring(0, 102) + "...";
        }
        graphics.drawString(caption, 16, 26);
        graphics.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        graphics.drawString("Real browser screenshots - sampled during Selenium actions - credential entry omitted", 16, 47);
    }

    /** Save the stored frames as a GIF; return false when no safe frames exist. */
    public boolean write(Path file) throws IOException {
        if (frames.isEmpty()) {
            return false;
        }
        ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
        try (ImageOutputStream output = ImageIO.createImageOutputStream(file.toFile())) {
            writer.setOutput(output);
            writer.prepareWriteSequence(null);
            boolean firstFrame = true;
            for (byte[] png : frames) {
                BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
                IIOMetadata metadata = frameMetadata(writer, image, firstFrame);
                writer.writeToSequence(new IIOImage(image, null, metadata), null);
                firstFrame = false;
            }
            writer.endWriteSequence();
        } finally {
            writer.dispose();
        }
        return true;
    }

    /** Set the playback delay and looping information for one GIF frame. */
    private IIOMetadata frameMetadata(ImageWriter writer, BufferedImage frame, boolean firstFrame) throws IOException {
        IIOMetadata metadata = writer.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(frame), null);
        String format = metadata.getNativeMetadataFormatName();
        IIOMetadataNode root = (IIOMetadataNode) metadata.getAsTree(format);
        IIOMetadataNode control = metadataChild(root, "GraphicControlExtension");
        control.setAttribute("disposalMethod", "none");
        control.setAttribute("userInputFlag", "FALSE");
        control.setAttribute("transparentColorFlag", "FALSE");
        control.setAttribute("delayTime", Integer.toString(FRAME_DELAY_CENTISECONDS));
        control.setAttribute("transparentColorIndex", "0");
        if (firstFrame) {
            addLoopExtension(root);
        }
        metadata.setFromTree(format, root);
        return metadata;
    }

    /** Make the GIF replay from the first frame after it ends. */
    private void addLoopExtension(IIOMetadataNode root) {
        IIOMetadataNode loop = new IIOMetadataNode("ApplicationExtension");
        loop.setAttribute("applicationID", "NETSCAPE");
        loop.setAttribute("authenticationCode", "2.0");
        loop.setUserObject(new byte[]{1, 0, 0});
        metadataChild(root, "ApplicationExtensions").appendChild(loop);
    }

    /** Return the named GIF metadata node, creating it when needed. */
    private IIOMetadataNode metadataChild(IIOMetadataNode parent, String name) {
        for (int index = 0; index < parent.getLength(); index++) {
            if (parent.item(index).getNodeName().equals(name)) {
                return (IIOMetadataNode) parent.item(index);
            }
        }
        IIOMetadataNode child = new IIOMetadataNode(name);
        parent.appendChild(child);
        return child;
    }

    /** Release the stored frames and browser reference after the report is saved. */
    public void clear() {
        frames.clear();
        browser = null;
    }
}
