package cz.caver.gui.structure.sequence;

import com.caversoft.color.Color;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.color.strategy.ChainColoringStrategy;
import com.caversoft.structure.primary.Chain;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Point;

/**
 * Label (sequence symbol) for each chain start/end.
 */
public final class FastChainSymbol extends FastSymbol {

    /**
     * Related chain (molecule).
     */
    private Chain chain;
    
    public FastChainSymbol(Point position, Chain chain, FastSequencePanel sequencePanel, boolean start) {
        super(position, sequencePanel);
        
        this.chain = chain;

        if (start) {
            label = "<" + this.chain.getIdentifier();
        } else {
            label = this.chain.getIdentifier() + ">";
        }
        
        int labelTextWidth = sequencePanel.getFontMetrics(FastSymbol.LABEL_FONT).stringWidth(label);
        size = new Dimension(labelTextWidth + 6, FastSymbol.DEFAULT_VERT_SIZE);
        
        refreshColor(sequencePanel.getColorProfile());        

        //wrapperPanel = new JPanel();
        //wrapperPanel.setLayout(new javax.swing.BoxLayout(wrapperPanel, javax.swing.BoxLayout.Y_AXIS));
        //wrapperPanel.setBackground(Color.LIGHT_BLUE_BACKGROUND);
        //add(wrapperPanel);

//        label.setFont(LABEL_FONT);
//        label.addMouseListener(new MouseAdapter() {
//            @Override
//            public void mouseClicked(MouseEvent e) {
//                if (e.getButton() == MouseEvent.BUTTON1) {
//                    sequencePanel.getSelectionController().invert(chain);
//                }
//            }
//        });

        //wrapperPanel.add(label);
        //wrapperPanel.setBorder(BORDER_NORMAL);
    }

    public Chain getChain() {
        return chain;
    }

    public void refreshColor(StructureColorProfile colorProfile) {
        Color color = ChainColoringStrategy.getColor(chain, colorProfile);
        setForeground(color);
    }

    @Override
    protected String newTooltip() {
        return chain.getToolTipText();
    }
    
    @Override
    public void draw(Graphics g) {
        drawCenteredString(g, label, getX(), getY() + 1, getWidth(), getHeight() - 7);
    }
    
}
