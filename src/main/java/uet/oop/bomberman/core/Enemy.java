package uet.oop.bomberman.core;

/** Walks from cell centre to cell centre; {@link Game} decides where to. */
public final class Enemy {
    /** In the order of the digits used in level files. Speed is ten times the tiles per second. */
    public enum Kind {
        BALLOOM(15, 100, 0, false),   // drifts around
        ONEAL(18, 200, 5, false),     // comes after you when close
        DOLL(26, 400, 0, false),      // drifts, but fast
        MINVO(24, 800, 8, false),     // faster, and sees further
        KONDORIA(12, 1000, 8, true); // slow, but bricks do not stop it

        public final int speed;
        public final int score;
        final int sight;  // steps from which it chases the player; 0 means never
        final boolean walksThroughBricks;

        Kind(int speed, int score, int sight, boolean walksThroughBricks) {
            this.speed = speed;
            this.score = score;
            this.sight = sight;
            this.walksThroughBricks = walksThroughBricks;
        }
    }

    private final Kind kind;
    Cell cell;
    Direction heading;  // null while boxed in
    int progress;       // units already walked from cell towards heading
    int deadTicks = -1;

    Enemy(Kind kind, Cell cell) {
        this.kind = kind;
        this.cell = cell;
    }

    void turnBack() {
        cell = cell.step(heading);
        heading = heading.opposite();
        progress = Game.UNITS - progress;
    }

    public Kind kind() { return kind; }

    public Cell cell() { return cell; }

    public Direction heading() { return heading; }

    public boolean alive() { return deadTicks < 0; }

    public int deadTicks() { return deadTicks; }

    public int x() { return cell.x() * Game.UNITS + (heading == null ? 0 : heading.dx * progress); }

    public int y() { return cell.y() * Game.UNITS + (heading == null ? 0 : heading.dy * progress); }
}
