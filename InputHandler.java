import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;

public class InputHandler {
    public InputHandler(JComponent component, GamePanel gamePanel) {
        bindKey(component, "LEFT", KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0), () -> gamePanel.movePlayerLeft());
        bindKey(component, "A", KeyStroke.getKeyStroke(KeyEvent.VK_A, 0), () -> gamePanel.movePlayerLeft());
        bindKey(component, "RIGHT", KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0), () -> gamePanel.movePlayerRight());
        bindKey(component, "D", KeyStroke.getKeyStroke(KeyEvent.VK_D, 0), () -> gamePanel.movePlayerRight());
        bindKey(component, "R", KeyStroke.getKeyStroke(KeyEvent.VK_R, 0), gamePanel::restartGame);
    }

    private void bindKey(JComponent component, String actionName, KeyStroke keyStroke, Runnable runnable) {
        component.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(keyStroke, actionName);
        component.getActionMap().put(actionName, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                runnable.run();
            }
        });
    }
}
