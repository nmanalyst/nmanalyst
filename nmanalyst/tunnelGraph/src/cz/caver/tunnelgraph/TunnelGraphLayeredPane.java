package cz.caver.tunnelgraph;

import java.awt.Component;
import javax.swing.JLayeredPane;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public class TunnelGraphLayeredPane extends JLayeredPane {

    public TunnelGraphLayeredPane() {
        super();
    }

    @Override
    public void doLayout() {
        // Synchronizing on getTreeLock, because I see other layouts doing that.
        // see BorderLayout::layoutContainer(Container)
        synchronized (getTreeLock()) {
            int w = getWidth();
            int h = getHeight();
            for (Component c : getComponents()) {
                if (getLayer(c) == 100) {
                    c.setBounds(0, 0, w, h);
                }

                if (getLayer(c) == 101) {
                    int cH = (int) c.getPreferredSize().getHeight();
                    int y = h - cH;
                    c.setBounds(0, y, w, cH);
                }
            }
        }
    }
}
