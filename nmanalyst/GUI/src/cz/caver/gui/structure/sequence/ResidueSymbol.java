package cz.caver.gui.structure.sequence;

import com.caversoft.color.Color;
import com.caversoft.core.utilities.enums.EnumHelper;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.algorithm.titrable.TitratableResiduesProtonation;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.border.Border;
import org.openide.util.Lookup;

/**
 * Label (sequence symbol) for each residue.
 */
public final class ResidueSymbol extends javax.swing.JPanel {

    /**
     * Font and default dimension configuration.
     */
    public static final Font LABEL_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 13);
    public static final int DEFAULT_OUTER_VERT_SIZE = 20;
    public static final int DEFAULT_LABEL_VERT_SIZE = 17;
    /**
     * Symbol border configuration.
     */
    private static final Border OUTSIDE_BORDER = BorderFactory.createMatteBorder(1, 0, 1, 1, Color.LIGHT_BLUE_BACKGROUND);
    private static final Border BORDER_RULER = BorderFactory.createMatteBorder(1, 0, 0, 0, Color.CAVER_DARK_BLUE);
    private static final Border BORDER_NORMAL = BorderFactory.createMatteBorder(1, 0, 0, 0, Color.LIGHT_BLUE_BACKGROUND);
    private static final Border LABEL_BORDER_SELECTED = BorderFactory.createMatteBorder(1, 1, 1, 1, Color.CAVER_ORANGE);
    private static final Border LABEL_BORDER_NORMAL = BorderFactory.createMatteBorder(1, 1, 1, 1, Color.DARK_BLUE_BACKGROUND);
    /**
     * Related residue.
     */
    private Residue residue;
    private JPanel wrapperPanel;
    private JLabel label;

    public ResidueSymbol(final Residue residue, final SequencePanel sequencePanel, boolean rulerFlag) {
        this.residue = residue;
        setLayout(new javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS));
        // label text is determined
        String labelText;
        ResidueType rt;
        boolean removed = false;

        if (sequencedNumberRemoved(residue)) {
            rt = null;
            removed = true;
        } else {
            rt = Chemistry.getResidueType(this.residue.getIdentifier());
        }

        // if residue has changed protonation or has a default protonation
        List<String> titratableResidues = EnumHelper.getEnumFields(TitratableResiduesProtonation.class);
        if (removed) {
            labelText = "-";
        } else if ((rt == null) /*|| ("HIS".equals(this.residue.getIdentifier()))
                 || ("HIE".equals(this.residue.getIdentifier()))
                 || ("HID".equals(this.residue.getIdentifier()))
                 || ("HIP".equals(this.residue.getIdentifier()))*/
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
                || residue.isLigand()) {
            labelText = this.residue.getIdentifier();
        } else {
            labelText = String.valueOf(rt.getShortcut());
        }

        label = new JLabel(labelText);
        label.setFont(LABEL_FONT);
        int labelTextWidth = label.getFontMetrics(label.getFont()).stringWidth(label.getText());

        setPreferredSize(new Dimension(labelTextWidth + 4, DEFAULT_OUTER_VERT_SIZE));
        setMinimumSize(new Dimension(labelTextWidth + 4, DEFAULT_OUTER_VERT_SIZE));
        setMaximumSize(new Dimension(labelTextWidth + 4, DEFAULT_OUTER_VERT_SIZE));

        label.setPreferredSize(new Dimension(labelTextWidth + 3, DEFAULT_LABEL_VERT_SIZE));
        label.setMaximumSize(new Dimension(labelTextWidth + 3, DEFAULT_LABEL_VERT_SIZE));
        label.setMinimumSize(new Dimension(labelTextWidth + 3, DEFAULT_LABEL_VERT_SIZE));

        if (residue != null) {
            label.setToolTipText(residue.getToolTipText());
        }

        refreshColor(sequencePanel.getColorProfile());

        setBorder(OUTSIDE_BORDER);

        wrapperPanel = new JPanel();
        wrapperPanel.setLayout(new javax.swing.BoxLayout(wrapperPanel, javax.swing.BoxLayout.Y_AXIS));
        wrapperPanel.setBackground(Color.white);
        add(wrapperPanel);

        label.setFont(LABEL_FONT);
        label.setBorder(LABEL_BORDER_NORMAL);
        label.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (ResidueSymbol.this.residue == null) {
                    return;
                }

                if (e.getButton() == MouseEvent.BUTTON1) {
                    if (sequencePanel.isChainPickingEnabled()) {
                        sequencePanel.getSelectionController().setProgrammaticSelection();
                        sequencePanel.getSelectionController().invert(residue.getChain());
                    } else {
                        if (e.isShiftDown()) {
                            sequencePanel.performShiftSelection(residue.getId());
                        } else {
                            sequencePanel.getSelectionController().setProgrammaticSelection();
                            sequencePanel.getSelectionController().invert(residue);
                        }
                        sequencePanel.setLastSelectedResidueId(residue.getId());
                    }
                    refreshSelection(sequencePanel.getSelectionController());

                    fireSelectionChanged(sequencePanel);

                    RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
                    RenderingRefresher.requestRefresh();
                }
                if (e.getButton() == MouseEvent.BUTTON3) {
                    createPopupMenu(sequencePanel.getStructure(), sequencePanel.getColorProfile()).show(label, e.getX(), e.getY());
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (ResidueSymbol.this.residue != null) {
                    sequencePanel.startSelection(getX(), getY(), e.getX());
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (ResidueSymbol.this.residue != null) {
                    sequencePanel.endSelection();
                }

                fireSelectionChanged(sequencePanel);
            }
        });

        label.addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseDragged(MouseEvent e) {
                sequencePanel.updateSelectedResidueSymbols(getX(), getY(), e.getX(), e.isShiftDown());
            }
        });

        wrapperPanel.add(label);
        if (rulerFlag) {
            wrapperPanel.setBorder(BORDER_RULER);
        } else {
            wrapperPanel.setBorder(BORDER_NORMAL);
        }
    }

    private void fireSelectionChanged(final SequencePanel sequencePanel) {
        // refresh all selections if necessary
        SelectionController sc = sequencePanel.getSelectionController();
        if (!sc.getActiveSelections().isEmpty()) {
            for (GlobalSelection selection : sc.getActiveSelections()) {
                if (selection.isChanged()) {
                    sc.updateSelection(selection);
                }
            }
        }
    }

    public Residue getResidue() {
        return residue;
    }

    private boolean sequencedNumberRemoved(Residue residue) {
        for (Residue se : residue.getStructure().getRemovedResidues()) {
            if (se.getSequenceNumber() == residue.getSequenceNumber()
                    && se.getChain().equals(residue.getChain())) {
                return true;
            }
        }

        return false;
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
        label.repaint();
    }

    /**
     * Updates color according to given color profile.
     *
     * @param colorProfile
     */
    public void refreshColor(StructureColorProfile colorProfile) {
        if (residue == null) {
            return;
        }

        //ResidueType rt = Chemistry.getResidueType(residue.getIdentifier());
        if ((colorProfile.getColoringType() == StructureColorController.getDefault().ATOM_COLORING_TYPE)
                || (colorProfile.getColoringType() == StructureColorController.getDefault().RESIDUE_COLORING_TYPE)) {
            Color labelColor;
            //if (rt == null) {
            labelColor = colorProfile.getColor(StructureColorController.getDefault().RESIDUE_COLORING_TYPE, residue.getTypeId());
            //} else {
            //    labelColor = colorProfile.getColor(ColoringType.RESIDUES, rt.getId(), null);
            //}

            if ((Color.pythDist(labelColor, Color.BLACK) < 280) && (labelColor.getGreen() < 180)) {
                label.setForeground(labelColor.toColor());
            } else {
                label.setForeground(new Color((int) (labelColor.getRed() * 0.85), (int) (labelColor.getGreen() * 0.85), (int) (labelColor.getBlue() * 0.85)).toColor());
            }
        } else {
            Color color = colorProfile.getColor(residue.getAtoms().get(0));
            label.setForeground(color.toColor());
        }
        label.repaint();
    }

    /**
     * Marks the residue label as partially selected: some, but not all
     * residue's atoms are selected.
     */
    public void mark() {
        wrapperPanel.setBackground(Color.white);
        label.setBorder(LABEL_BORDER_SELECTED);
    }

    /**
     * Marks the residue label as completely selected: all residue's atoms are
     * selected.
     */
    public void markCompletely() {
        wrapperPanel.setBackground(Color.LIGHT_ORANGE_BACKGROUND);
        label.setBorder(LABEL_BORDER_SELECTED);
    }

    /**
     * Marks the residue label as not selected: no residue's atoms are selected.
     */
    public void unmark() {
        wrapperPanel.setBackground(Color.white);
        label.setBorder(LABEL_BORDER_NORMAL);
    }

    /**
     * Creates popup menu of atoms for the residue label.
     *
     * @return created popup menu
     */
    private JPopupMenu createPopupMenu(Structure structure, StructureColorProfile colorProfile) {
        JPopupMenu popupMenu = new JPopupMenu();
        // menu items for each residue's atom are added to the menu
        for (Atom atom : residue.getAtoms()) {
            ResiduePopupMenuItem rpmi = new ResiduePopupMenuItem(atom, structure);
            Color itemColor = colorProfile.getColor(StructureColorController.getDefault().ATOM_COLORING_TYPE, atom.getElement());
            if ((Color.pythDist(itemColor, Color.BLACK) < 280) && (itemColor.getGreen() < 180)) {
                rpmi.setForeground(itemColor.toColor());
            } else {
                rpmi.setForeground(new Color((int) (itemColor.getRed() * 0.7), (int) (itemColor.getGreen() * 0.7), (int) (itemColor.getBlue() * 0.7)).toColor());
            }
            popupMenu.add(rpmi);
        }
        return popupMenu;
    }
}
