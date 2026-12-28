package uet.oop.bomberman.core;

import java.util.function.Predicate;

/**
 * The bomber. Always lined up with a row or a column, never off both, so it cannot get
 * caught on a corner. Pushing sideways between two lanes slides it into the open one.
 */
public final class Player {
    private static final int BASE_SPEED = 40;
    private static final int SPEED_STEP = 6;
    private static final int MAX_SPEED_UPS = 4;
    private static final int MAX_FLAMES = 6;
    private static final int MAX_BOMBS = 6;

    private int x;
    private int y;
    private Direction facing = Direction.RIGHT;
    private boolean moving;
    private int bombs = 1;
    private int flames = 1;
    private int speedUps;

    Player(Cell start) {
        placeAt(start);
    }

    void placeAt(Cell cell) {
        x = cell.x() * Game.UNITS;
        y = cell.y() * Game.UNITS;
        moving = false;
    }

    void take(Item item) {
        switch (item) {
            case BOMBS -> bombs = Math.min(bombs + 1, MAX_BOMBS);
            case FLAMES -> flames = Math.min(flames + 1, MAX_FLAMES);
            case SPEED -> speedUps = Math.min(speedUps + 1, MAX_SPEED_UPS);
            case PORTAL -> { }
        }
    }

    void stand() {
        moving = false;
    }

    void walk(Direction d, Predicate<Cell> open) {
        facing = d;
        int left = speed();
        while (left > 0) {
            int moved = advance(d, left, open);
            if (moved == 0) break;
            left -= moved;
        }
        moving = left < speed();
    }

    /** Moves in a straight line up to the next cell centre; returns the distance covered. */
    private int advance(Direction d, int distance, Predicate<Cell> open) {
        boolean horizontal = d.dx != 0;
        int sign = d.dx + d.dy;
        int across = horizontal ? y : x;
        int off = across % Game.UNITS;
        if (off != 0) return slideIntoLane(d, distance, open, off);

        int along = horizontal ? x : y;
        int past = along % Game.UNITS;
        if (past == 0 && !open.test(cell().step(d))) return 0;
        int toCentre = past == 0 ? Game.UNITS : sign > 0 ? Game.UNITS - past : past;
        int moved = Math.min(distance, toCentre);
        x += d.dx * moved;
        y += d.dy * moved;
        return moved;
    }

    private int slideIntoLane(Direction d, int distance, Predicate<Cell> open, int off) {
        Cell low = new Cell(x / Game.UNITS, y / Game.UNITS);
        Direction towardsHigh = d.dx != 0 ? Direction.DOWN : Direction.RIGHT;
        Cell high = low.step(towardsHigh);
        boolean lowIsNear = off * 2 < Game.UNITS;
        Cell near = lowIsNear ? low : high;
        Cell far = lowIsNear ? high : low;

        Cell lane;
        if (open.test(near.step(d))) lane = near;
        else if (open.test(far) && open.test(far.step(d))) lane = far;
        else return 0;

        Direction slide = lane.equals(high) ? towardsHigh : towardsHigh.opposite();
        int moved = Math.min(distance, lane.equals(high) ? Game.UNITS - off : off);
        x += slide.dx * moved;
        y += slide.dy * moved;
        return moved;
    }

    /** The cell the bomber covers most of. */
    public Cell cell() {
        return new Cell((x + Game.UNITS / 2) / Game.UNITS, (y + Game.UNITS / 2) / Game.UNITS);
    }

    public int x() { return x; }

    public int y() { return y; }

    public Direction facing() { return facing; }

    public boolean moving() { return moving; }

    public int bombs() { return bombs; }

    public int flames() { return flames; }

    public int speedUps() { return speedUps; }

    public int speed() { return BASE_SPEED + SPEED_STEP * speedUps; }
}
