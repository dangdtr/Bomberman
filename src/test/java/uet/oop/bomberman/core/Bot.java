package uet.oop.bomberman.core;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.function.Predicate;

/** Plays by the public view of the game: bombs what it can reach, runs, and heads for the portal. */
final class Bot {
    private final Game game;
    private Direction going;

    Bot(Game game) {
        this.game = game;
    }

    void act() {
        // Think at cell centres only: half a step is not yet out of the flames.
        if (going != null && game.player().moving() && offCentre() > game.player().speed()) return;
        going = decide();
        game.hold(going);
    }

    private int offCentre() {
        Cell here = game.player().cell();
        return Math.abs(game.player().x() - here.x() * Game.UNITS) + Math.abs(game.player().y() - here.y() * Game.UNITS);
    }

    private Direction decide() {
        Cell here = game.player().cell();
        Set<Cell> danger = danger();
        Predicate<Cell> safe = c -> !danger.contains(c);
        boolean mayBomb = game.bombs().isEmpty() && game.blasts().isEmpty() && canEscape(here);
        if (mayBomb && (worthBombing(here) || enemyWithin(here, 3))) {  // a bomb also bars the way
            game.placeBomb();
            return null;
        }
        if (danger.contains(here) || enemyWithin(here, 3)) return flee(here);
        Direction next = firstStep(here, this::worthVisiting, safe);
        if (next == null && game.bombs().isEmpty())
            next = firstStep(here, c -> worthBombing(c) && canEscape(c), safe);
        if (next == null && game.bombs().isEmpty()) next = firstStep(here, c -> enemyWithin(c, 3), safe);
        return next;
    }

    /** Out of the flames first, then as far from the enemies and dead ends as possible. */
    private Direction flee(Cell here) {
        Set<Cell> burning = new HashSet<>();
        for (Bomb b : game.bombs()) burning.addAll(reach(b.cell(), b.range(), false));
        for (Blast b : game.blasts()) burning.addAll(b.parts().keySet());
        Map<Cell, Integer> enemies = new HashMap<>();
        for (Enemy e : game.enemies())
            if (e.alive()) steps(e.cell(), 8).forEach((cell, steps) -> enemies.merge(cell, steps, Math::min));

        Map<Cell, Integer> mine = new HashMap<>(Map.of(here, 0));
        Map<Cell, Direction> first = new HashMap<>();
        Queue<Cell> queue = new ArrayDeque<>(List.of(here));
        Cell best = null;
        double bestValue = Double.NEGATIVE_INFINITY;
        while (!queue.isEmpty()) {
            Cell at = queue.remove();
            int walked = mine.get(at);
            int exits = 0;
            for (Direction d : Direction.values()) {
                Cell next = at.step(d);
                if (!open(next)) continue;
                exits++;
                boolean caught = enemies.getOrDefault(next, 9) <= Math.max(1, (walked + 1) * 2 / 3);
                if (caught || inFlames(next) || walked >= 9 || mine.putIfAbsent(next, walked + 1) != null) continue;
                first.put(next, at.equals(here) ? d : first.get(at));
                queue.add(next);
            }
            double value = 2.0 * enemies.getOrDefault(at, 9) - walked + 1.5 * Math.min(exits, 3)
                    - (burning.contains(at) ? 100 : 0);
            if (value > bestValue) {
                bestValue = value;
                best = at;
            }
        }
        return first.get(best);
    }

    private boolean inFlames(Cell c) {
        return game.blasts().stream().anyMatch(b -> b.parts().containsKey(c));
    }

    private boolean worthVisiting(Cell c) {
        Item item = game.visibleItem(c);
        return item != null && (item != Item.PORTAL || game.portalIsOpen());
    }

    private boolean worthBombing(Cell c) {
        for (Cell hit : reach(c, game.player().flames(), true)) {
            if (game.tile(hit) == Tile.BRICK && game.burningTicks(hit) < 0) return true;
            for (Enemy e : game.enemies()) if (e.alive() && e.cell().equals(hit)) return true;
        }
        return false;
    }

    private boolean canEscape(Cell bomb) {
        Set<Cell> flames = reach(bomb, game.player().flames(), false);
        return firstStep(bomb, c -> !flames.contains(c) && !enemyWithin(c, 2), c -> !nearEnemy(c, 1)) != null;
    }

    private Set<Cell> danger() {
        Set<Cell> danger = new HashSet<>();
        for (Bomb b : game.bombs()) danger.addAll(reach(b.cell(), b.range(), false));
        for (Blast b : game.blasts()) danger.addAll(b.parts().keySet());
        for (Enemy e : game.enemies()) {
            if (!e.alive()) continue;
            danger.addAll(steps(e.cell(), 2).keySet());
        }
        return danger;
    }

    private boolean nearEnemy(Cell c, int distance) {
        for (Enemy e : game.enemies())
            if (e.alive() && Math.abs(e.cell().x() - c.x()) + Math.abs(e.cell().y() - c.y()) <= distance) return true;
        return false;
    }

    private Set<Cell> reach(Cell from, int range, boolean withBricks) {
        Set<Cell> cells = new HashSet<>(List.of(from));
        for (Direction d : Direction.values()) {
            Cell at = from;
            for (int i = 0; i < range; i++) {
                at = at.step(d);
                if (game.tile(at) == Tile.WALL) break;
                if (game.tile(at) == Tile.BRICK) {
                    if (withBricks) cells.add(at);
                    break;
                }
                cells.add(at);
            }
        }
        return cells;
    }

    private boolean open(Cell c) {
        return game.tile(c) == Tile.FLOOR && game.bombs().stream().noneMatch(b -> b.cell().equals(c));
    }

    private boolean enemyWithin(Cell c, int distance) {
        Set<Cell> near = steps(c, distance).keySet();
        return game.enemies().stream().anyMatch(e -> e.alive() && near.contains(e.cell()));
    }

    private Map<Cell, Integer> steps(Cell from, int limit) {
        Map<Cell, Integer> steps = new HashMap<>(Map.of(from, 0));
        Queue<Cell> queue = new ArrayDeque<>(List.of(from));
        while (!queue.isEmpty()) {
            Cell at = queue.remove();
            for (Direction d : Direction.values()) {
                Cell next = at.step(d);
                if (steps.get(at) < limit && open(next) && steps.putIfAbsent(next, steps.get(at) + 1) == null)
                    queue.add(next);
            }
        }
        return steps;
    }

    private Direction firstStep(Cell from, Predicate<Cell> goal, Predicate<Cell> allowed) {
        Map<Cell, Direction> first = new HashMap<>();
        Queue<Cell> queue = new ArrayDeque<>(List.of(from));
        Set<Cell> seen = new HashSet<>(List.of(from));
        while (!queue.isEmpty()) {
            Cell at = queue.remove();
            if (!at.equals(from) && goal.test(at)) return first.get(at);
            for (Direction d : Direction.values()) {
                Cell next = at.step(d);
                if (!open(next) || !allowed.test(next) || !seen.add(next)) continue;
                first.put(next, at.equals(from) ? d : first.get(at));
                queue.add(next);
            }
        }
        return null;
    }
}
