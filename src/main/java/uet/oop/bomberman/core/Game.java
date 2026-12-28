package uet.oop.bomberman.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Random;

/**
 * The rules. Runs on fixed ticks and integer positions and knows nothing about screens or
 * sound, so a seed and the inputs fully determine a game.
 */
public final class Game {
    public static final int TICKS_PER_SECOND = 120;
    /** Units per tile. A speed of 10 units per tick is one tile per second. */
    public static final int UNITS = 1200;

    public static final int BLAST_TICKS = seconds(0.5);
    public static final int DYING_TICKS = seconds(1.5);
    public static final int CORPSE_TICKS = seconds(0.9);
    static final int FUSE_TICKS = seconds(2.2);
    private static final int CHAIN_TICKS = seconds(0.07);
    private static final int READY_TICKS = seconds(1.5);
    private static final int LEVEL_CLEARED_TICKS = seconds(2);
    /** How close two centres have to be, on both axes, to count as touching. */
    private static final int TOUCH = UNITS * 65 / 100;

    /** Percentage of crossings where a chasing enemy really goes for the player. */
    private static final int ATTENTION = 75;

    public enum Phase { READY, PLAYING, DYING, LEVEL_CLEARED, GAME_OVER, VICTORY }

    private final List<Level> levels;
    private final Random random;
    private int levelIndex;
    private Phase phase;
    private int phaseTicks;
    private long score;
    private int lives = 3;

    private Tile[][] tiles;
    private final Map<Cell, Item> items = new HashMap<>();
    private final Map<Cell, Integer> burning = new HashMap<>();
    private final List<Bomb> bombs = new ArrayList<>();
    private final List<Blast> blasts = new ArrayList<>();
    private final List<Enemy> enemies = new ArrayList<>();
    private Player player;

    private Direction held;
    private boolean bombRequested;
    private final List<Event> events = new ArrayList<>();

    public Game(List<Level> levels, int firstLevel, long seed) {
        this.levels = List.copyOf(levels);
        this.random = new Random(seed);
        this.levelIndex = firstLevel;
        this.player = new Player(level().start());
        startLevel();
    }

    private static int seconds(double s) {
        return (int) (s * TICKS_PER_SECOND);
    }

    // Input

    /** The direction being held, or null. Stays in effect until the next call. */
    public void hold(Direction direction) {
        held = direction;
    }

    public void placeBomb() {
        bombRequested = true;
    }

    // Simulation

    public void tick() {
        events.clear();
        phaseTicks++;
        switch (phase) {
            case READY -> {
                if (phaseTicks >= READY_TICKS) enter(Phase.PLAYING);
            }
            case PLAYING -> play();
            case DYING -> {
                burn();
                if (phaseTicks >= DYING_TICKS) afterDeath();
            }
            case LEVEL_CLEARED -> {
                if (phaseTicks >= LEVEL_CLEARED_TICKS) nextLevel();
            }
            case GAME_OVER, VICTORY -> { }
        }
        bombRequested = false;
    }

    private void enter(Phase next) {
        phase = next;
        phaseTicks = 0;
    }

    private void startLevel() {
        Level level = level();
        tiles = new Tile[level.height()][level.width()];
        for (int y = 0; y < level.height(); y++)
            for (int x = 0; x < level.width(); x++) tiles[y][x] = level.tile(new Cell(x, y));
        items.clear();
        items.putAll(level.items());
        burning.clear();
        bombs.clear();
        blasts.clear();
        enemies.clear();
        for (Level.Spawn s : level.spawns()) enemies.add(new Enemy(s.kind(), s.cell()));
        player.placeAt(level.start());
        enter(Phase.READY);
    }

    private void afterDeath() {
        if (lives == 0) {
            events.add(Event.GAME_OVER);
            enter(Phase.GAME_OVER);
            return;
        }
        player = new Player(level().start());  // power-ups are lost
        startLevel();
    }

    private void nextLevel() {
        if (levelIndex + 1 == levels.size()) {
            events.add(Event.VICTORY);
            enter(Phase.VICTORY);
            return;
        }
        levelIndex++;
        startLevel();
    }

