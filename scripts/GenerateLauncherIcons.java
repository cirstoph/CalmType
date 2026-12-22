import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.imageio.ImageIO;

public class GenerateLauncherIcons {
    private static final Color BACKGROUND = new Color(0xD5, 0xE8, 0xE8);
    private static final Color FOREGROUND = new Color(0x31, 0x59, 0x5B);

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
                graphics.setClip(new RoundRectangle2D.Double(0, 0, 108, 108, 56, 56));
            }
            graphics.setColor(BACKGROUND);
            graphics.fillRect(0, 0, 108, 108);
            drawForeground(graphics);
        } finally {
            graphics.dispose();
        }
        ImageIO.write(image, "png", output.toFile());
    }

    private static void drawForeground(Graphics2D graphics) {
        Path2D.Double wave = new Path2D.Double();
        wave.moveTo(25, 36);
        wave.lineTo(33, 36);
        wave.curveTo(43, 36, 43, 22, 51, 22);
        wave.curveTo(59, 22, 62, 50, 71, 50);
        wave.curveTo(80, 50, 78, 36, 83, 36);
        drawShape(graphics, FOREGROUND, 7f, wave);

        graphics.setColor(FOREGROUND);
        double[][] rectangles = {
            {24, 61, 12, 12},
            {40, 61, 12, 12},
            {56, 61, 12, 12},
            {72, 61, 12, 12},
            {24, 78, 12, 12},
            {40, 78, 28, 12},
            {72, 78, 12, 12},
        };
        for (double[] rectangle : rectangles) {
            graphics.fill(new RoundRectangle2D.Double(
                rectangle[0], rectangle[1], rectangle[2], rectangle[3], 8, 8
            ));
        }
    }

    private static void drawShape(Graphics2D graphics, Color color, float width, Shape shape) {
        graphics.setColor(color);
        graphics.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.draw(shape);
    }
}
