package uet.oop.bomberman.core;

public record Cell(int x, int y) {
    public Cell step(Direction d) {
        return new Cell(x + d.dx, y + d.dy);
    }
}
