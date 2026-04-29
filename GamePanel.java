import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.ImageIcon;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.MediaTracker;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.TimeUnit;

public class GamePanel extends JPanel implements ActionListener {
    private enum GameState {
        READY,
        RUNNING,
        GAME_OVER
    }

    // ===== CONSTANTS (fixed scale) =====
    private static final int PANEL_WIDTH = 900;
    private static final int PANEL_HEIGHT = 700;
    private static final int ROAD_WIDTH = 600;
    private static final int ROAD_X = (PANEL_WIDTH - ROAD_WIDTH) / 2;
    private static final int LANE_COUNT = 3;
    private static final int LANE_WIDTH = ROAD_WIDTH / LANE_COUNT;
    // Visual-first sizing: intentionally non-uniform for gameplay clarity.
    private static final double CAR_WIDTH_RATIO = 0.75;       // 70%–80% lane width target
    private static final double CAR_HEIGHT_WIDTH_RATIO = 1.20; // Compact car: shorter and wider feel
    private static final double OBSTACLE_WIDTH_RATIO = 0.66;  // Slightly smaller than car for balance
    private static final double OBSTACLE_HEIGHT_LANE_RATIO = 1.34;

    private static final int TIMER_DELAY_MS = 16; // ~60 FPS
    private static final double SCORE_STEP_SECONDS = 0.12;
    private static final double INPUT_BUFFER_SECONDS = 0.15;
    private static final double MOVE_COOLDOWN_SECONDS = 0.12;
    private static final double MAX_DELTA_SECONDS = 0.05;
    private static final double EASY_PHASE_SECONDS = 12.0;

    private final Timer timer;
    private final Random random;
    private final List<Obstacle> obstacles;
    private final Car playerCar;
    private final JButton restartButton;
    private final JButton exitButton;
    private final Runnable exitAction;
    private final int carWidth;
    private final int carHeight;
    private final int obstacleWidth;
    private final int obstacleHeight;

    private Image carImage;
    private BufferedImage obstacleImage;

    private GameState gameState;
    private int score;
    private double speed;
    private double targetSpeed;
    private long lastUpdateNanos;
    private double scoreAccumulatorSeconds;
    private double spawnAccumulatorSeconds;
    private double elapsedGameSeconds;
    private int roadScrollY;

    private int bufferedDirection;
    private double bufferedInputTimeRemaining;
    private double moveCooldownRemaining;

    public GamePanel(Runnable exitAction) {
        this.exitAction = exitAction;
        this.carWidth = Math.max(70, Math.min(LANE_WIDTH - 10, (int) Math.round(LANE_WIDTH * CAR_WIDTH_RATIO)));
        this.carHeight = Math.max(100, (int) Math.round(carWidth * CAR_HEIGHT_WIDTH_RATIO));
        this.obstacleWidth = Math.max(56, Math.min(carWidth - 8, (int) Math.round(LANE_WIDTH * OBSTACLE_WIDTH_RATIO)));
        this.obstacleHeight = Math.max(90, (int) Math.round(LANE_WIDTH * OBSTACLE_HEIGHT_LANE_RATIO));
        setPreferredSize(new Dimension(PANEL_WIDTH, PANEL_HEIGHT));
        setBackground(Color.BLACK);
        setDoubleBuffered(true);
        setLayout(null);

        this.random = new Random();
        this.obstacles = new ArrayList<>();
        this.playerCar = new Car(ROAD_X, LANE_WIDTH, PANEL_HEIGHT, LANE_COUNT, carWidth, carHeight);
        this.gameState = GameState.READY;

        loadImages();
        new InputHandler(this, this);

        restartButton = createOverlayButton("Restart");
        exitButton = createOverlayButton("Exit");
        positionOverlayButtons();
        restartButton.addActionListener(e -> startNewGame());
        exitButton.addActionListener(e -> this.exitAction.run());
        restartButton.setVisible(false);
        exitButton.setVisible(false);
        add(restartButton);
        add(exitButton);

        this.timer = new Timer(TIMER_DELAY_MS, this);
        this.timer.start();
        this.lastUpdateNanos = System.nanoTime();
    }

