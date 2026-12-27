package uet.oop.bomberman.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HighScoresTest {
    @TempDir
    Path directory;

    @Test
    void survivesARestart() throws IOException {
        Path file = directory.resolve("new/scores.txt");
        HighScores scores = new HighScores(file);
        assertEquals(6000, scores.best());
        assertFalse(scores.submit(0));
        assertFalse(scores.submit(50));
        assertFalse(Files.exists(file));
        assertTrue(scores.submit(7000));
        assertEquals(List.of(7000L, 6000L, 5200L, 3400L, 200L), new HighScores(file).all());
    }

    @Test
    void aBrokenFileDoesNotStopTheGame() throws IOException {
        Path file = directory.resolve("scores.txt");
        Files.writeString(file, "12\nnonsense\n");
        assertEquals(6000, new HighScores(file).best());
    }
}
