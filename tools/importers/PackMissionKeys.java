import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Packs five unchanged PNG frames into vanilla animated item sprites. */
public class PackMissionKeys {
    public static void main(String[] args) throws Exception {
        Path source = Path.of(args[0]);
        Path output = Path.of("src/main/resources/assets/espiral_arsenal/textures/item");
        for (String id : new String[]{"chave_aracnasita", "chave_carnical", "chave_sanatorio"}) {
            BufferedImage sprite = new BufferedImage(16, 80, BufferedImage.TYPE_INT_ARGB);
            for (int i = 0; i < 5; i++) {
                var frame = ImageIO.read(source.resolve(id + i + ".png").toFile());
                if (frame.getWidth() != 16 || frame.getHeight() != 16) throw new IllegalArgumentException(id);
                sprite.setRGB(0, i*16, 16, 16, frame.getRGB(0, 0, 16, 16, null, 0, 16), 0, 16);
            }
            ImageIO.write(sprite, "png", output.resolve(id + ".png").toFile());
            Files.writeString(output.resolve(id + ".png.mcmeta"), """
                    {"animation":{"frametime":2,"frames":[0,1,2,3,4,3,2,1]}}
                    """);
        }
    }
}
