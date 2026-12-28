# Bomberman

A Bomberman clone in Java 21. [Vũ Minh Nhật](https://github.com/nhat123-dev) and Đào Trọng Đăng wrote it in
2021 as a second-year project for Object-Oriented Programming at UET. This is the 2026 remake.

![Gameplay](docs/play.png)

The original is still in the history: [`4368930`](https://github.com/dangdtr/Bomberman/tree/4368930)
([video](https://youtu.be/XCgOR_Nlgd8)).

## Build and run

Needs a JDK, 21 or newer. The game uses nothing else; Maven comes with the wrapper.

```sh
./mvnw package
java -jar target/bomberman.jar
```

To get an application that brings its own Java:

```sh
mkdir -p target/dist && cp target/bomberman.jar target/dist
jpackage --type app-image --name Bomberman --input target/dist --main-jar bomberman.jar --dest target/app
```

| Key | Action |
|---|---|
| Arrows / WASD | Move |
| Space | Drop a bomb |
| Esc | Pause, resume, back |
| M | Mute |

Blow up the bricks to find the portal. It opens once every enemy is gone.

## Layout

- `core`: the rules. No screen, no sound, fixed 120 Hz ticks and integer positions, so a seed and the
  inputs fully determine a game.
- `app`: window, drawing, sound and input, on plain Swing.
- `src/main/resources/levels`: the levels, drawn in text. `Level.java` explains the characters.

`./mvnw test` runs regressions for the 2021 bugs, random play, and a bot that has to win every level.

## 2021 and 2026

| 2021 | 2026 |
|---|---|
| Finishing the last level crashed the game | You win |
| Releasing any key stopped the player, so dropping a bomb did too | Each held key counts on its own |
| Flames went through bricks | A brick shields what is behind it |
| The player walked through bombs | Bombs block everyone, once you have stepped off |
| The score was reset on every level | Kept for the whole game |
| The high score file was rewritten 99 times per death | Written once, at the end |
| An expiring bomb item could leave extra bombs for good | Items last until you lose a life |
| Speed items could sink the player into a wall | Always lined up with a row or a column, with corner sliding |
| Twice as fast on a 120 Hz screen | The same speed everywhere |
| Two kinds of enemy, chasing in a straight line | Five, and the chasers find their way |
| Endless lives, two levels | Three lives, five levels, bombs that set each other off |
