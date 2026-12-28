package uet.oop.bomberman.app;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;

/** 16x16 frames cut from the sprite sheet on first use and enlarged to {@link #SIZE}. */
final class Sprites {
    static final int SIZE = 48;
    private static final int FRAME = 16;
    private static final int TRANSPARENT = 0xffff00ff;

    private record Key(int column, int row, boolean centred) {}

    private final BufferedImage sheet;
    private final Map<Key, BufferedImage> cache = new HashMap<>();

    Sprites() throws IOException {
        sheet = ImageIO.read(Resources.url("/sprites.png"));
    }

    BufferedImage get(int column, int row) {
        return cache.computeIfAbsent(new Key(column, row, false), this::cut);
    }

    /** For frames narrower than a tile, which the sheet keeps in the corner. */
    BufferedImage centred(int column, int row) {
        return cache.computeIfAbsent(new Key(column, row, true), this::cut);
    }

    private BufferedImage cut(Key key) {
        BufferedImage frame = new BufferedImage(FRAME, FRAME, BufferedImage.TYPE_INT_ARGB);
        int right = 0;
        int bottom = 0;
        for (int y = 0; y < FRAME; y++) {
            for (int x = 0; x < FRAME; x++) {
                int rgb = sheet.getRGB(key.column * FRAME + x, key.row * FRAME + y);
                if (rgb == TRANSPARENT) continue;
                frame.setRGB(x, y, rgb);
                right = Math.max(right, x + 1);
                bottom = Math.max(bottom, y + 1);
            }
        }
        int scale = SIZE / FRAME;
        int dx = key.centred ? (FRAME - right) * scale / 2 : 0;
        int dy = key.centred ? (FRAME - bottom) * scale / 2 : 0;
        BufferedImage large = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = large.createGraphics();
        g.drawImage(frame, dx, dy, SIZE, SIZE, null);
        g.dispose();
        return large;
    }
}
