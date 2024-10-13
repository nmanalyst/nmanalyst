package cz.caver.gui.structure.sequence;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class FastRulerPanel extends JPanel {

    private static final Font FONT = new Font(Font.SANS_SERIF, Font.PLAIN, 8);

    private List<FastRulerLabel> labels = new ArrayList<>();

    public void addLabel(FastRulerLabel lbl) {
        if (SwingUtilities.isEventDispatchThread()) {
            labels.add(lbl);
        } else {
            SwingUtilities.invokeLater(() -> {
                labels.add(lbl);
            });
        }
    }

    public void removeAllLabels() {
        if (SwingUtilities.isEventDispatchThread()) {
            labels.clear();
        } else {
            SwingUtilities.invokeLater(() -> {
                labels.clear();
            });
        }
    }

    public void updateSize(Dimension d) {
        setMinimumSize(d);
        setMaximumSize(d);
        setPreferredSize(d);
    }

    @Override
    public void paintComponent(Graphics g) {
        Graphics2D g2d = (Graphics2D) g;
        g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int min = g2d.getClipBounds().x;
        int max = min + g2d.getClipBounds().width;

        int x = 3;
        g.setFont(FONT);
        g.setColor(com.caversoft.color.Color.DARK_GRAY);
        for (FastRulerLabel l : labels) {
            int width = l.getSize().width;
            if (x + width < min) {
                x += width;
                continue;
            } else if (x > max) {
                break;
            }
            l.setPosition(x, 0);
            l.draw(g);
            x += width;
        }
    }

}
