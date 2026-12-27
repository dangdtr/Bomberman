package uet.oop.bomberman.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * An immutable level, drawn in text:
 * <pre>
 *   #  wall      *  brick     p  player    1-5  enemies, see {@link Enemy.Kind}
 *   b f s x  a brick hiding a bomb, flame or speed item, or the portal
 * </pre>
 */
public final class Level {
    public record Spawn(Enemy.Kind kind, Cell cell) {}

    private static final int BUNDLED = 5;

    private final Tile[][] tiles;
    private final Map<Cell, Item> items = new HashMap<>();
    private final List<Spawn> spawns = new ArrayList<>();
    private Cell start;

    private Level(List<String> rows) {
        if (rows.isEmpty()) throw new IllegalArgumentException("empty level");
        int width = rows.getFirst().length();
        tiles = new Tile[rows.size()][width];
        for (int y = 0; y < rows.size(); y++) {
            String row = rows.get(y);
            if (row.length() != width) throw new IllegalArgumentException("row " + y + " has the wrong width");
            for (int x = 0; x < width; x++) {
                Cell cell = new Cell(x, y);
                tiles[y][x] = read(row.charAt(x), cell);
                boolean edge = x == 0 || y == 0 || x == width - 1 || y == rows.size() - 1;
                if (edge && tiles[y][x] != Tile.WALL) throw new IllegalArgumentException("no wall at " + cell);
            }
        }
        if (start == null) throw new IllegalArgumentException("no player");
    }

    private Tile read(char c, Cell cell) {
        return switch (c) {
            case '#' -> Tile.WALL;
            case '*' -> Tile.BRICK;
            case 'b' -> hide(Item.BOMBS, cell);
            case 'f' -> hide(Item.FLAMES, cell);
            case 's' -> hide(Item.SPEED, cell);
            case 'x' -> hide(Item.PORTAL, cell);
            case 'p' -> {
                if (start != null) throw new IllegalArgumentException("two players");
                start = cell;
                yield Tile.FLOOR;
            }
            case '1', '2', '3', '4', '5' -> {
                spawns.add(new Spawn(Enemy.Kind.values()[c - '1'], cell));
                yield Tile.FLOOR;
            }
            case ' ' -> Tile.FLOOR;
            default -> throw new IllegalArgumentException("unknown character '" + c + "' at " + cell);
        };
    }

    private Tile hide(Item item, Cell cell) {
        items.put(cell, item);
        return Tile.BRICK;
    }

    public static Level parse(String text) {
        return new Level(text.lines().filter(row -> !row.isBlank()).toList());
    }

    /** The levels that ship with the game, in playing order. */
    public static List<Level> bundled() {
        List<Level> levels = new ArrayList<>();
        for (int i = 1; i <= BUNDLED; i++) {
            String path = "/levels/level" + i + ".txt";
            try (InputStream in = Level.class.getResourceAsStream(path)) {
                if (in == null) throw new IllegalStateException("missing " + path);
                levels.add(parse(new String(in.readAllBytes(), StandardCharsets.UTF_8)));
            } catch (IOException e) {
                throw new UncheckedIOException(path, e);
            }
        }
        return List.copyOf(levels);
    }

    public int width() { return tiles[0].length; }

    public int height() { return tiles.length; }

    public Tile tile(Cell c) { return tiles[c.y()][c.x()]; }

    public Cell start() { return start; }

    public Map<Cell, Item> items() { return Map.copyOf(items); }

    public List<Spawn> spawns() { return List.copyOf(spawns); }
}
