package uet.oop.bomberman.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import uet.oop.bomberman.core.Game;
import uet.oop.bomberman.core.HighScores;

/** Drives the real panel without a window. */
class GamePanelTest {
    @TempDir
    Path directory;

    private final Sounds sounds = new Sounds();
    private final AtomicBoolean quit = new AtomicBoolean();
    private GamePanel panel;

    @BeforeEach
    void open() throws IOException {
        sounds.toggleMute();
        panel = new GamePanel(new HighScores(directory.resolve("scores.txt")), sounds, () -> quit.set(true));
        panel.setSize(Renderer.WIDTH, Renderer.HEIGHT);
    }

    @AfterEach
    void close() {
        sounds.close();
    }

    private void seconds(double s) {
        for (int i = 0; i < s * 100; i++) panel.advance(10_000_000);
    }

    private void tap(int key) {
        panel.press(key);
        panel.release(key);
    }

    private BufferedImage paint() {
        BufferedImage image = new BufferedImage(panel.getWidth(), panel.getHeight(), BufferedImage.TYPE_INT_RGB);
        panel.paintComponent(image.createGraphics());
        return image;
    }

    // 2021: letting go of any key, the bomb key included, stopped the player.
    @Test
    void droppingABombDoesNotStopTheRun() {
        tap(KeyEvent.VK_ENTER);
        seconds(1.6);
        panel.press(KeyEvent.VK_RIGHT);
        seconds(0.1);
        tap(KeyEvent.VK_SPACE);
        seconds(0.2);
        assertEquals(1, panel.game().bombs().size());
        assertTrue(panel.game().player().moving());
        panel.press(KeyEvent.VK_DOWN);
        panel.release(KeyEvent.VK_DOWN);
        seconds(0.1);
        assertTrue(panel.game().player().moving());
        panel.release(KeyEvent.VK_RIGHT);
        seconds(0.1);
        assertFalse(panel.game().player().moving());
    }

    // 2021: a key held while pausing stayed down, and the player walked off alone afterwards.
    @Test
    void pausingForgetsHeldKeysAndStopsTime() {
        tap(KeyEvent.VK_ENTER);
        seconds(1.6);
        panel.press(KeyEvent.VK_RIGHT);
        panel.pause();
        assertEquals(Screen.PAUSED, panel.screen());
        int ticks = panel.game().phaseTicks();
        seconds(1);
        assertEquals(ticks, panel.game().phaseTicks());
        tap(KeyEvent.VK_ESCAPE);
        assertEquals(Screen.PLAYING, panel.screen());
        seconds(0.1);
        assertFalse(panel.game().player().moving());
    }

    // 2021: one step per screen refresh, so a 144 Hz display ran the game more than twice as fast.
    @Test
    void theFrameRateDoesNotChangeTheSpeed() {
        tap(KeyEvent.VK_ENTER);
        for (int i = 0; i < 60; i++) panel.advance(1_000_000_000 / 60);
        int at60 = panel.game().phaseTicks();
        tap(KeyEvent.VK_ESCAPE);
        tap(KeyEvent.VK_R);
        for (int i = 0; i < 144; i++) panel.advance(1_000_000_000 / 144);
        assertEquals(at60, panel.game().phaseTicks(), 1);
        assertEquals(Game.TICKS_PER_SECOND, at60, 1);
    }

    @Test
    void everyScreenPaints() {
        BufferedImage menu = paint();
        for (int i = 0; i < 4; i++) tap(KeyEvent.VK_DOWN);
        tap(KeyEvent.VK_ENTER);
        assertTrue(quit.get());
        tap(KeyEvent.VK_UP);
        tap(KeyEvent.VK_ENTER);
        assertEquals(Screen.HELP, panel.screen());
        assertNotEquals(menu.getRGB(500, 300), paint().getRGB(500, 300));
        tap(KeyEvent.VK_ESCAPE);
        tap(KeyEvent.VK_UP);
        tap(KeyEvent.VK_ENTER);
        assertEquals(Screen.SCORES, panel.screen());
        paint();
        tap(KeyEvent.VK_ESCAPE);
        tap(KeyEvent.VK_UP);
        tap(KeyEvent.VK_LEFT);
        tap(KeyEvent.VK_UP);
        tap(KeyEvent.VK_ENTER);
        assertEquals(5, panel.game().levelNumber());
        seconds(1.6);
        tap(KeyEvent.VK_SPACE);
        for (int i = 0; i < 60; i++) {
            seconds(0.1);
            paint();
        }
        tap(KeyEvent.VK_ESCAPE);
        assertEquals(Screen.PAUSED, panel.screen());
        paint();
        tap(KeyEvent.VK_Q);
        assertEquals(Screen.MENU, panel.screen());
    }

    @Test
    void theCameraStaysInsideAnyLevel() {
        assertEquals(0, Renderer.camera(0, 31, 960));
        assertEquals(31 * 48 - 960, Renderer.camera(29 * Game.UNITS, 31, 960));
        assertEquals(41 * 48 - 960, Renderer.camera(39 * Game.UNITS, 41, 960));
        assertEquals((11 * 48 - 960) / 2.0, Renderer.camera(5 * Game.UNITS, 11, 960));
    }
}
