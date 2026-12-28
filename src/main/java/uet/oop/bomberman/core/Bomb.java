package uet.oop.bomberman.core;

public final class Bomb {
    private final Cell cell;
    private final int range;
    int fuse;

    Bomb(Cell cell, int range, int fuse) {
        this.cell = cell;
        this.range = range;
        this.fuse = fuse;
    }

    public Cell cell() { return cell; }

    public int range() { return range; }

    public int fuse() { return fuse; }
}
