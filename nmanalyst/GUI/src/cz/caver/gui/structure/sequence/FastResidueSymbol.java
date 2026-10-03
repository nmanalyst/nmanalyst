package cz.caver.gui.structure.sequence;

import com.caversoft.color.Color;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.color.strategy.AtomColoringStrategy;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.SelectionController;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;

/**
 * Label (sequence symbol) for each residue.
 */
public final class FastResidueSymbol extends FastSymbol {

    /**
     * Related residue.
     */
    private Chain chain;
    private Residue residue;
    private boolean removed = false;

    /**
     * Represents empty space.
     * 
     * @param position
     * @param sequencePanel 
     */
    public FastResidueSymbol(Point position, Chain chain, FastSequencePanel sequencePanel) {
        this(position, chain, null, true, sequencePanel);
    }
    
    /**
     * Represents residue.
     * 
     * @param position
     * @param sequencePanel 
     */
    public FastResidueSymbol(Point position, Residue residue, boolean removed, FastSequencePanel sequencePanel) {
        this(position, residue.getChain(), residue, removed, sequencePanel);
    }
    
    private FastResidueSymbol(Point position, Chain chain, Residue residue, boolean removed, FastSequencePanel sequencePanel) {
        super(position, sequencePanel);

        this.chain = chain;
        this.residue = residue;
        this.removed = removed;

        // label text is determined
        String labelText;
        ResidueType rt;

        if (removed) {
            rt = null;
        } else {
            rt = Chemistry.getResidueType(this.residue.getIdentifier());
        }

        // if residue has changed protonation or has a default protonation
//        List<String> titratableResidues = EnumHelper.getEnumFields(TitratableResiduesProtonation.class);
        if (removed) {
            labelText = "-";
        } else if ((rt == null) /*|| ("HIS".equals(this.residue.getIdentifier()))
                 || ("HIE".equals(this.residue.getIdentifier()))
                 || ("HID".equals(this.residue.getIdentifier()))
                 || ("HIP".equals(this.residue.getIdentifier()))
                || (titratableResidues.contains(this.residue.getIdentifier())
                && (!"HIS".equals(this.residue.getIdentifier()))
                && (!"GLU".equals(this.residue.getIdentifier()))
                && (!"ASP".equals(this.residue.getIdentifier()))
                && (!"CYS".equals(this.residue.getIdentifier()))
                && (!"TYR".equals(this.residue.getIdentifier()))
                && (!"LYS".equals(this.residue.getIdentifier())))
                || (residue.protonationChanged()
                && (!"HIS".equals(this.residue.getIdentifier()))
                && (!"GLU".equals(this.residue.getIdentifier()))
                && (!"ASP".equals(this.residue.getIdentifier()))
                && (!"CYS".equals(this.residue.getIdentifier()))
                && (!"TYR".equals(this.residue.getIdentifier()))
                && (!"LYS".equals(this.residue.getIdentifier())))
                || residue.isSolvent()
                || residue.isLigand()*/
                ) {
            labelText = this.residue.getIdentifier();
        } else {
            labelText = String.valueOf(rt.getShortcut());
        }

        label = labelText;
        int labelTextWidth = sequencePanel.getFontMetrics(FastSymbol.LABEL_FONT).stringWidth(labelText);
        size = new Dimension(labelTextWidth + 6, FastSymbol.DEFAULT_VERT_SIZE);

        if (residue != null && !removed) {
            refreshColor(sequencePanel.getColorProfile());
        }
    }

    /**
     * Gets chain. Never {@code null}.
     * 
     * @return chain
     */
    public Chain getChain() {
        return chain;
    }
    
    /**
     * Gets residue. May be {@code null} if symbol represents a gap.
     * 
     * @return residue
     */
    public Residue getResidue() {
        return residue;
    }
    
    public boolean isRemoved() {
        return removed;
    }

    /**
     * Refreshes item selection according to given selection.
     *
     * @param selection
     */
    public void refreshSelection(SelectionController selectionController) {
        if (selectionController.isSelected(residue)) {
            markCompletely();
        } else if (selectionController.hasSelectedChildren(residue)) {
            mark();
        } else {
            unmark();
        }

        if (panel != null) {
            panel.repaint();
        }
    }