    private JButton createOverlayButton(String text) {
        JButton button = new JButton(text);
        button.setFocusable(false);
        button.setFont(new Font("SansSerif", Font.BOLD, 16));
        return button;
    }

    private void positionOverlayButtons() {
        int buttonWidth = 180;
        int buttonHeight = 42;
        int x = (PANEL_WIDTH - buttonWidth) / 2;
        restartButton.setBounds(x, (PANEL_HEIGHT / 2) + 25, buttonWidth, buttonHeight);
        exitButton.setBounds(x, (PANEL_HEIGHT / 2) + 78, buttonWidth, buttonHeight);
    }

    private int getLaneX(int laneIndex, int objWidth) {
        return ROAD_X + laneIndex * LANE_WIDTH + (LANE_WIDTH - objWidth) / 2;
    }

    private void loadImages() {
        prepareCarPngIfNeeded();
        this.carImage = loadRequiredCarImage("car.png");
        prepareTransparentObstaclePngIfNeeded();
        this.obstacleImage = loadRequiredImage(
                new String[]{"obstacle.png", "Obstacle.png"},
                obstacleWidth,
                obstacleHeight,
                "Missing obstacle.png. Provide transparent PNG obstacle image."
        );
    }

    private void prepareCarPngIfNeeded() {
        File carPng = new File("car.png");
        if (carPng.exists() && carPng.isFile()) {
            return;
        }

        File carWebp = new File("car.webp");
        if (!carWebp.exists() || !carWebp.isFile()) {
            return;
        }

        BufferedImage raw = decodeImage(carWebp);
        if (raw == null) {
            return;
        }

        try {
            ImageIO.write(raw, "png", carPng);
        } catch (IOException ignored) {
            // loadRequiredCarImage will report a clear error.
        }
    }

    private Image loadRequiredCarImage(String fileName) {
        File carFile = new File(fileName);
        if (!carFile.exists() || !carFile.isFile()) {
            throw new IllegalStateException("Required player car image not found: " + fileName);
        }
        try {
            BufferedImage rawCar = ImageIO.read(carFile);
            if (rawCar == null) {
                throw new IllegalStateException("Failed to decode required player car image: " + fileName);
            }
            // Force resize once at initialization.
            return rawCar.getScaledInstance(carWidth, carHeight, Image.SCALE_SMOOTH);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to decode required player car image: " + fileName, ex);
        }
    }

    private BufferedImage loadRequiredImage(String[] names, int width, int height, String error) {
        for (String name : names) {
            File file = new File(name);
            if (!file.exists() || !file.isFile()) {
                continue;
            }
            BufferedImage raw = decodeImage(file);
            if (raw != null) {
                return scaleImage(raw, width, height);
            }
        }
        throw new IllegalStateException(error);
    }

    private void prepareTransparentObstaclePngIfNeeded() {
        File target = new File("obstacle.png");
        if (target.exists() && target.isFile()) {
            return;
        }

        String[] jpgNames = new String[]{"Obstacle.jpg", "obstacle.jpg", "Obstacle.jpeg", "obstacle.jpeg"};
        for (String name : jpgNames) {
            File jpg = new File(name);
            if (!jpg.exists() || !jpg.isFile()) {
                continue;
            }
            BufferedImage src = decodeImage(jpg);
            if (src == null) {
                continue;
            }
            BufferedImage out = removeSolidBackground(src);
            try {
                ImageIO.write(out, "png", target);
                return;
            } catch (IOException ignored) {
                // keep trying other files if any
            }
        }
    }

