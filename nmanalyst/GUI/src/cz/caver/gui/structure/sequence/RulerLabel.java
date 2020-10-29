package cz.caver.gui.structure.sequence;

import java.awt.Dimension;
import java.awt.Font;
import javax.swing.JLabel;

/** Label of a structure's sequence ruler. */
public class RulerLabel extends JLabel {

    public RulerLabel(String label) {
        setText(label);
        setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 8));
        Dimension size = new Dimension(1, 12);
        setPreferredSize(size);
        setMinimumSize(size);
        setMaximumSize(size);
        setVerticalAlignment(BOTTOM);
        setHorizontalAlignment(LEFT);
    }

    public void updateSize(Dimension d) {
        setPreferredSize(d);
        setMinimumSize(d);
        setMaximumSize(d);
    }
}
