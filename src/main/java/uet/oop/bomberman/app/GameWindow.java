package uet.oop.bomberman.app;

import java.awt.Toolkit;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.file.Path;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import uet.oop.bomberman.core.HighScores;

public final class GameWindow {
    private static final int FRAME_MILLIS = 12;

    private GameWindow() {}

    public static void open() {
        SwingUtilities.invokeLater(() -> {
            try {
                show();
            } catch (IOException | RuntimeException e) {
                e.printStackTrace();
                JOptionPane.showMessageDialog(null, e.getMessage(), "Bomberman", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
        });
    }

    private static void show() throws IOException {
        Path file = Path.of(System.getProperty("user.home"), ".bomberman", "high_scores.txt");
        Sounds sounds = new Sounds();
        JFrame frame = new JFrame("Bomberman");
        GamePanel panel = new GamePanel(new HighScores(file), sounds, () -> close(frame));
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.add(panel);
        frame.pack();
        frame.setLocationRelativeTo(null);

        long[] last = {System.nanoTime()};
        Timer clock = new Timer(FRAME_MILLIS, e -> {
            long now = System.nanoTime();
            panel.advance(now - last[0]);
            last[0] = now;
            Toolkit.getDefaultToolkit().sync();
        });
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowDeactivated(WindowEvent e) {
                panel.pause();
            }

            @Override
            public void windowClosing(WindowEvent e) {
                panel.leave(Screen.MENU);  // keeps the score
            }

            @Override
            public void windowClosed(WindowEvent e) {
                clock.stop();
                sounds.close();
                System.exit(0);
            }
        });
        frame.setVisible(true);
        panel.requestFocusInWindow();
        clock.start();
    }

    private static void close(JFrame frame) {
        frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING));
    }
}