    private BufferedImage removeSolidBackground(BufferedImage src) {
        int w = src.getWidth();
        int h = src.getHeight();
        int[][] corners = new int[][]{{0, 0}, {w - 1, 0}, {0, h - 1}, {w - 1, h - 1}};
        int avgR = 0;
        int avgG = 0;
        int avgB = 0;
        for (int[] c : corners) {
            int rgb = src.getRGB(c[0], c[1]);
            avgR += (rgb >> 16) & 0xFF;
            avgG += (rgb >> 8) & 0xFF;
            avgB += rgb & 0xFF;
        }
        avgR /= corners.length;
        avgG /= corners.length;
        avgB /= corners.length;

        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int hardCut = 42;
        int softCut = 70;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int rgb = src.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                int dr = r - avgR;
                int dg = g - avgG;
                int db = b - avgB;
                int dist = (int) Math.sqrt((dr * dr) + (dg * dg) + (db * db));

                int alpha;
                if (dist <= hardCut) {
                    alpha = 0;
                } else if (dist >= softCut) {
                    alpha = 255;
                } else {
                    double t = (dist - hardCut) / (double) (softCut - hardCut);
                    alpha = (int) Math.round(255 * t);
                }
                out.setRGB(x, y, (alpha << 24) | (r << 16) | (g << 8) | b);
            }
        }
        return out;
    }

    private BufferedImage decodeImage(File file) {
        try {
            BufferedImage raw = ImageIO.read(file);
            if (raw != null) {
                return raw;
            }
        } catch (IOException ignored) {
            // fallback below
        }

        try {
            byte[] bytes = Files.readAllBytes(file.toPath());
            Image image = new ImageIcon(bytes).getImage();
            if (image == null) {
                return decodeWebpWithHeadlessChrome(file);
            }
            MediaTracker tracker = new MediaTracker(this);
            tracker.addImage(image, 0);
            tracker.waitForID(0);
            if (tracker.isErrorID(0)) {
                return decodeWebpWithHeadlessChrome(file);
            }
            int w = image.getWidth(null);
            int h = image.getHeight(null);
            if (w <= 0 || h <= 0) {
                return decodeWebpWithHeadlessChrome(file);
            }
            BufferedImage buffered = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = buffered.createGraphics();
            g2.drawImage(image, 0, 0, null);
            g2.dispose();
            return buffered;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return decodeWebpWithHeadlessChrome(file);
        } catch (IOException ignored) {
            return decodeWebpWithHeadlessChrome(file);
        }
    }

    private BufferedImage decodeWebpWithHeadlessChrome(File file) {
        if (!file.getName().toLowerCase().endsWith(".webp")) {
            return null;
        }
        String chromePath = findChromeExecutable();
        if (chromePath == null) {
            return null;
        }

        Path tempHtml = null;
        try {
            String html = buildWebpDecodeHtml(file.toURI().toString());
            tempHtml = Files.createTempFile("car_webp_decode_", ".html");
            Files.writeString(tempHtml, html, StandardCharsets.UTF_8, StandardOpenOption.TRUNCATE_EXISTING);

            ProcessBuilder pb = new ProcessBuilder(
                    chromePath,
                    "--headless",
                    "--disable-gpu",
                    "--allow-file-access-from-files",
                    "--virtual-time-budget=8000",
                    "--dump-dom",
                    tempHtml.toUri().toString()
            );
            pb.redirectErrorStream(true);
            Process process = pb.start();

            String output;
            try (InputStream in = process.getInputStream()) {
                output = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
            boolean finished = process.waitFor(12, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                return null;
            }

            String dataPrefix = "data:image/png;base64,";
            int start = output.indexOf(dataPrefix);
            if (start < 0) {
                return null;
            }
            int end = output.indexOf("<", start);
            if (end < 0) {
                end = output.length();
            }
            String base64 = output.substring(start + dataPrefix.length(), end).trim();
            byte[] pngBytes = Base64.getDecoder().decode(base64);
            try (ByteArrayInputStream bais = new ByteArrayInputStream(pngBytes)) {
                return ImageIO.read(bais);
            }
        } catch (Exception ignored) {
            return null;
        } finally {
            if (tempHtml != null) {
                try {
                    Files.deleteIfExists(tempHtml);
                } catch (IOException ignored) {
                    // no-op
                }
            }
        }
    }

    private String buildWebpDecodeHtml(String imageFileUrl) {
        return "<!doctype html><html><head><meta charset=\"utf-8\"></head><body>"
                + "<script>(async function(){"
                + "const img=new Image();img.src='" + imageFileUrl + "';"
                + "await new Promise((r,j)=>{img.onload=r;img.onerror=j;});"
                + "const c=document.createElement('canvas');c.width=img.naturalWidth;c.height=img.naturalHeight;"
                + "const ctx=c.getContext('2d');ctx.drawImage(img,0,0);"
                + "document.body.textContent=c.toDataURL('image/png');"
                + "})().catch(()=>{document.body.textContent='ERROR';});</script></body></html>";
    }

    private String findChromeExecutable() {
        String[] candidates = new String[]{
                "C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe",
                "C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe",
                "chrome.exe"
        };
        for (String candidate : candidates) {
            if ("chrome.exe".equalsIgnoreCase(candidate)) {
                return candidate;
            }
            File exe = new File(candidate);
            if (exe.exists() && exe.isFile()) {
                return exe.getAbsolutePath();
            }
        }
        return null;
    }

    private BufferedImage scaleImage(BufferedImage source, int width, int height) {
        BufferedImage scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = scaled.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.drawImage(source, 0, 0, width, height, null);
        g2.dispose();
        return scaled;
    }

    public void startNewGame() {
        obstacles.clear();
        playerCar.resetToCenterLane();
        score = 0;
        speed = 5.0;
        targetSpeed = 5.0;
        scoreAccumulatorSeconds = 0.0;
        spawnAccumulatorSeconds = 0.0;
        elapsedGameSeconds = 0.0;
        roadScrollY = 0;
        bufferedDirection = 0;
        bufferedInputTimeRemaining = 0.0;
        moveCooldownRemaining = 0.0;
        gameState = GameState.RUNNING;
        hideGameOverButtons();
        lastUpdateNanos = System.nanoTime();
        spawnWave();
        repaint();
        requestFocusInWindow();
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        long now = System.nanoTime();
        double deltaSeconds = (now - lastUpdateNanos) / 1_000_000_000.0;
        lastUpdateNanos = now;
        deltaSeconds = Math.min(deltaSeconds, MAX_DELTA_SECONDS);

        if (gameState == GameState.RUNNING) {
            updateGame(deltaSeconds);
        } else {
            playerCar.update(deltaSeconds);
        }
        repaint();
    }

    private void updateGame(double deltaSeconds) {
        elapsedGameSeconds += deltaSeconds;
        updateScore(deltaSeconds);
        updateDifficulty(deltaSeconds);
        updateInputState(deltaSeconds);
        tryConsumeBufferedInput();
        playerCar.update(deltaSeconds);
        updateSpawning(deltaSeconds);
        updateObstacles(deltaSeconds);
        checkCollision();
        updateRoadScroll(deltaSeconds);
    }

    private void updateScore(double deltaSeconds) {
        scoreAccumulatorSeconds += deltaSeconds;
        while (scoreAccumulatorSeconds >= SCORE_STEP_SECONDS) {
            score++;
            scoreAccumulatorSeconds -= SCORE_STEP_SECONDS;
        }
    }

    private void updateDifficulty(double deltaSeconds) {
        int level = score / 100;
        targetSpeed = 5.0 + (level * 2.0);
        double rampPerSecond = 4.5;
        if (speed < targetSpeed) {
            speed = Math.min(targetSpeed, speed + (rampPerSecond * deltaSeconds));
        } else if (speed > targetSpeed) {
            speed = Math.max(targetSpeed, speed - (rampPerSecond * deltaSeconds));
        }
    }

    private void updateInputState(double deltaSeconds) {
        if (bufferedInputTimeRemaining > 0.0) {
            bufferedInputTimeRemaining -= deltaSeconds;
            if (bufferedInputTimeRemaining <= 0.0) {
                bufferedInputTimeRemaining = 0.0;
                bufferedDirection = 0;
            }
        }
        if (moveCooldownRemaining > 0.0) {
            moveCooldownRemaining = Math.max(0.0, moveCooldownRemaining - deltaSeconds);
        }
    }

    private void tryConsumeBufferedInput() {
        if (bufferedDirection == 0 || bufferedInputTimeRemaining <= 0.0) {
            return;
        }
        if (moveCooldownRemaining > 0.0 || playerCar.isMoving()) {
            return;
        }
        boolean started = playerCar.startLaneChange(bufferedDirection);
        bufferedDirection = 0;
        bufferedInputTimeRemaining = 0.0;
        if (started) {
            moveCooldownRemaining = MOVE_COOLDOWN_SECONDS;
        }
    }

    private void updateSpawning(double deltaSeconds) {
        spawnAccumulatorSeconds += deltaSeconds;
        int level = score / 100;
        double spawnIntervalSeconds = (elapsedGameSeconds < EASY_PHASE_SECONDS)
                ? 1.30
                : Math.min(1.30, 1.00 + (level * 0.05));
        while (spawnAccumulatorSeconds >= spawnIntervalSeconds) {
            spawnAccumulatorSeconds -= spawnIntervalSeconds;
            spawnWave();
        }
    }

    private void spawnWave() {
        List<Integer> activeLanes = getActiveLanes();
        List<Integer> lanesToSpawn = chooseSpawnLanes(activeLanes);
        int minGapPx = getDynamicMinGapPx();

        for (int lane : lanesToSpawn) {
            int startY = computeSafeSpawnY(lane, minGapPx);
            int x = getLaneX(lane, obstacleWidth);
            Obstacle obstacle = new Obstacle(lane, ROAD_X, LANE_WIDTH, startY, obstacleWidth, obstacleHeight, speed);
            obstacle.forceX(x);
            obstacles.add(obstacle);
        }
    }

    private List<Integer> getActiveLanes() {
        Set<Integer> lanes = new LinkedHashSet<>();
        for (Obstacle obstacle : obstacles) {
            lanes.add(obstacle.getLane());
        }
        return new ArrayList<>(lanes);
    }

    private List<Integer> chooseSpawnLanes(List<Integer> activeLanes) {
        List<Integer> result = new ArrayList<>();
        if (activeLanes.isEmpty()) {
            List<Integer> all = new ArrayList<>(List.of(0, 1, 2));
            Collections.shuffle(all, random);
            int count = random.nextBoolean() ? 1 : 2;
            result.addAll(all.subList(0, count));
            return result;
        }

        if (activeLanes.size() == 1) {
            int lane = activeLanes.get(0);
            result.add(lane);
            if (random.nextBoolean()) {
                List<Integer> candidates = new ArrayList<>(List.of(0, 1, 2));
                candidates.remove(Integer.valueOf(lane));
                Collections.shuffle(candidates, random);
                result.add(candidates.get(0));
            }
            return result;
        }

        List<Integer> two = new ArrayList<>(activeLanes);
        Collections.shuffle(two, random);
        result.add(two.get(0));
        if (random.nextBoolean()) {
            result.add(two.get(1));
        }
        return result;
    }

    private int getDynamicMinGapPx() {
        int level = score / 100;
        return 220 + (int) Math.round(speed * 18.0) + (level * 18);
    }

    private int computeSafeSpawnY(int lane, int minGapPx) {
        double topMostYInLane = Double.POSITIVE_INFINITY;
        for (Obstacle obstacle : obstacles) {
            if (obstacle.getLane() == lane) {
                topMostYInLane = Math.min(topMostYInLane, obstacle.getY());
            }
        }
        double spawnY = Double.isFinite(topMostYInLane) ? (topMostYInLane - minGapPx) : (-minGapPx);
        spawnY -= random.nextInt(100);

        double speedPxPerSecond = speed * 60.0;
        double reactionWindowSeconds = 0.90;
        int earlyGameBonusPx = elapsedGameSeconds < 15.0 ? 170 : 90;
        double playerSafetyDistancePx = (speedPxPerSecond * reactionWindowSeconds) + obstacleHeight + earlyGameBonusPx;
        double maxAllowedSpawnY = playerCar.getY() - playerSafetyDistancePx;
        spawnY = Math.min(spawnY, maxAllowedSpawnY);
        spawnY = Math.min(spawnY, -obstacleHeight - 20);
        return (int) Math.floor(spawnY);
    }

    private void updateObstacles(double deltaSeconds) {
        for (Obstacle obstacle : obstacles) {
            obstacle.setSpeed(speed);
            obstacle.update(deltaSeconds);
        }
        obstacles.removeIf(obstacle -> obstacle.isOffScreen(PANEL_HEIGHT));
    }

    private void checkCollision() {
        for (Obstacle obstacle : obstacles) {
            if (playerCar.getBounds().intersects(obstacle.getBounds())) {
                gameState = GameState.GAME_OVER;
                showGameOverButtons();
                break;
            }
        }
    }

    private void updateRoadScroll(double deltaSeconds) {
        roadScrollY += (int) Math.max(1.0, Math.round(speed * (deltaSeconds * 60.0)));
        if (roadScrollY >= PANEL_HEIGHT) {
            roadScrollY = 0;
        }
    }

    public void movePlayerLeft() {
        queueMoveInput(-1);
    }

    public void movePlayerRight() {
        queueMoveInput(1);
    }

    private void queueMoveInput(int direction) {
        if (gameState != GameState.RUNNING) {
            return;
        }
        bufferedDirection = direction;
        bufferedInputTimeRemaining = INPUT_BUFFER_SECONDS;
        tryConsumeBufferedInput();
    }

    public void restartGame() {
        if (gameState == GameState.GAME_OVER) {
            startNewGame();
        }
    }

    private void showGameOverButtons() {
        restartButton.setVisible(true);
        exitButton.setVisible(true);
    }

    private void hideGameOverButtons() {
        restartButton.setVisible(false);
        exitButton.setVisible(false);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();

        drawRoadAndGround(g2);
        drawLaneDividers(g2);

        for (Obstacle obstacle : obstacles) {
            g2.drawImage(obstacleImage, obstacle.getRenderX(), obstacle.getRenderY(), null);
        }
        if (gameState == GameState.RUNNING || gameState == GameState.GAME_OVER) {
            g2.drawImage(carImage, playerCar.getRenderX(), playerCar.getRenderY(), null);
        }

        drawHud(g2);
        if (gameState == GameState.READY) {
            drawCenteredOverlay(g2, "Press Start In Menu", null);
        } else if (gameState == GameState.GAME_OVER) {
            drawCenteredOverlay(g2, "Game Over", "Final Score: " + score);
        }

        g2.dispose();
    }

    private void drawRoadAndGround(Graphics2D g2) {
        // grass
        g2.setColor(new Color(30, 120, 50));
        g2.fillRect(0, 0, PANEL_WIDTH, PANEL_HEIGHT);

        // road
        g2.setColor(Color.DARK_GRAY);
        g2.fillRect(ROAD_X, 0, ROAD_WIDTH, PANEL_HEIGHT);
    }

    private void drawLaneDividers(Graphics2D g2) {
        g2.setColor(Color.WHITE);
        for (int i = 1; i < LANE_COUNT; i++) {
            int x = ROAD_X + i * LANE_WIDTH;
            int dashOffset = roadScrollY % 40;
            for (int y = -dashOffset; y < PANEL_HEIGHT; y += 40) {
                g2.fillRect(x - 5, y, 10, 20);
            }
        }
    }

    private void drawHud(Graphics2D g2) {
        if (gameState == GameState.RUNNING || gameState == GameState.GAME_OVER) {
            g2.setColor(Color.WHITE);
            g2.setFont(new Font("SansSerif", Font.BOLD, 26));
            g2.drawString("Score: " + score, ROAD_X + 14, 34);
        }
    }

    private void drawCenteredOverlay(Graphics2D g2, String title, String subtitle) {
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.58f));
        g2.setColor(Color.BLACK);
        g2.fillRect(0, 0, PANEL_WIDTH, PANEL_HEIGHT);
        g2.setComposite(AlphaComposite.SrcOver);

        g2.setColor(Color.WHITE);
        g2.setFont(new Font("SansSerif", Font.BOLD, 52));
        int titleWidth = g2.getFontMetrics().stringWidth(title);
        g2.drawString(title, (PANEL_WIDTH - titleWidth) / 2, (PANEL_HEIGHT / 2) - 20);

        if (subtitle != null) {
            g2.setFont(new Font("SansSerif", Font.PLAIN, 28));
            int subWidth = g2.getFontMetrics().stringWidth(subtitle);
            g2.drawString(subtitle, (PANEL_WIDTH - subWidth) / 2, (PANEL_HEIGHT / 2) + 28);
        }
    }
}
