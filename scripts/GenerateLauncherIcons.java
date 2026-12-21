import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.imageio.ImageIO;

public class GenerateLauncherIcons {
    private static final Color BACKGROUND_START = new Color(0x10, 0x2A, 0x2A);
    private static final Color BACKGROUND_END = new Color(0x1F, 0x4D, 0x4D);
    private static final Color STATUS = new Color(0x8B, 0xE9, 0xC0);

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        Path resources = Path.of("").toAbsolutePath().resolve("app/src/main/res");
        if (!Files.isDirectory(resources)) {
            throw new IllegalStateException("Run from the repository root");
        }
        Map<String, Integer> densities = new LinkedHashMap<>();
        densities.put("mdpi", 48);
        densities.put("hdpi", 72);
        densities.put("xhdpi", 96);
        densities.put("xxhdpi", 144);
        densities.put("xxxhdpi", 192);
        for (Map.Entry<String, Integer> density : densities.entrySet()) {
            Path directory = resources.resolve("mipmap-" + density.getKey());
            Files.createDirectories(directory);
            writeIcon(directory.resolve("ic_launcher.png"), density.getValue(), false);
            writeIcon(directory.resolve("ic_launcher_round.png"), density.getValue(), true);
        }
    }

    private static void writeIcon(Path output, int size, boolean round) throws IOException {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.scale(size / 108.0, size / 108.0);
            if (round) {
                graphics.setClip(new Ellipse2D.Double(0, 0, 108, 108));
            } else {
                graphics.setClip(new RoundRectangle2D.Double(0, 0, 108, 108, 24, 24));
            }
            graphics.setPaint(new GradientPaint(0f, 0f, BACKGROUND_START, 108f, 108f, BACKGROUND_END));
            graphics.fillRect(0, 0, 108, 108);
            drawForeground(graphics);
        } finally {
            graphics.dispose();
        }
        ImageIO.write(image, "png", output.toFile());
    }

    private static void drawForeground(Graphics2D graphics) {
        graphics.setColor(Color.WHITE);
        graphics.fill(new RoundRectangle2D.Double(46, 28, 16, 34, 16, 16));
        Path2D.Double micArc = new Path2D.Double();
        micArc.moveTo(38, 50);
        micArc.lineTo(38, 54);
        micArc.curveTo(38, 62.8, 45.2, 70, 54, 70);
        micArc.curveTo(62.8, 70, 70, 62.8, 70, 54);
        micArc.lineTo(70, 50);
        drawShape(graphics, Color.WHITE, 3f, micArc);
        drawShape(graphics, Color.WHITE, 3f, new Line2D.Double(54, 70, 54, 78));
        drawShape(graphics, Color.WHITE, 3f, new Line2D.Double(46, 78, 62, 78));

        Path2D.Double smallWave = new Path2D.Double();
        smallWave.moveTo(36, 40);
        smallWave.curveTo(33.5, 42.5, 32, 46, 32, 50);
        smallWave.curveTo(32, 53.5, 33.5, 57.5, 36, 60);
        drawShape(graphics, new Color(255, 255, 255, 187), 2.5f, smallWave);

        Path2D.Double mediumWave = new Path2D.Double();
        mediumWave.moveTo(30, 34);
        mediumWave.curveTo(26, 38, 23.5, 43.5, 23.5, 50);
        mediumWave.curveTo(23.5, 56.5, 26, 62, 30, 66);
        drawShape(graphics, new Color(255, 255, 255, 136), 2.5f, mediumWave);

        graphics.setColor(new Color(255, 255, 255, 187));
        for (double x : new double[]{68, 78}) {
            for (double y : new double[]{46, 58}) {
                graphics.fill(new Rectangle2D.Double(x, y, 7, 7));
            }
        }
        graphics.setColor(STATUS);
        graphics.fill(new Ellipse2D.Double(67, 21, 20, 20));
    }

    private static void drawShape(Graphics2D graphics, Color color, float width, Shape shape) {
        graphics.setColor(color);
        graphics.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.draw(shape);
    }
}