    /**
     * Updates color according to given color profile.
     *
     * @param colorProfile
     */
    public void refreshColor(StructureColorProfile colorProfile) {
        if (residue == null || colorProfile == null) { // colorProfile might be null on adding structures when order of listeners is bad
            return;
        }

        if (residue.isEmpty()) {
            removed = true;
        } else if ((colorProfile.getColoringType() == StructureColorController.getDefault().ATOM_COLORING_TYPE)
                || (colorProfile.getColoringType() == StructureColorController.getDefault().RESIDUE_COLORING_TYPE)) {
            Color labelColor;

            // The residue's own colour under the current residue strategy. Only "Amino acid" keys its colour
            // table by residue type id; Hydrophobicity and Charge compute the colour from the residue.
            ColoringStrategy residueStrategy = colorProfile.getColoringStrategy(StructureColorController.getDefault().RESIDUE_COLORING_TYPE);
            if (residueStrategy instanceof AtomColoringStrategy) {
                labelColor = ((AtomColoringStrategy) residueStrategy).getColor(residue.getAtoms().get(0), colorProfile);
            } else {
                labelColor = colorProfile.getColor(StructureColorController.getDefault().RESIDUE_COLORING_TYPE, residue.getTypeId());
            }

            if ((Color.pythDist(labelColor, Color.BLACK) < 280) && (labelColor.getGreen() < 180)) {
                setForeground(labelColor);
            } else {
                setForeground(new Color((int) (labelColor.getRed() * 0.85), (int) (labelColor.getGreen() * 0.85), (int) (labelColor.getBlue() * 0.85)));
            }
        } else {
            Color color = colorProfile.getColor(residue.getAtoms().get(0));
            setForeground(color);
        }
    }

    /**
     * Marks the residue label as partially selected: some, but not all
     * residue's atoms are selected.
     */
    public void mark() {
        setBackground(Color.WHITE);
        state = FastSymbolState.MARKED;
    }

    /**
     * Marks the residue label as completely selected: all residue's atoms are
     * selected.
     */
    public void markCompletely() {
        setBackground(new Color(Color.LIGHT_ORANGE_BACKGROUND));
        state = FastSymbolState.MARKED_COMPLETELY;
    }

    /**
     * Marks the residue label as not selected: no residue's atoms are selected.
     */
    public void unmark() {
        setBackground(Color.WHITE);
        state = FastSymbolState.UNMARKED;
    }

    @Override
    protected String newTooltip() {
        return residue.getToolTipText();
    }

    @Override
    public void draw(Graphics g) {
        drawBorder(g);

        if (foregroundColor == null) {
            foregroundColor = new Color(Color.CAVER_DARK_BLUE);
        }

        g.setColor(foregroundColor.toColor());
        //g.drawRect(this.getX(), this.getY(), this.getWidth() - 1, this.getHeight());

        Graphics2D g2d = (Graphics2D) g;
        g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        drawCenteredString(g, label, getX(), getY() + 1, getWidth(), getHeight() - 7);
    }

    private void drawBorder(Graphics g) {
        // background color
        switch (state) {
            case MARKED:
                g.setColor(Color.LIGHT_BLUE_BACKGROUND);
                break;
            case MARKED_COMPLETELY:
                g.setColor(backgroundColor.toColor());
                break;
            case UNMARKED:
                g.setColor(Color.white);
                break;
        }

        g.fillRect(getX() + 1, getY() + 1, getWidth() - 3, getHeight() - 4);

        // border color
        switch (state) {
            case MARKED:
                g.setColor(Color.CAVER_ORANGE);
                break;
            case MARKED_COMPLETELY:
                g.setColor(Color.CAVER_ORANGE);
                break;
            case UNMARKED:
                g.setColor(Color.MEDIUM_GRAY);
                break;
        }

        g.drawRect(getX() + 1, getY() + 1, getWidth() - 3, getHeight() - 4);

        // rulerFlag
        if (residue != null && residue.getSequenceNumber() % 10 == 0) {
            g.setColor(Color.CAVER_DARK_BLUE);
            g.drawLine(getX() + 1, getY(), getX() + getWidth() - 2, getY());
        }
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof FastResidueSymbol)) {
            return false;
        }
        return residue.equals(((FastResidueSymbol) obj).getResidue());
    }

    @Override
    public int hashCode() {
        int hash = 3;
        hash = 29 * hash + residue.hashCode();
        return hash;
    }
    
}
