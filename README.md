# 2D Car Dodging Game (Java Swing)

## What We Built
A lane-based 2D car dodging game using **Java (JDK 17+)** with **Swing/AWT** only (no external frameworks/libraries).

The game includes:
- Start menu (`Start Game`, `Exit`)
- Running gameplay with score and increasing difficulty
- Game over state with (`Restart`, `Exit`)
- 3-lane movement using `LEFT/RIGHT` and `A/D` (KeyBindings)
- Obstacle spawning with fairness rules (no impossible 3-lane blocks)
- Collision detection using `Rectangle` hitboxes

## Tech Used
- **Java 17+**
- **Swing** (`JFrame`, `JPanel`, `JButton`, `Timer`, `CardLayout`)
- **AWT** (`Graphics2D`, `Image`, `Rectangle`, rendering/scaling)
- **ImageIO** for loading/scaling assets

## Project Structure
- `Main.java` - App entry point, window setup, panel switching
- `MenuPanel.java` - Start menu UI
- `GamePanel.java` - Core game loop, spawning, collision, rendering, game states
- `Car.java` - Player car lane movement, smoothing, hitbox
- `Obstacle.java` - Obstacle position/movement/hitbox
- `InputHandler.java` - KeyBindings for controls

## Assets
Used from project directory:
- `car.png` (generated/used as runtime car asset)
- `Obstacle.png` / `obstacle.png` (obstacle asset)
- `road.webp` (road/background)

Notes:
- If `car.png` is missing but `car.webp` exists, the game creates `car.png`.
- Obstacle PNG is preferred for transparency (to avoid box-like backgrounds).

## Gameplay/Visual Logic Implemented
- Window: `900x700`
- Centered road: `600px` width, 3 equal lanes
- Dynamic object sizing based on lane width (not fixed tiny sprites)
- Car and obstacles centered in lanes
- Accurate-but-fair collision hitboxes (small padding)
- Smooth lane transitions + buffered input + short move cooldown
- Difficulty and spawn spacing tuned for human reaction time

## How to Run
From project root:

```bash
javac Main.java GamePanel.java MenuPanel.java Car.java Obstacle.java InputHandler.java
java Main
```

## Cleanup Done
Removed generated/unused compiled files:
- `*.class`

