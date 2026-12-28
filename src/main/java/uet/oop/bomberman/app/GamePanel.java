package uet.oop.bomberman.app;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.random.RandomGenerator;
import javax.swing.JPanel;
import uet.oop.bomberman.core.Direction;
import uet.oop.bomberman.core.Event;
import uet.oop.bomberman.core.Game;
import uet.oop.bomberman.core.HighScores;
import uet.oop.bomberman.core.Level;

/** Screens, input and the clock. */
final class GamePanel extends JPanel {
    private static final long TICK_NANOS = 1_000_000_000L / Game.TICKS_PER_SECOND;
    private static final long LONGEST_FRAME_NANOS = 100_000_000L;  // after a hitch, slow down instead of jumping
    private static final int PLAY = 0;
    private static final int LEVEL = 1;
    private static final int SCORES = 2;
    private static final int HELP = 3;
    private static final int QUIT = 4;
    private static final int MENU_LINES = 5;

    private final List<Level> levels = Level.bundled();
    private final Renderer renderer = new Renderer();
    private final Sounds sounds;
    private final HighScores scores;
    private final Runnable quit;

    private final Deque<Direction> held = new ArrayDeque<>();  // most recently pressed first
    private boolean spaceHeld;
    private Screen screen = Screen.MENU;
    private int selected = PLAY;
    private int firstLevel;
    private Game game;
    private long unspentNanos;

    GamePanel(HighScores scores, Sounds sounds, Runnable quit) throws IOException {
        this.scores = scores;
        this.sounds = sounds;
        this.quit = quit;
        setPreferredSize(new Dimension(Renderer.WIDTH, Renderer.HEIGHT));
        setBackground(Color.BLACK);
        setFocusable(true);
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                press(e.getKeyCode());
            }

