import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

public class MenuPanel extends JPanel {
    public MenuPanel(int width, int height, Runnable onStart, Runnable onExit) {
        setPreferredSize(new Dimension(width, height));
        setBackground(new Color(22, 22, 22));
        setLayout(new GridBagLayout());

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(8, 25, 8, 25);

        JLabel title = new JLabel("2D CAR DODGING GAME", JLabel.CENTER);
        title.setForeground(Color.WHITE);
        title.setFont(new Font("SansSerif", Font.BOLD, 28));
        gbc.gridy = 0;
        gbc.insets = new Insets(10, 25, 40, 25);
        add(title, gbc);

        JButton startButton = new JButton("Start Game");
        startButton.setFont(new Font("SansSerif", Font.BOLD, 18));
        startButton.setFocusable(false);
        startButton.addActionListener(e -> onStart.run());
        gbc.gridy = 1;
        gbc.insets = new Insets(8, 80, 8, 80);
        add(startButton, gbc);

        JButton exitButton = new JButton("Exit");
        exitButton.setFont(new Font("SansSerif", Font.BOLD, 18));
        exitButton.setFocusable(false);
        exitButton.addActionListener(e -> onExit.run());
        gbc.gridy = 2;
        add(exitButton, gbc);
    }
}
