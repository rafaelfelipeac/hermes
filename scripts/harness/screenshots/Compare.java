import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;

class Compare {
    public static void main(String[] args) throws Exception {
        Path run = Path.of(args[0]);
        BufferedImage expected = ImageIO.read(run.resolve("expected.png").toFile());
        BufferedImage actual = ImageIO.read(run.resolve("actual.png").toFile());
        int width = Math.max(expected.getWidth(), actual.getWidth());
        int height = Math.max(expected.getHeight(), actual.getHeight());
        BufferedImage diff = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        int changes = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (x >= expected.getWidth() || x >= actual.getWidth()
                        || y >= expected.getHeight() || y >= actual.getHeight()
                        || expected.getRGB(x, y) != actual.getRGB(x, y)) {
                    diff.setRGB(x, y, 0xff007f);
                    changes++;
                }
            }
        }
        ImageIO.write(diff, "png", run.resolve("diff.png").toFile());
        System.out.println(changes + " changed pixels");
        if (changes != 0) System.exit(1);
    }
}
