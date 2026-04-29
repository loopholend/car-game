import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;

public class Obstacle {
    private final int lane;
    private final int roadX;
    private int x;
    private double y;
    private final int width;
    private final int height;
    private double speed;

    public Obstacle(int lane, int roadX, int laneWidth, int startY, int width, int height, double speed) {
        this.lane = lane;
        this.roadX = roadX;
        this.width = width;
        this.height = height;
        this.speed = speed;
        int laneStartX = roadX + (lane * laneWidth);
        this.x = laneStartX + (laneWidth - width) / 2;
        this.y = startY;
    }

    // Speed is interpreted as pixels per frame at 60 FPS.
    public void update(double deltaSeconds) {
        y += speed * (deltaSeconds * 60.0);
    }

    public boolean isOffScreen(int panelHeight) {
        return y > panelHeight;
    }

    public int getLane() {
        return lane;
    }

    public double getY() {
        return y;
    }

    public int getRenderX() {
        return x;
    }

    public int getRenderY() {
        return (int) Math.round(y);
    }

    public void setSpeed(double speed) {
        this.speed = speed;
    }

    public void forceX(int x) {
        this.x = x;
    }

    public void draw(Graphics2D g2d, BufferedImage obstacleImage) {
        g2d.drawImage(obstacleImage, x, (int) Math.round(y), width, height, null);
    }

    // Collision uses a smaller centered hitbox for fair gameplay.
    public Rectangle getBounds() {
        int padding = 4;
        return new Rectangle(
                x + padding,
                (int) Math.round(y) + padding,
                width - (padding * 2),
                height - (padding * 2)
        );
    }
}
