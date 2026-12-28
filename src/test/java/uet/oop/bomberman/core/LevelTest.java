package uet.oop.bomberman.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LevelTest {
    @Test
    void bundledLevelsAreComplete() {
        assertEquals(5, Level.bundled().size());
        for (Level level : Level.bundled()) {
            assertEquals(1, level.items().values().stream().filter(i -> i == Item.PORTAL).count());
            assertTrue(level.items().size() > 1);
            Set<Cell> reachable = reachable(level);
            assertTrue(reachable.containsAll(level.items().keySet()));
            for (Level.Spawn s : level.spawns()) {
                assertTrue(reachable.contains(s.cell()));
                int distance = Math.abs(s.cell().x() - level.start().x()) + Math.abs(s.cell().y() - level.start().y());
                assertTrue(distance >= 5, "an enemy starts " + distance + " cells from the player");
            }
        }
    }

    /** Everything that is not behind solid wall. */
    private static Set<Cell> reachable(Level level) {
        Set<Cell> seen = new HashSet<>(List.of(level.start()));
        Queue<Cell> queue = new ArrayDeque<>(seen);
        while (!queue.isEmpty()) {
            Cell at = queue.remove();
            for (Direction d : Direction.values())
                if (level.tile(at.step(d)) != Tile.WALL && seen.add(at.step(d))) queue.add(at.step(d));
        }
        return seen;
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "###\n# #\n###", "####\n#p#\n####", "####\n#p \n####", "####\n#p?#\n####", "####\n#pp#\n####"})
    void brokenLevelsAreRefused(String text) {
        assertThrows(IllegalArgumentException.class, () -> Level.parse(text));
    }
}
