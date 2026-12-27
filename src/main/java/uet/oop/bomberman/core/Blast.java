package uet.oop.bomberman.core;

import java.util.Map;

/** The cells one explosion covers, and which piece of flame to draw in each. */
public final class Blast {
    public enum Part { CENTER, HORIZONTAL, VERTICAL, UP_END, LEFT_END, DOWN_END, RIGHT_END }

    private final Map<Cell, Part> parts;
    int ticks;

    Blast(Map<Cell, Part> parts) {
        this.parts = Map.copyOf(parts);
    }

    public Map<Cell, Part> parts() { return parts; }

    public int ticks() { return ticks; }
}
