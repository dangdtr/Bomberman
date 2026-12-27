package uet.oop.bomberman.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The five best scores, best first, kept in a small text file. */
public final class HighScores {
    private static final int SIZE = 5;
    private static final List<Long> RECORDS_OF_2021 = List.of(6000L, 5200L, 3400L, 200L, 100L);

    private final Path file;
    private List<Long> scores;

    /** A missing or broken file is fine. */
    public HighScores(Path file) {
        this.file = file;
        this.scores = load(file);
    }

    private static List<Long> load(Path file) {
        try {
            List<Long> read = Files.readAllLines(file).stream().filter(s -> !s.isBlank())
                    .map(s -> Long.parseLong(s.strip())).sorted(Comparator.reverseOrder()).limit(SIZE).toList();
            return read.isEmpty() ? RECORDS_OF_2021 : read;
        } catch (IOException | NumberFormatException e) {
            return RECORDS_OF_2021;
        }
    }

    /** Returns whether the score made the table. */
    public boolean submit(long score) throws IOException {
        if (score <= 0 || scores.size() == SIZE && score <= scores.getLast()) return false;
        List<Long> next = new ArrayList<>(scores);
        next.add(score);
        next.sort(Comparator.reverseOrder());
        scores = List.copyOf(next.subList(0, Math.min(next.size(), SIZE)));
        save();
        return true;
    }

    /** Written aside and moved, so a crash cannot leave half a table. */
    private void save() throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        Path aside = file.resolveSibling(file.getFileName() + ".tmp");
        Files.write(aside, scores.stream().map(String::valueOf).toList());
        Files.move(aside, file, StandardCopyOption.REPLACE_EXISTING);
    }

    public List<Long> all() { return scores; }

    public long best() { return scores.getFirst(); }
}
