package uet.oop.bomberman.app;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import uet.oop.bomberman.core.Blast;
import uet.oop.bomberman.core.Bomb;
import uet.oop.bomberman.core.Cell;
import uet.oop.bomberman.core.Direction;
import uet.oop.bomberman.core.Enemy;
import uet.oop.bomberman.core.Game;
import uet.oop.bomberman.core.HighScores;
import uet.oop.bomberman.core.Item;
import uet.oop.bomberman.core.Player;
import uet.oop.bomberman.core.Tile;

/** Draws on a canvas of fixed size; the panel scales it to the window. */
final class Renderer {
    static final int TILE = Sprites.SIZE;
    static final int HUD = TILE;
    static final int WIDTH = 20 * TILE;
    static final int HEIGHT = 13 * TILE + HUD;
    static final int MENU_TOP = 300;
    static final int MENU_LINE = 52;
    static final int MENU_LEFT = 60;

    private static final Color GOLD = new Color(255, 200, 40);
    private static final Color SHADE = new Color(0, 0, 0, 190);
    private static final Color GRASS = new Color(80, 160, 0);
    private static final int[] FLAME_FRAMES = {0, 1, 2, 2, 1, 0};

    private final Sprites sprites = new Sprites();
    private final BufferedImage background = ImageIO.read(Resources.url("/menu.png"));
    private final Font font;

    Renderer() throws IOException {
        try (InputStream in = Resources.url("/emulogic.ttf").openStream()) {
            font = Font.createFont(Font.TRUETYPE_FONT, in);
        } catch (FontFormatException e) {
            throw new IOException("broken font", e);
        }
    }

    // Screens

    void menu(Graphics2D g, List<String> lines, int selected) {
        double scale = Math.max((double) WIDTH / background.getWidth(), (double) HEIGHT / background.getHeight());
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(background, 0, 0, (int) (background.getWidth() * scale), (int) (background.getHeight() * scale), null);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setColor(SHADE);
        g.fillRoundRect(MENU_LEFT - 30, MENU_TOP - 30, 470, lines.size() * MENU_LINE + 40, 24, 24);
        for (int i = 0; i < lines.size(); i++)
            text(g, lines.get(i), MENU_LEFT, menuLine(i).y + 32, 22, i == selected ? GOLD : Color.WHITE);
    }

    /** Where a menu line is, for the mouse. */
    static Rectangle menuLine(int i) {
        return new Rectangle(MENU_LEFT, MENU_TOP + i * MENU_LINE, 410, MENU_LINE);
    }

    void help(Graphics2D g) {
        page(g, "HOW TO PLAY");
        String[] lines = {"ARROWS OR WASD   MOVE", "SPACE            BOMB", "ESC              PAUSE",
                "M                MUTE"};
        int y = 170;
        for (String line : lines) {
            text(g, line, 150, y, 16, Color.WHITE);
            y += 36;
        }
        text(g, "BLOW UP THE BRICKS TO FIND THE PORTAL.", 150, y + 14, 13, GOLD);
        text(g, "IT OPENS ONCE EVERY ENEMY IS GONE.", 150, y + 42, 13, GOLD);
        y += 70;
        Object[][] items = {{0, "ONE MORE BOMB"}, {1, "LONGER FLAMES"}, {2, "FASTER SHOES"}};
        for (Object[] item : items) {
            g.drawImage(sprites.get((int) item[0], 10), 150, y, null);
            text(g, (String) item[1], 215, y + 32, 14, Color.WHITE);
            y += 56;
        }
        y -= 168;
        for (Enemy.Kind kind : Enemy.Kind.values()) {
            g.drawImage(enemyFrame(kind, false, 0), 530, y - 10, null);
            text(g, kind + "  " + kind.score, 590, y + 22, 14, Color.WHITE);
            y += 50;
        }
    }

    void scores(Graphics2D g, HighScores scores) {
        page(g, "HIGH SCORES");
        int y = 230;
        int place = 1;
        for (long score : scores.all()) {
            centred(g, "%d.  %6d".formatted(place, score), y, 24, place == 1 ? GOLD : Color.WHITE);
            place++;
            y += 60;
        }
    }

