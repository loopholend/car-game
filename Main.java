import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.CardLayout;

public class Main {
    private static final String MENU_CARD = "MENU";
    private static final String GAME_CARD = "GAME";
    private static final int WINDOW_WIDTH = 900;
    private static final int WINDOW_HEIGHT = 700;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("2D Car Dodging Game");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setResizable(false);

            CardLayout cardLayout = new CardLayout();
            JPanel cards = new JPanel(cardLayout);

            GamePanel gamePanel = new GamePanel(() -> System.exit(0));
            MenuPanel menuPanel = new MenuPanel(
                    WINDOW_WIDTH,
                    WINDOW_HEIGHT,
                    () -> {
                        gamePanel.startNewGame();
                        cardLayout.show(cards, GAME_CARD);
                        gamePanel.requestFocusInWindow();
                    },
                    () -> System.exit(0)
            );

            cards.add(menuPanel, MENU_CARD);
            cards.add(gamePanel, GAME_CARD);
            cardLayout.show(cards, MENU_CARD);

            frame.setContentPane(cards);
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}
