package uet.oop.bomberman.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class GameTest {
    private static final int MINUTE = 60 * Game.TICKS_PER_SECOND;

    private static Game start(String... levels) {
        Game game = new Game(List.of(levels).stream().map(Level::parse).toList(), 0, 1);
        until(game, () -> game.phase() == Game.Phase.PLAYING);
        return game;
    }

    private static void until(Game game, BooleanSupplier done) {
        for (int i = 0; i < MINUTE; i++) {
            if (done.getAsBoolean()) return;
            game.tick();
        }
        assertTrue(done.getAsBoolean(), "did not happen within a minute");
    }

    private static void run(Game game, int ticks) {
        for (int i = 0; i < ticks; i++) game.tick();
    }

    private static void walk(Game game, Direction d, int x, int y) {
        game.hold(d);
        until(game, () -> game.player().x() == x * Game.UNITS && game.player().y() == y * Game.UNITS
                || game.player().cell().equals(new Cell(x, y)) && !game.player().moving());
        game.hold(null);
    }

    private static void bomb(Game game) {
        game.placeBomb();
        game.tick();
        assertTrue(game.events().contains(Event.BOMB_PLACED));
    }

    // 2021: only walls stopped a flame, so a long one cut through any number of bricks.
    @Test
    void aBrickShieldsWhateverIsBehindIt() {
        Game row = start("""
                #########
                #p  ** 1#
                # #######
                # #######
                #########""");
        for (int i = 0; i < 5; i++) row.player().take(Item.FLAMES);
        walk(row, Direction.RIGHT, 2, 1);
        bomb(row);
        walk(row, Direction.LEFT, 1, 1);
        walk(row, Direction.DOWN, 1, 3);
        until(row, () -> !row.blasts().isEmpty());
        until(row, () -> row.blasts().isEmpty());
        run(row, 2);
        assertEquals(Tile.FLOOR, row.tile(new Cell(4, 1)));
        assertEquals(Tile.BRICK, row.tile(new Cell(5, 1)));
        assertEquals(1, row.enemiesLeft());
        assertEquals(3, row.lives());
    }

    // 2021: the player walked straight through bombs while enemies could not.
    @Test
    void aBombCanBeLeftButNotEntered() {
        Game game = start("""
                #######
                #p    #
                #######""");
        walk(game, Direction.RIGHT, 2, 1);
        bomb(game);
        walk(game, Direction.RIGHT, 4, 1);
        game.hold(Direction.LEFT);
        run(game, Game.TICKS_PER_SECOND);
        assertEquals(new Cell(3, 1), game.player().cell());
        assertEquals(0, game.player().x() % Game.UNITS);
    }

    // 2021: with a speed item the bomber sank a pixel into the wall and could no longer turn.
    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3, 4})
    void everySpeedStopsFlushAndTurnsCorners(int speedUps) {
        Game game = start("""
                ########
                #p     #
                ###### #
                #      #
                ########""");
        for (int i = 0; i < speedUps; i++) game.player().take(Item.SPEED);
        walk(game, Direction.RIGHT, 6, 1);
        run(game, 5);
        assertEquals(6 * Game.UNITS, game.player().x());
        walk(game, Direction.DOWN, 6, 3);
        walk(game, Direction.LEFT, 1, 3);
        assertEquals(new Cell(1, 3), game.player().cell());
    }

    @Test
    void pushingAgainstACornerSlidesIntoTheOpenLane() {
        Game game = start("""
                #####
                #p  #
                # # #
                #   #
                #####""");
        game.hold(Direction.RIGHT);
        run(game, 20);  // most of the way to the next column, above a wall
        game.hold(Direction.DOWN);
        until(game, () -> game.player().cell().y() == 3);
        assertTrue(game.player().cell().x() == 1 || game.player().cell().x() == 3);
    }

    // 2021: a bomb item running out while bombs were ticking left the player with extra bombs for good.
    @Test
    void neverMoreBombsThanThePlayerHas() {
        Game game = start("""
                #########
                #p      #
                #########""");
        game.hold(Direction.RIGHT);
        for (int i = 0; i < 100; i++) {
            game.placeBomb();
            game.tick();
            assertEquals(1, game.bombs().size());
        }
        game.player().take(Item.BOMBS);
        for (int i = 0; i < 100; i++) {
            game.placeBomb();
            game.tick();
        }
        assertEquals(2, game.bombs().size());
    }

    // 2021: the blast radius survived death and restarts.
    @Test
    void deathCostsALifeOnceAndAllPowerUps() {
        Game game = start("""
                #######
                #p    #
                #######""");
        for (Item item : List.of(Item.FLAMES, Item.BOMBS, Item.SPEED)) game.player().take(item);
        bomb(game);
        until(game, () -> game.phase() == Game.Phase.DYING);
        assertEquals(2, game.lives());
        until(game, () -> game.phase() == Game.Phase.PLAYING);
        assertEquals(2, game.lives());
        assertEquals(1, game.player().flames());
        assertEquals(1, game.player().bombs());
        assertEquals(0, game.player().speedUps());
        for (int life = 2; life > 0; life--) {
            until(game, () -> game.phase() == Game.Phase.PLAYING);
            bomb(game);
            until(game, () -> game.phase() == Game.Phase.DYING);
        }
        until(game, () -> game.phase() == Game.Phase.GAME_OVER);
        assertEquals(0, game.lives());
    }

    @Test
    void bombsSetEachOtherOff() {
        Game game = start("""
                #########
                #p      #
                # #######
                # #######
                #########""");
        game.player().take(Item.BOMBS);
        game.player().take(Item.FLAMES);
        walk(game, Direction.RIGHT, 4, 1);
        bomb(game);
        walk(game, Direction.LEFT, 2, 1);
        run(game, 60);
        bomb(game);
        int younger = game.bombs().getLast().fuse();
        walk(game, Direction.LEFT, 1, 1);
        walk(game, Direction.DOWN, 1, 3);
        until(game, () -> game.events().contains(Event.EXPLOSION));
        int first = game.phaseTicks();
        until(game, () -> game.bombs().isEmpty());
        assertTrue(game.phaseTicks() - first < 20, "the second bomb still had " + younger + " ticks");
        assertEquals(3, game.lives());
    }

    private static final String TINY = """
            #######
            #p  x #
            # #####
            # #####
            #######""";

    private static void clearTiny(Game game) {
        walk(game, Direction.RIGHT, 3, 1);
        bomb(game);
        walk(game, Direction.LEFT, 1, 1);
        walk(game, Direction.DOWN, 1, 3);
        until(game, () -> game.visibleItem(new Cell(4, 1)) == Item.PORTAL);
        until(game, () -> game.blasts().isEmpty());
        walk(game, Direction.UP, 1, 1);
        game.hold(Direction.RIGHT);
        until(game, () -> game.phase() == Game.Phase.LEVEL_CLEARED);
        game.hold(null);
    }

    // 2021: the score went back to zero on every new level, and after the last one the game crashed.
    @Test
    void theScoreIsKeptAndTheLastLevelEndsInVictory() {
        String withEnemy = """
                ########
                #p x 1 #
                # ######
                # ######
                ########""";
        Game game = start(TINY, withEnemy, TINY);
        clearTiny(game);
        until(game, () -> game.levelNumber() == 2 && game.phase() == Game.Phase.PLAYING);

        walk(game, Direction.RIGHT, 2, 1);
        bomb(game);
        walk(game, Direction.LEFT, 1, 1);
        walk(game, Direction.DOWN, 1, 3);
        until(game, () -> game.visibleItem(new Cell(3, 1)) == Item.PORTAL);
        assertFalse(game.portalIsOpen());
        Bot bot = new Bot(game);
        until(game, () -> {
            bot.act();
            return game.phase() == Game.Phase.LEVEL_CLEARED;
        });
        assertEquals(Enemy.Kind.BALLOOM.score, game.score());
        until(game, () -> game.levelNumber() == 3 && game.phase() == Game.Phase.PLAYING);
        assertEquals(Enemy.Kind.BALLOOM.score, game.score());
        clearTiny(game);
        until(game, () -> game.phase() == Game.Phase.VICTORY);
        run(game, MINUTE);
        assertEquals(Game.Phase.VICTORY, game.phase());
    }

    // 2021: Oneal went for the player in a straight line and got stuck behind the first wall.
    @Test
    void onealFindsTheWayAroundAWall() {
        Level level = Level.parse("""
                #########
                #p#2    #
                #    ## #
                ## #    #
                ##   ## #
                #########""");
        int ticks = 0;
        for (int seed = 0; seed < 50; seed++) {
            Game game = new Game(List.of(level), 0, seed);
            until(game, () -> game.phase() == Game.Phase.PLAYING);
            while (game.phase() == Game.Phase.PLAYING) {
                game.tick();
                ticks++;
            }
        }
        double seconds = (double) ticks / 50 / Game.TICKS_PER_SECOND;
        assertTrue(seconds < 4, "took " + seconds + " s for four steps");
    }

    @Test
    void onlyKondoriaWalksThroughBricks() {
        String level = """
                #########
                #p ** %s #
                #########""";
        Game blocked = start(level.formatted("2"));
        run(blocked, MINUTE);
        assertEquals(3, blocked.lives());
        Game kondoria = start(level.formatted("5"));
        until(kondoria, () -> kondoria.phase() == Game.Phase.DYING);
    }

    @Test
    void theHiddenItemShowsOnlyOnceTheBrickIsGone() {
        Game game = start(TINY);
        assertNull(game.visibleItem(new Cell(4, 1)));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3, 4})
    void randomInputNeverBreaksTheRules(int level) {
        for (int seed = 0; seed < 8; seed++) {
            Random input = new Random(seed);
            Game game = new Game(Level.bundled(), level, seed);
            Direction held = null;
            long score = 0;
            for (int i = 0; i < MINUTE && game.phase() != Game.Phase.GAME_OVER; i++) {
                if (i % 20 == 0) held = input.nextInt(9) == 0 ? null : Direction.values()[input.nextInt(4)];
                if (input.nextInt(90) == 0) game.placeBomb();
                game.hold(held);
                game.tick();
                Player p = game.player();
                assertTrue(p.x() % Game.UNITS == 0 || p.y() % Game.UNITS == 0, "off both lanes");
                assertEquals(Tile.FLOOR, game.tile(p.cell()));
                assertTrue(game.bombs().size() <= p.bombs());
                assertTrue(game.score() >= score);
                score = game.score();
                for (Enemy e : game.enemies()) {
                    Tile under = game.tile(e.cell());
                    assertTrue(under == Tile.FLOOR || under == Tile.BRICK && e.kind().walksThroughBricks);
                }
            }
        }
    }

    @Test
    void theSameSeedGivesTheSameGame() {
        Game a = new Game(Level.bundled(), 0, 7);
        Game b = new Game(Level.bundled(), 0, 7);
        Bot left = new Bot(a);
        Bot right = new Bot(b);
        for (int i = 0; i < MINUTE; i++) {
            left.act();
            right.act();
            a.tick();
            b.tick();
        }
        assertEquals(a.score(), b.score());
        assertEquals(a.player().cell(), b.player().cell());
        assertEquals(a.enemies().stream().map(Enemy::cell).toList(), b.enemies().stream().map(Enemy::cell).toList());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3, 4})
    void everyLevelCanBeWon(int level) {
        for (int seed = 0; seed < 20; seed++) {
            Game game = new Game(Level.bundled(), level, seed);
            for (int i = 0; i < level; i++) {  // about what the levels before it hand out
                game.player().take(Item.FLAMES);
                game.player().take(Item.SPEED);
            }
            Bot bot = new Bot(game);
            for (int i = 0; i < 8 * MINUTE && game.phase() != Game.Phase.GAME_OVER; i++) {
                bot.act();
                game.tick();
                if (game.events().contains(Event.LEVEL_CLEARED)) return;
            }
        }
        throw new AssertionError("the bot never cleared level " + (level + 1));
    }
}
