import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

public class Car {
    private final int roadX;
    private final int y;
    private final int width;
    private final int height;
    private final int laneCount;
    private final int laneWidth;

    private int currentLane;
    private int targetLane;
    private double x;
    private double startX;
    private double targetX;
    private double moveElapsedSeconds;
    private final double moveDurationSeconds;
    private boolean moving;
    private int moveDirection;
    private double tiltDegrees;

    public Car(int roadX, int laneWidth, int panelHeight, int laneCount, int width, int height) {
        this.roadX = roadX;
        this.width = width;
        this.height = height;
        this.laneCount = laneCount;
        this.laneWidth = laneWidth;
        this.moveDurationSeconds = 0.13; // Human-factor: smooth lane switch, not instant teleport.

        this.currentLane = laneCount / 2;
        this.targetLane = currentLane;
        this.y = panelHeight - height - 36;
        this.x = laneToX(currentLane);
        this.startX = x;
        this.targetX = x;
    }

    public void resetToCenterLane() {
        currentLane = laneCount / 2;
        targetLane = currentLane;
        x = laneToX(currentLane);
        startX = x;
        targetX = x;
        moveElapsedSeconds = 0.0;
        moving = false;
        moveDirection = 0;
        tiltDegrees = 0.0;
    }

    public boolean startLaneChange(int direction) {
        if (moving) {
            return false;
        }

        int nextLane = currentLane + direction;
        if (nextLane < 0 || nextLane >= laneCount) {
            return false;
        }

        moving = true;
        moveDirection = direction;
        targetLane = nextLane;
        startX = x;
        targetX = laneToX(targetLane);
        moveElapsedSeconds = 0.0;
        return true;
    }

    public void update(double deltaSeconds) {
        if (moving) {
            moveElapsedSeconds += deltaSeconds;
            double t = Math.min(1.0, moveElapsedSeconds / moveDurationSeconds);
            double smoothT = t * t * (3.0 - (2.0 * t)); // Smoothstep interpolation
            x = lerp(startX, targetX, smoothT);

            // Human-factor visual cue: small tilt while changing lanes.
            double maxTilt = 11.0;
            tiltDegrees = maxTilt * Math.sin(Math.PI * t) * moveDirection;

            if (t >= 1.0) {
                moving = false;
                currentLane = targetLane;
                x = targetX;
            }
        } else {
            // Ease tilt back to neutral.
            tiltDegrees *= Math.max(0.0, 1.0 - (10.0 * deltaSeconds));
        }
    }

    public void draw(Graphics2D g2d, BufferedImage carImage) {
        AffineTransform old = g2d.getTransform();
        double centerX = x + (width / 2.0);
        double centerY = y + (height / 2.0);
        g2d.rotate(Math.toRadians(tiltDegrees), centerX, centerY);
        g2d.drawImage(carImage, (int) Math.round(x), y, width, height, null);
        g2d.setTransform(old);
    }

    // Collision uses a smaller centered hitbox for fair gameplay.
    public Rectangle getBounds() {
        int padding = 4;
        return new Rectangle(
                (int) Math.round(x) + padding,
                y + padding,
                width - (padding * 2),
                height - (padding * 2)
        );
    }

    public int getY() {
        return y;
    }

    public boolean isMoving() {
        return moving;
    }

    public int getRenderX() {
        return (int) Math.round(x);
    }

    public int getRenderY() {
        return y;
    }

    private double laneToX(int lane) {
        int laneStartX = roadX + (lane * laneWidth);
        return laneStartX + ((laneWidth - width) / 2.0);
    }

    private double lerp(double from, double to, double t) {
        return from + (to - from) * t;
    }
}
