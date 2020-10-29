package cz.caver.gui.structure.sequence;

import com.caversoft.color.Color;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.color.strategy.ChainColoringStrategy;
import com.caversoft.structure.primary.Chain;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.Border;

/**
 * Label (sequence symbol) for each chain start/end.
 */
public final class ChainSymbol extends javax.swing.JPanel {

    /**
     * Font and default dimension configuration.
     */
    public static final Font LABEL_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 14);
    public static final int DEFAULT_OUTER_HORIZ_SIZE = 18;
    public static final int DEFAULT_OUTER_VERT_SIZE = 20;
    public static final int DEFAULT_LABEL_HORIZ_SIZE = 17;
    public static final int DEFAULT_LABEL_VERT_SIZE = 17;
    /**
     * Symbol border configuration.
     */
    private static final Border OUTSIDE_BORDER = BorderFactory.createMatteBorder(1, 0, 1, 1, Color.LIGHT_BLUE_BACKGROUND);
    private static final Border BORDER_NORMAL = BorderFactory.createMatteBorder(1, 0, 0, 0, Color.LIGHT_BLUE_BACKGROUND);
    /**
     * Related chain (molecule).
     */
    private Chain chain;
    private JPanel wrapperPanel;
    private JLabel label;

    public ChainSymbol(final Chain chain, final SequencePanel sequencePanel, final boolean start) {
        this.chain = chain;

        setLayout(new javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS));
        setPreferredSize(new Dimension(DEFAULT_OUTER_HORIZ_SIZE, DEFAULT_OUTER_VERT_SIZE));
        setMinimumSize(new Dimension(DEFAULT_OUTER_HORIZ_SIZE, DEFAULT_OUTER_VERT_SIZE));
        setMaximumSize(new Dimension(DEFAULT_OUTER_HORIZ_SIZE, DEFAULT_OUTER_VERT_SIZE));
        if (start) {
            label = new JLabel("<" + this.chain.getIdentifier());
        } else {
            label = new JLabel(this.chain.getIdentifier() + ">");
        }
        label.setToolTipText(chain.getToolTipText());
        label.setPreferredSize(new Dimension(DEFAULT_LABEL_HORIZ_SIZE, DEFAULT_LABEL_VERT_SIZE));
        label.setMaximumSize(new Dimension(DEFAULT_LABEL_HORIZ_SIZE, DEFAULT_LABEL_VERT_SIZE));
        label.setMinimumSize(new Dimension(DEFAULT_LABEL_HORIZ_SIZE, DEFAULT_LABEL_VERT_SIZE));

        refreshColor(sequencePanel.getColorProfile());
        setBorder(OUTSIDE_BORDER);

        wrapperPanel = new JPanel();
        wrapperPanel.setLayout(new javax.swing.BoxLayout(wrapperPanel, javax.swing.BoxLayout.Y_AXIS));
        wrapperPanel.setBackground(Color.LIGHT_BLUE_BACKGROUND);
        add(wrapperPanel);

        label.setFont(LABEL_FONT);
        label.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON1) {
                    sequencePanel.getSelectionController().invert(chain);
                }
            }
        });

        wrapperPanel.add(label);
        wrapperPanel.setBorder(BORDER_NORMAL);
    }

    public Chain getChain() {
        return chain;
    }

    public void refreshColor(StructureColorProfile colorProfile) {
        Color color = ChainColoringStrategy.getColor(chain, colorProfile);
        label.setForeground(color.toColor());
        label.repaint();
    }
}
