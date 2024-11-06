package cz.caver.gui.structure.sequence;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class FastResidueSequencePanel extends JPanel {

    private List<FastSymbol> symbols = new ArrayList<>();

    public FastResidueSequencePanel() {
        setMinimumSize(new Dimension(0, 18));
        setMaximumSize(new Dimension(999999999, 18));
        setPreferredSize(new Dimension(0, 18));

        MouseAdapter listener = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                updateMouseRectangle(e);
            }

            private void updateMouseRectangle(MouseEvent e) {
                repaint();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                updateMouseRectangle(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                repaint();
            }
        };

        addMouseListener(listener);
        addMouseMotionListener(listener);
    }

    public void clear() {
        if (SwingUtilities.isEventDispatchThread()) {
            symbols.clear();
        } else {
            SwingUtilities.invokeLater(() -> {
                symbols.clear();
                repaint();
            });
            return;
        }
        repaint();
    }

    public void addSymbol(FastSymbol fs) {
        if (SwingUtilities.isEventDispatchThread()) {
            symbols.add(fs);
        } else {
            SwingUtilities.invokeLater(() -> {
                symbols.add(fs);
                repaint();
            });
            return;
        }
        repaint();
    }

    public FastSymbol findSymbolAt(int x) {
        int left = 0;
        for (FastSymbol s : symbols) {
            if (x >= left && x < (left + s.getSize().width)) {
                return s;
            }

            left += s.getSize().width;
        }

        return null;
    }

    public FastSymbol findClosestFollowingSymbolAt(int x) {
        if (symbols.isEmpty()) {
            return null;
        }

        FastSymbol first = symbols.get(0);
        FastSymbol last = symbols.get(symbols.size() - 1);
        if (x <= first.getX() + first.getWidth()) {
            return symbols.get(0);
        } else if (x > last.getX() + last.getWidth()) {
            return null;
        }

        // binary search
        int start = 0;
        int end = symbols.size();
        FastSymbol symbol = null;
        while (start < end) {
            int pivot = start + (end - start) / 2;
            symbol = symbols.get(pivot);
            if (pivot > 0) {
                // test symbol
                FastSymbol prev = symbols.get(pivot - 1);
                if (x > prev.getX() + prev.getWidth() && x <= symbol.getX() + symbol.getWidth()) {
                    break;
                }
            }
            if (x < symbol.getX() + symbol.getWidth()) {
                end = pivot - 1;
            } else {
                start = pivot + 1;
            }
        }
        if (start == end && start < symbols.size()) {
            symbol = symbols.get(start);
        }

        return symbol;
    }

    @Override
    public void paintComponent(Graphics g) {
        super.paintComponent(g);

        g.setFont(FastResidueSymbol.LABEL_FONT);

        for (FastSymbol fs : symbols) {
            // skip invisible symbols, before left side
            if (fs.getX() + fs.getWidth() < g.getClipBounds().getX()) {
                continue;
            }
            // stop drawing when invisible symbols, after right side
            if (fs.getX() > (g.getClipBounds().getX() + g.getClipBounds().getWidth())) {
                break;
            }
            fs.draw(g);
        }
    }

}