    private void play() {
        if (held == null) player.stand();
        else player.walk(held, this::openToPlayer);
        if (bombRequested) dropBomb();
        pickUp();
        burn();
        moveEnemies();
        if (playerIsHit()) {
            lives--;
            events.add(Event.PLAYER_DIED);
            enter(Phase.DYING);
        } else if (portalIsOpen() && items.get(player.cell()) == Item.PORTAL && tile(player.cell()) == Tile.FLOOR) {
            events.add(Event.LEVEL_CLEARED);
            enter(Phase.LEVEL_CLEARED);
        }
    }

    private void dropBomb() {
        Cell here = player.cell();
        if (bombs.size() >= player.bombs() || bombAt(here)) return;
        bombs.add(new Bomb(here, player.flames(), FUSE_TICKS));
        events.add(Event.BOMB_PLACED);
    }

    private void pickUp() {
        Cell here = player.cell();
        Item item = items.get(here);
        if (item == null || item == Item.PORTAL || tile(here) != Tile.FLOOR) return;
        items.remove(here);
        player.take(item);
        events.add(Event.ITEM_TAKEN);
    }

    /** Fuses, flames and burning bricks. */
    private void burn() {
        blasts.removeIf(blast -> ++blast.ticks >= BLAST_TICKS);
        burning.replaceAll((cell, ticks) -> ticks + 1);
        burning.entrySet().removeIf(brick -> {
            if (brick.getValue() < BLAST_TICKS) return false;
            tiles[brick.getKey().y()][brick.getKey().x()] = Tile.FLOOR;
            return true;
        });

        for (Bomb bomb : bombs) bomb.fuse--;
        for (Bomb bomb : List.copyOf(bombs)) {
            if (bomb.fuse > 0) continue;
            bombs.remove(bomb);
            explode(bomb);
        }

        for (Enemy enemy : enemies) {
            boolean insideBurningBrick = burning.containsKey(enemy.cell());
            if (!enemy.alive() || !insideBurningBrick && !inFlames(enemy.x(), enemy.y())) continue;
            enemy.deadTicks = 0;
            score += enemy.kind().score;
            events.add(Event.ENEMY_DIED);
        }
    }

    private void explode(Bomb bomb) {
        Map<Cell, Blast.Part> parts = new HashMap<>();
        parts.put(bomb.cell(), Blast.Part.CENTER);
        for (Direction d : Direction.values()) {
            Cell at = bomb.cell();
            for (int i = 1; i <= bomb.range(); i++) {
                at = at.step(d);
                if (tile(at) == Tile.WALL) break;
                if (tile(at) == Tile.BRICK) {  // takes the hit and shields whatever is behind it
                    burning.putIfAbsent(at, 0);
                    break;
                }
                parts.put(at, partOf(d, i == bomb.range()));
                for (Bomb other : bombs)
                    if (other.cell().equals(at)) other.fuse = Math.min(other.fuse, CHAIN_TICKS);
            }
        }
        blasts.add(new Blast(parts));
        events.add(Event.EXPLOSION);
    }

    private static Blast.Part partOf(Direction d, boolean end) {
        if (!end) return d.dx != 0 ? Blast.Part.HORIZONTAL : Blast.Part.VERTICAL;
        return switch (d) {
            case UP -> Blast.Part.UP_END;
            case LEFT -> Blast.Part.LEFT_END;
            case DOWN -> Blast.Part.DOWN_END;
            case RIGHT -> Blast.Part.RIGHT_END;
        };
    }

    private boolean inFlames(int x, int y) {
        for (Blast blast : blasts)
            for (Cell cell : blast.parts().keySet())
                if (touching(x, y, cell.x() * UNITS, cell.y() * UNITS)) return true;
        return false;
    }

    private boolean playerIsHit() {
        if (inFlames(player.x(), player.y())) return true;
        for (Enemy enemy : enemies)
            if (enemy.alive() && touching(player.x(), player.y(), enemy.x(), enemy.y())) return true;
        return false;
    }

    private static boolean touching(int ax, int ay, int bx, int by) {
        return Math.abs(ax - bx) < TOUCH && Math.abs(ay - by) < TOUCH;
    }

    // Enemies

