package uet.oop.bomberman.app;

import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;
import uet.oop.bomberman.core.Event;

/**
 * One reusable clip per sound. Everything happens on a thread of its own, because starting
 * and stopping clips can block. Without a sound card the game is simply silent.
 */
final class Sounds implements AutoCloseable {
    private static final float MUSIC_DECIBELS = -14;

    private final ExecutorService thread =
            Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("sound").factory());
    private final Map<Event, Clip> effects = new EnumMap<>(Event.class);
    private Clip music;
    private boolean muted;

    Sounds() {
        thread.execute(this::load);
    }

    private void load() {
        try {
            music = open("background");
            if (music.isControlSupported(FloatControl.Type.MASTER_GAIN))
                ((FloatControl) music.getControl(FloatControl.Type.MASTER_GAIN)).setValue(MUSIC_DECIBELS);
            if (!muted) music.loop(Clip.LOOP_CONTINUOUSLY);
            effects.put(Event.BOMB_PLACED, open("put_bomb"));
            effects.put(Event.EXPLOSION, open("explosion"));
            effects.put(Event.ENEMY_DIED, open("enemy_dead"));
            effects.put(Event.ITEM_TAKEN, open("get_item"));
            effects.put(Event.PLAYER_DIED, open("player_dead"));
            effects.put(Event.LEVEL_CLEARED, open("next_level"));
        } catch (IOException | UnsupportedAudioFileException | LineUnavailableException
                 | IllegalArgumentException e) {
            System.err.println("no sound: " + e.getMessage());
        }
    }

    private static Clip open(String name)
            throws IOException, UnsupportedAudioFileException, LineUnavailableException {
        try (AudioInputStream in = AudioSystem.getAudioInputStream(Resources.url("/sound/" + name + ".wav"))) {
            Clip clip = AudioSystem.getClip();
            clip.open(in);
            return clip;
        }
    }

    void play(Event event) {
        thread.execute(() -> {
            Clip clip = effects.get(event);
            if (clip == null || muted) return;
            clip.stop();
            clip.setFramePosition(0);
            clip.start();
        });
    }

    void toggleMute() {
        thread.execute(() -> {
            muted = !muted;
            if (music == null) return;
            if (muted) music.stop();
            else music.loop(Clip.LOOP_CONTINUOUSLY);
        });
    }

    @Override
    public void close() {
        thread.shutdownNow();
    }
}