            @Override
            public void keyReleased(KeyEvent e) {
                release(e.getKeyCode());
            }
        });
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int line = menuLineAt(e.getPoint());
                if (screen != Screen.MENU || line < 0 || line == selected) return;
                selected = line;
                repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (screen == Screen.MENU && menuLineAt(e.getPoint()) >= 0) choose();
                else if (screen == Screen.HELP || screen == Screen.SCORES) screen = Screen.MENU;
                repaint();
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    // Input

    void press(int key) {
        Direction direction = directionOf(key);
        if (direction != null && !held.contains(direction)) held.addFirst(direction);
        if (key == KeyEvent.VK_M) sounds.toggleMute();
        switch (screen) {
            case MENU -> pressInMenu(key, direction);
            case HELP, SCORES -> {
                if (key == KeyEvent.VK_ESCAPE || key == KeyEvent.VK_ENTER) screen = Screen.MENU;
            }
            case PLAYING -> {
                if (key == KeyEvent.VK_ESCAPE) pause();
                else if (key == KeyEvent.VK_SPACE && !spaceHeld) game.placeBomb();
            }
            case PAUSED -> {
                if (key == KeyEvent.VK_ESCAPE || key == KeyEvent.VK_ENTER) screen = Screen.PLAYING;
                else if (key == KeyEvent.VK_R) start();
                else if (key == KeyEvent.VK_Q) leave(Screen.MENU);
            }
            case GAME_OVER, VICTORY -> {
                if (key == KeyEvent.VK_ENTER) start();
                else if (key == KeyEvent.VK_ESCAPE) screen = Screen.MENU;
            }
        }
        if (key == KeyEvent.VK_SPACE) spaceHeld = true;
        repaint();
    }

    void release(int key) {
        held.remove(directionOf(key));
        if (key == KeyEvent.VK_SPACE) spaceHeld = false;
    }

    private static Direction directionOf(int key) {
        return switch (key) {
            case KeyEvent.VK_UP, KeyEvent.VK_W -> Direction.UP;
            case KeyEvent.VK_LEFT, KeyEvent.VK_A -> Direction.LEFT;
            case KeyEvent.VK_DOWN, KeyEvent.VK_S -> Direction.DOWN;
            case KeyEvent.VK_RIGHT, KeyEvent.VK_D -> Direction.RIGHT;
            default -> null;
        };
    }

    private void pressInMenu(int key, Direction direction) {
        if (key == KeyEvent.VK_ENTER || key == KeyEvent.VK_SPACE) {
            choose();
        } else if (direction == Direction.UP || direction == Direction.DOWN) {
            selected = Math.floorMod(selected + direction.dy, MENU_LINES);
        } else if (direction != null && selected == LEVEL) {
            firstLevel = Math.floorMod(firstLevel + direction.dx, levels.size());
        }
    }

    private void choose() {
        switch (selected) {
            case PLAY -> start();
            case LEVEL -> firstLevel = (firstLevel + 1) % levels.size();
            case SCORES -> screen = Screen.SCORES;
            case HELP -> screen = Screen.HELP;
            case QUIT -> quit.run();
            default -> throw new IllegalStateException("no menu line " + selected);
        }
    }

    /** Also called when the window loses the focus, since key releases go missing then. */
    void pause() {
        held.clear();
        spaceHeld = false;
        if (screen == Screen.PLAYING) screen = Screen.PAUSED;
        repaint();
    }

    private void start() {
        if (screen == Screen.PAUSED) saveScore();
        game = new Game(levels, firstLevel, RandomGenerator.getDefault().nextLong());
        unspentNanos = 0;
        screen = Screen.PLAYING;
    }

    void leave(Screen next) {
        if (screen == Screen.PLAYING || screen == Screen.PAUSED) saveScore();
        screen = next;
    }

    private void saveScore() {
        try {
            scores.submit(game.score());
        } catch (IOException e) {
            System.err.println("cannot save the high scores: " + e.getMessage());
        }
    }

    // Time

    /** Only a running game needs a new frame; the other screens repaint when something is pressed. */
    void advance(long nanos) {
        if (screen != Screen.PLAYING) return;
        repaint();
        unspentNanos += Math.min(nanos, LONGEST_FRAME_NANOS);
        while (unspentNanos >= TICK_NANOS && screen == Screen.PLAYING) {
            unspentNanos -= TICK_NANOS;
            game.hold(held.peekFirst());
            game.tick();
            for (Event event : game.events()) {
                sounds.play(event);
                if (event == Event.GAME_OVER) leave(Screen.GAME_OVER);
                if (event == Event.VICTORY) leave(Screen.VICTORY);
            }
        }
    }

    // Drawing

    private double scale() {
        return Math.min((double) getWidth() / Renderer.WIDTH, (double) getHeight() / Renderer.HEIGHT);
    }

    private double left() {
        return (getWidth() - Renderer.WIDTH * scale()) / 2;
    }

    private double top() {
        return (getHeight() - Renderer.HEIGHT * scale()) / 2;
    }

    private int menuLineAt(Point p) {
        Point canvas = new Point((int) ((p.x - left()) / scale()), (int) ((p.y - top()) / scale()));
        for (int i = 0; i < MENU_LINES; i++) if (Renderer.menuLine(i).contains(canvas)) return i;
        return -1;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.translate(left(), top());
        g.scale(scale(), scale());
        g.clipRect(0, 0, Renderer.WIDTH, Renderer.HEIGHT);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        switch (screen) {
            case MENU -> renderer.menu(g, List.of("PLAY", "LEVEL < " + (firstLevel + 1) + " >", "HIGH SCORES",
                    "HELP", "QUIT"), selected);
            case HELP -> renderer.help(g);
            case SCORES -> renderer.scores(g, scores);
            case PLAYING, PAUSED, GAME_OVER, VICTORY -> renderer.game(g, game);
        }
        switch (screen) {
            case PAUSED -> renderer.overlay(g, "PAUSED", "ESC: RESUME    R: RESTART    Q: MENU");
            case GAME_OVER -> renderer.overlay(g, "GAME OVER", "SCORE " + game.score() + "    ENTER: PLAY AGAIN    ESC: MENU");
            case VICTORY -> renderer.overlay(g, "YOU WIN!", "SCORE " + game.score() + "    ENTER: PLAY AGAIN    ESC: MENU");
            default -> { }
        }
        g.dispose();
    }

    Screen screen() { return screen; }

    Game game() { return game; }
}
