package com.ahmedreda.flm.reporting;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Path;
import java.util.ArrayDeque;
import javax.imageio.*;
import javax.imageio.metadata.*;
import javax.imageio.stream.ImageOutputStream;
import org.openqa.selenium.*;

/** Browser screenshots sampled during Selenium interactions, encoded as a playable GIF. */
public final class FailureGif {
    private static final int LIMIT = 240;
    // PNG compression bounds memory use without retaining hundreds of uncompressed screen images.
    private final ArrayDeque<byte[]> frames = new ArrayDeque<>();
    private WebDriver driver;
    public void start(WebDriver driver) { this.driver = driver; }
    public void capture(String caption) throws IOException {
        if (driver == null) return;
        byte[] png = ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
        BufferedImage source = ImageIO.read(new ByteArrayInputStream(png));
        if (source == null) throw new IOException("SCREENSHOT_NOT_PNG");
        addFrame(source, caption);
    }
    // Package access also allows the encoder to be verified with synthetic frames, without an account.
    void addFrame(BufferedImage source, String caption) throws IOException {
        BufferedImage frame = new BufferedImage(960, 720, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = frame.createGraphics();
        try {
            g.setColor(Color.WHITE); g.fillRect(0, 0, 960, 720);
            double scale = Math.min(960.0 / source.getWidth(), 660.0 / source.getHeight());
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(source, 0, 60, (int)(source.getWidth()*scale), (int)(source.getHeight()*scale), null);
            g.setColor(new Color(32, 48, 71)); g.fillRect(0, 0, 960, 60);
            g.setColor(Color.WHITE); g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
            g.drawString(caption.length() > 105 ? caption.substring(0, 102) + "..." : caption, 16, 26);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
            g.drawString("Real browser screenshots - sampled during Selenium actions - credential entry omitted", 16, 47);
        } finally { g.dispose(); }
        if (frames.size() == LIMIT) frames.removeFirst();
        ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        ImageIO.write(frame, "png", encoded);
        frames.addLast(encoded.toByteArray());
    }
    public boolean write(Path file) throws IOException {
        if (frames.isEmpty()) return false;
        ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
        try (ImageOutputStream output = ImageIO.createImageOutputStream(file.toFile())) {
            writer.setOutput(output); writer.prepareWriteSequence(null);
            boolean first = true;
            for (byte[] png : frames) {
                BufferedImage frame = ImageIO.read(new ByteArrayInputStream(png));
                IIOMetadata metadata = writer.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(frame), null);
                String format = metadata.getNativeMetadataFormatName();
                IIOMetadataNode root = (IIOMetadataNode) metadata.getAsTree(format);
                IIOMetadataNode control = child(root, "GraphicControlExtension");
                control.setAttribute("disposalMethod", "none"); control.setAttribute("userInputFlag", "FALSE");
                control.setAttribute("transparentColorFlag", "FALSE"); control.setAttribute("delayTime", "80");
                control.setAttribute("transparentColorIndex", "0");
                if (first) {
                    IIOMetadataNode loop = new IIOMetadataNode("ApplicationExtension");
                    loop.setAttribute("applicationID", "NETSCAPE"); loop.setAttribute("authenticationCode", "2.0");
                    loop.setUserObject(new byte[]{1, 0, 0}); child(root, "ApplicationExtensions").appendChild(loop);
                    first = false;
                }
                metadata.setFromTree(format, root);
                writer.writeToSequence(new IIOImage(frame, null, metadata), null);
            }
            writer.endWriteSequence();
        } finally { writer.dispose(); }
        return true;
    }
    public void clear() { frames.clear(); driver = null; }
    private static IIOMetadataNode child(IIOMetadataNode parent, String name) {
        for (int i=0; i<parent.getLength(); i++) if (parent.item(i).getNodeName().equals(name)) return (IIOMetadataNode) parent.item(i);
        IIOMetadataNode node = new IIOMetadataNode(name); parent.appendChild(node); return node;
    }
}