    private void page(Graphics2D g, String title) {
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, WIDTH, HEIGHT);
        centred(g, title, 100, 32, GOLD);
        centred(g, "ESC: BACK", HEIGHT - 30, 14, Color.GRAY);
    }

    void overlay(Graphics2D g, String title, String hint) {
        g.setColor(SHADE);
        g.fillRect(0, 0, WIDTH, HEIGHT);
        centred(g, title, HEIGHT / 2 - 20, 40, GOLD);
        centred(g, hint, HEIGHT / 2 + 40, 14, Color.WHITE);
    }

    // The game

    void game(Graphics2D g, Game game) {
        hud(g, game);
        AffineTransform canvas = g.getTransform();
        var clip = g.getClip();
        g.clipRect(0, HUD, WIDTH, HEIGHT - HUD);
        g.setColor(Color.BLACK);
        g.fillRect(0, HUD, WIDTH, HEIGHT - HUD);
        g.translate(-camera(game.player().x(), game.level().width(), WIDTH),
                HUD - camera(game.player().y(), game.level().height(), HEIGHT - HUD));

        board(g, game);
        for (Bomb bomb : game.bombs()) {
            int beat = Math.floorDiv(bomb.fuse(), 18) % 4;
            draw(g, sprites.centred(beat == 3 ? 1 : beat, 3), bomb.cell());
        }
        for (Blast blast : game.blasts()) {
            int frame = FLAME_FRAMES[blast.ticks() * FLAME_FRAMES.length / Game.BLAST_TICKS];
            for (Map.Entry<Cell, Blast.Part> part : blast.parts().entrySet())
                draw(g, flame(part.getValue(), frame), part.getKey());
        }
        for (Enemy enemy : game.enemies()) enemy(g, game, enemy);
        player(g, game);

        g.setTransform(canvas);
        g.setClip(clip);
        if (game.phase() == Game.Phase.READY) banner(g, "LEVEL " + game.levelNumber());
        if (game.phase() == Game.Phase.LEVEL_CLEARED) banner(g, "LEVEL CLEARED!");
    }

    /** Keeps the player in the middle without showing anything beyond the level. */
    static double camera(int position, int tiles, int view) {
        double size = tiles * TILE;
        if (size <= view) return (size - view) / 2;
        double centre = pixels(position) + TILE / 2.0;
        return Math.clamp(centre - view / 2.0, 0, size - view);
    }

    private static double pixels(int units) {
        return (double) units * TILE / Game.UNITS;
    }

    private void board(Graphics2D g, Game game) {
        g.setColor(GRASS);
        g.fillRect(0, 0, game.level().width() * TILE, game.level().height() * TILE);
        for (int y = 0; y < game.level().height(); y++) {
            for (int x = 0; x < game.level().width(); x++) {
                Cell cell = new Cell(x, y);
                Tile tile = game.tile(cell);
                int burning = game.burningTicks(cell);
                if (tile == Tile.WALL) draw(g, sprites.get(5, 0), cell);
                else if (burning >= 0) draw(g, sprites.get(7, 1 + Math.min(burning * 3 / Game.BLAST_TICKS, 2)), cell);
                else if (tile == Tile.BRICK) draw(g, sprites.get(7, 0), cell);
                Item item = game.visibleItem(cell);
                if (item != null) item(g, item, cell, game.portalIsOpen());
            }
        }
    }

    private void item(Graphics2D g, Item item, Cell cell, boolean portalIsOpen) {
        BufferedImage image = switch (item) {
            case BOMBS -> sprites.get(0, 10);
            case FLAMES -> sprites.get(1, 10);
            case SPEED -> sprites.get(2, 10);
            case PORTAL -> sprites.get(4, 0);
        };
        Composite before = g.getComposite();
        if (item == Item.PORTAL && !portalIsOpen)
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.45F));
        draw(g, image, cell);
        g.setComposite(before);
    }

    private BufferedImage flame(Blast.Part part, int frame) {
        return switch (part) {
            case CENTER -> sprites.get(0, 4 + frame);
            case VERTICAL -> sprites.get(1 + frame, 5);
            case UP_END -> sprites.get(1 + frame, 4);
            case DOWN_END -> sprites.get(1 + frame, 6);
            case HORIZONTAL -> sprites.get(1, 7 + frame);
            case LEFT_END -> sprites.get(0, 7 + frame);
            case RIGHT_END -> sprites.get(2, 7 + frame);
        };
    }

    private void enemy(Graphics2D g, Game game, Enemy enemy) {
        BufferedImage image;
        if (enemy.alive()) {
            boolean right = enemy.heading() == Direction.RIGHT || enemy.heading() == Direction.UP;
            image = enemyFrame(enemy.kind(), right, walkFrame(game.phaseTicks()));
        } else {
            int stage = enemy.deadTicks() * 6 / Game.CORPSE_TICKS;  // stunned for half the time, then gone
            image = stage < 3 ? deadFrame(enemy.kind()) : sprites.get(15, Math.min(stage - 3, 2));
        }
        draw(g, image, pixels(enemy.x()), pixels(enemy.y()));
    }

    private BufferedImage enemyFrame(Enemy.Kind kind, boolean right, int frame) {
        int side = right ? 1 : 0;
        return switch (kind) {
            case BALLOOM -> sprites.get(9 + side, frame);
            case ONEAL -> sprites.get(11 + side, frame);
            case DOLL -> sprites.get(13 + side, frame);
            case MINVO -> sprites.get(8 + side, 5 + frame);
            case KONDORIA -> sprites.get(10 + side, 5 + frame);
        };
    }

    private BufferedImage deadFrame(Enemy.Kind kind) {
        return switch (kind) {
            case BALLOOM -> sprites.get(9, 3);
            case ONEAL -> sprites.get(11, 3);
            case DOLL -> sprites.get(13, 3);
            case MINVO -> sprites.get(8, 8);
            case KONDORIA -> sprites.get(10, 8);
        };
    }

    private void player(Graphics2D g, Game game) {
        Player player = game.player();
        double x = pixels(player.x());
        double y = pixels(player.y());
        if (game.phase() == Game.Phase.DYING) {
            int frame = game.phaseTicks() * 3 / (Game.DYING_TICKS * 2 / 3);
            if (frame < 3) draw(g, sprites.centred(4 + frame, 2), x, y);
            return;
        }
        int column = switch (player.facing()) {
            case UP -> 0;
            case RIGHT -> 1;
            case DOWN -> 2;
            case LEFT -> 3;
        };
        int row = player.moving() ? new int[] {1, 0, 2, 0}[game.phaseTicks() / 10 % 4] : 0;
        draw(g, sprites.get(column, row), x + TILE / 8.0, y);  // the bomber is 12 of 16 pixels wide
    }

    private static int walkFrame(int ticks) {
        return new int[] {0, 1, 2, 1}[ticks / 18 % 4];
    }

    private static void draw(Graphics2D g, BufferedImage image, Cell cell) {
        g.drawImage(image, cell.x() * TILE, cell.y() * TILE, null);
    }

    private static void draw(Graphics2D g, BufferedImage image, double x, double y) {
        g.drawImage(image, AffineTransform.getTranslateInstance(x, y), null);
    }

    private void hud(Graphics2D g, Game game) {
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, WIDTH, HUD);
        Player player = game.player();
        text(g, "SCORE " + game.score(), 14, 32, 16, GOLD);
        text(g, "LEVEL " + game.levelNumber(), 270, 32, 16, Color.WHITE);
        text(g, "ENEMIES " + game.enemiesLeft(), 420, 32, 16, Color.WHITE);
        int x = 620;
        int[][] counters = {{0, player.bombs()}, {1, player.flames()}, {2, player.speedUps()}};
        for (int[] counter : counters) {
            g.drawImage(sprites.get(counter[0], 10), x, 10, 28, 28, null);
            text(g, String.valueOf(counter[1]), x + 34, 32, 16, Color.WHITE);
            x += 70;
        }
        g.drawImage(sprites.centred(2, 0), 850, 4, 40, 40, null);
        text(g, "x" + game.lives(), 892, 32, 16, Color.WHITE);
    }

    private void banner(Graphics2D g, String s) {
        g.setColor(SHADE);
        g.fillRect(0, HEIGHT / 2 - 50, WIDTH, 90);
        centred(g, s, HEIGHT / 2 + 10, 32, GOLD);
    }

    private void centred(Graphics2D g, String s, int baseline, float size, Color color) {
        double width = g.getFontMetrics(font.deriveFont(size)).getStringBounds(s, g).getWidth();
        text(g, s, (int) ((WIDTH - width) / 2), baseline, size, color);
    }

    private void text(Graphics2D g, String s, int x, int baseline, float size, Color color) {
        g.setFont(font.deriveFont(size));
        g.setColor(color);
        g.drawString(s, x, baseline);
    }
}