    private void moveEnemies() {
        enemies.removeIf(enemy -> !enemy.alive() && ++enemy.deadTicks >= CORPSE_TICKS);
        Map<Boolean, int[][]> distances = new HashMap<>();  // worked out at most once per tick
        for (Enemy enemy : enemies) {
            if (!enemy.alive()) continue;
            if (enemy.progress > 0 && !openTo(enemy, enemy.cell.step(enemy.heading)))
                enemy.turnBack();  // a bomb was dropped in its way
            if (enemy.progress == 0) enemy.heading = choose(enemy, distances);
            if (enemy.heading == null) continue;

            enemy.progress += enemy.kind().speed;
            if (enemy.progress < UNITS) continue;
            enemy.cell = enemy.cell.step(enemy.heading);
            enemy.progress -= UNITS;
            enemy.heading = choose(enemy, distances);
            if (enemy.heading == null) enemy.progress = 0;
        }
    }

    private Direction choose(Enemy enemy, Map<Boolean, int[][]> distances) {
        List<Direction> options = new ArrayList<>();
        for (Direction d : Direction.values()) if (openTo(enemy, enemy.cell.step(d))) options.add(d);
        if (options.isEmpty()) return null;

        if (enemy.kind().sight > 0 && random.nextInt(100) < ATTENTION) {
            int[][] steps = distances.computeIfAbsent(enemy.kind().walksThroughBricks, this::stepsToPlayer);
            if (steps[enemy.cell.y()][enemy.cell.x()] <= enemy.kind().sight) {
                Collections.shuffle(options, random);  // equally short ways are equally likely
                return Collections.min(options, (a, b) -> {
                    Cell l = enemy.cell.step(a);
                    Cell r = enemy.cell.step(b);
                    return Integer.compare(steps[l.y()][l.x()], steps[r.y()][r.x()]);
                });
            }
        }
        if (enemy.heading != null && options.size() > 1) options.remove(enemy.heading.opposite());
        return options.get(random.nextInt(options.size()));
    }

    private int[][] stepsToPlayer(boolean throughBricks) {
        int[][] steps = new int[tiles.length][tiles[0].length];
        for (int[] row : steps) Arrays.fill(row, Integer.MAX_VALUE);
        Queue<Cell> queue = new ArrayDeque<>();
        Cell from = player.cell();
        steps[from.y()][from.x()] = 0;
        queue.add(from);
        while (!queue.isEmpty()) {
            Cell at = queue.remove();
            for (Direction d : Direction.values()) {
                Cell next = at.step(d);
                if (steps[next.y()][next.x()] != Integer.MAX_VALUE || !open(next, throughBricks)) continue;
                steps[next.y()][next.x()] = steps[at.y()][at.x()] + 1;
                queue.add(next);
            }
        }
        return steps;
    }

    private boolean openTo(Enemy enemy, Cell cell) {
        return open(cell, enemy.kind().walksThroughBricks);
    }

    private boolean openToPlayer(Cell cell) {
        return open(cell, false);
    }

    private boolean open(Cell cell, boolean throughBricks) {
        Tile tile = tile(cell);
        return (tile == Tile.FLOOR || tile == Tile.BRICK && throughBricks) && !bombAt(cell);
    }

    private boolean bombAt(Cell cell) {
        for (Bomb bomb : bombs) if (bomb.cell().equals(cell)) return true;
        return false;
    }

    // What the app gets to see

    public Level level() { return levels.get(levelIndex); }

    public int levelNumber() { return levelIndex + 1; }

    public Tile tile(Cell cell) { return tiles[cell.y()][cell.x()]; }

    /** How long the brick has been burning, or -1. */
    public int burningTicks(Cell cell) { return burning.getOrDefault(cell, -1); }

    /** The item lying in the open here, or null. */
    public Item visibleItem(Cell cell) { return tile(cell) == Tile.FLOOR ? items.get(cell) : null; }

    public boolean portalIsOpen() { return enemiesLeft() == 0; }

    public int enemiesLeft() { return (int) enemies.stream().filter(Enemy::alive).count(); }

    public Player player() { return player; }

    public List<Enemy> enemies() { return Collections.unmodifiableList(enemies); }

    public List<Bomb> bombs() { return Collections.unmodifiableList(bombs); }

    public List<Blast> blasts() { return Collections.unmodifiableList(blasts); }

    public List<Event> events() { return Collections.unmodifiableList(events); }

    public Phase phase() { return phase; }

    public int phaseTicks() { return phaseTicks; }

    public long score() { return score; }

    public int lives() { return lives; }
}
