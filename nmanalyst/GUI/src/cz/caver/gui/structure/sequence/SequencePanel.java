package cz.caver.gui.structure.sequence;

import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.comparators.SequenceResidueComparator;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.StructureSelection;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.pick.PickManager;
import cz.caver.renderer.pick.PickMode;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import javax.swing.*;
import javax.swing.border.Border;
import org.openide.util.Lookup;

/**
 * Represents a single opened structure in the sequence panel.
 */
public final class SequencePanel extends javax.swing.JPanel {

    StructureColorController colorController = Lookup.getDefault().lookup(StructureColorController.class);
    private static final int LABEL_WIDTH = 60;
    private SelectionController selectionController;
    private RenderManager renderManager;
    private PickManager pickManager;
    /**
     * Related structure.
     */
    private Structure structure;
    /**
     * Labels of all residues present in the structure.
     */
    private List<ResidueSymbol> residueSymbols;
    private Map<Residue, ResidueSymbol> residueSymbolsMap;
    /**
     * Residue labels currently selected by mouse dragging.
     */
    private Map<Integer, ResidueSymbol> selectedResidueLabels;
    /**
     * Helper variables for dragging selection.
     */
    private int selectionStartIndex, selectionEndIndex, lastSelectionEndIndex;
    private int lastSelectedResidueId;
    /**
     * Labels of all molecules present in the structure.
     */
    private List<ChainSymbol> moleculeSymbols;
    /**
     * Components.
     */
    private static final Border WRAPPER_BORDER = BorderFactory.createMatteBorder(1, 1, 1, 1, Color.CAVER_LIGHT_BLUE);
    private static final Border LABEL_BORDER = BorderFactory.createEmptyBorder(0, 5, 0, 10);
    private JPanel wrapperPanel;
    private JPanel sequencePanel;
    private JPanel rulerPanel;
    private JPanel residueSequencePanel;
    private JLabel structureLabel;
    /**
     * Popup menu.
     */
    private JPopupMenu popupMenu;
    private JMenuItem selectAllMenuItem;
    private JMenuItem deselectAllMenuItem;
    private JMenuItem invertAllMenuItem;

    public SequencePanel(final Structure structure) {
        initComponents();
        this.structure = structure;

        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        renderManager = Lookup.getDefault().lookup(RenderManager.class);
        pickManager = Lookup.getDefault().lookup(PickManager.class);

        setLayout(new javax.swing.BoxLayout(this, javax.swing.BoxLayout.LINE_AXIS));
        setAlignmentX(LEFT_ALIGNMENT);

        wrapperPanel = new JPanel();
        wrapperPanel.setLayout(new javax.swing.BoxLayout(wrapperPanel, javax.swing.BoxLayout.LINE_AXIS));
        wrapperPanel.setBackground(Color.LIGHT_BLUE_BACKGROUND);
        wrapperPanel.setBorder(WRAPPER_BORDER);

        sequencePanel = new JPanel();
        sequencePanel.setLayout(new javax.swing.BoxLayout(sequencePanel, javax.swing.BoxLayout.PAGE_AXIS));

        rulerPanel = new JPanel();
        rulerPanel.setLayout(new javax.swing.BoxLayout(rulerPanel, javax.swing.BoxLayout.LINE_AXIS));
        rulerPanel.setBackground(Color.LIGHT_BLUE_BACKGROUND);
        rulerPanel.setAlignmentX(LEFT_ALIGNMENT);

        residueSequencePanel = new JPanel();
        residueSequencePanel.setLayout(new javax.swing.BoxLayout(residueSequencePanel, javax.swing.BoxLayout.LINE_AXIS));
        residueSequencePanel.setAlignmentX(LEFT_ALIGNMENT);

        popupMenu = new JPopupMenu();
        selectAllMenuItem = new JMenuItem("Select all");
        deselectAllMenuItem = new JMenuItem("Deselect all");
        invertAllMenuItem = new JMenuItem("Invert");

        selectAllMenuItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                selectionController.select(structure);
            }
        });

        deselectAllMenuItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                selectionController.deselect(structure);
            }
        });

        invertAllMenuItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                selectionController.invert(structure);
            }
        });

        popupMenu.add(selectAllMenuItem);
        popupMenu.add(deselectAllMenuItem);
        popupMenu.add(invertAllMenuItem);

        residueSymbols = new ArrayList<>();
        moleculeSymbols = new ArrayList<>();
        residueSymbolsMap = new HashMap<>();
        selectedResidueLabels = new HashMap<>();
        structureLabel = new JLabel();
        structureLabel.setFont(new Font("Tahoma", Font.BOLD, 11));
        structureLabel.setBorder(LABEL_BORDER);
        structureLabel.setText(structure.getName());
        structureLabel.setPreferredSize(new Dimension(LABEL_WIDTH, 16));
        structureLabel.setMinimumSize(new Dimension(LABEL_WIDTH, 0));
        structureLabel.setMaximumSize(new Dimension(LABEL_WIDTH, 16));
        structureLabel.setHorizontalAlignment(JLabel.RIGHT);
        String sourceFile = "";
        if (structure.getSourceFileName(0) != null) {
            sourceFile = "(" + structure.getSourceFileName(0) + ")";
        }
        structureLabel.setToolTipText(sourceFile);
        structureLabel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent evt) {
                if (evt.getButton() == MouseEvent.BUTTON3) {
                    popupMenu.show(structureLabel, evt.getX(), evt.getY());
                }
                if (evt.getButton() == MouseEvent.BUTTON1) {
                    if (selectionController.isSelected(structure)) {
                        selectionController.deselect(structure);
                    } else {
                        selectionController.select(structure);
                    }
                }
            }
        });

        add(wrapperPanel);
        wrapperPanel.add(structureLabel);
        wrapperPanel.add(sequencePanel);
        sequencePanel.add(rulerPanel);
        sequencePanel.add(residueSequencePanel);

        refresh();
    }

    public SelectionController getSelectionController() {
        return selectionController;
    }

    public Structure getStructure() {
        return structure;
    }

    public StructureColorProfile getColorProfile() {
        return (StructureColorProfile) colorController.getColorProfile(StructureColoringGroup.ATOMS_AND_BONDS, structure);
    }

    /**
     * Recreates the sequence of molecule and residue items.
     */
    public void refresh() {
        residueSymbols.clear();
        moleculeSymbols.clear();
        residueSymbolsMap.clear();
        rulerPanel.removeAll();
        residueSequencePanel.removeAll();

        updateTitle();

        ChainSymbol ms;
        ResidueSymbol residueLabel;
        RulerLabel rl = new RulerLabel("");
        int rulerSize = 0;

        Set<Residue> tmpRes = new TreeSet<>(new SequenceResidueComparator(structure.getChains()));
        tmpRes.addAll(structure.getResidues());

        for (Residue r : structure.getRemovedResidues()) {
            tmpRes.add(r);
        }

        List<Residue> residues = new ArrayList<>(tmpRes);

        String currentChainIdentifier = "";
        for (int i = 0; i < residues.size(); i++) {
            Residue residue = residues.get(i);

            if (!residue.getChain().getIdentifier().equals(currentChainIdentifier)) {
                currentChainIdentifier = residue.getChain().getIdentifier();
                ms = new ChainSymbol(residue.getChain(), this, true);
                residueSequencePanel.add(ms);
                moleculeSymbols.add(ms);
                rulerSize += ms.getPreferredSize().getWidth();
            }

            if ((residue.getSequenceNumber() % 10) == 0) {
                rl.updateSize(new Dimension(rulerSize, 12));
                rulerPanel.add(rl);
                rl = new RulerLabel(Integer.toString(residue.getSequenceNumber()));
                rulerSize = 0;
            }

            residueLabel = new ResidueSymbol(residue, this, (residue.getSequenceNumber() % 10) == 0);

            residueSequencePanel.add(residueLabel);
            //}
            residueSymbols.add(residueLabel);
            residueSymbolsMap.put(residue, residueLabel);
            rulerSize += residueLabel.getPreferredSize().getWidth();

            if ((i == (residues.size() - 1)) || (!currentChainIdentifier.equals(residues.get(i + 1).getChain().getIdentifier()))) {
                ms = new ChainSymbol(residue.getChain(), this, false);
                residueSequencePanel.add(ms);
                moleculeSymbols.add(ms);
                rulerSize += ms.getPreferredSize().getWidth();
            }
        }

        rl.updateSize(new Dimension(rulerSize, 12));
        rulerPanel.add(rl);

        revalidate();
        repaint();
    }

    /**
     * Updates currently displayed selected items.
     */
    void refreshSelection() {
        unmarkAll();
        if (!selectionController.getActiveSelections().isEmpty()) {
            Set<Residue> selectedResidues = new HashSet<>();
            Set<Residue> partiallySelectedResidues = new HashSet<>();
            for (GlobalSelection selection : selectionController.getActiveSelections()) {
                selectedResidues.addAll(selection.getStructureSelections().get(structure).getResidues());
                partiallySelectedResidues.addAll(selection.getStructureSelections().get(structure).getPartiallySelectedResidues());
            }
            for (Residue residue : selectedResidues) {
                ResidueSymbol rs = residueSymbolsMap.get(residue);
                if (rs != null) {
                    rs.markCompletely();
                }
            }
            for (Residue residue : partiallySelectedResidues) {
                ResidueSymbol rs = residueSymbolsMap.get(residue);
                if (rs != null) {
                    rs.mark();
                }
            }
        }
    }

    /**
     * Updates colors.
     */
    void refreshColors() {
        for (ResidueSymbol residueSymbol : residueSymbols) {
            residueSymbol.refreshColor(getColorProfile());
        }
        for (ChainSymbol moleculeSymbol : moleculeSymbols) {
            moleculeSymbol.refreshColor(getColorProfile());
        }
    }

    public void unmarkAll() {
        try {
            for (ResidueSymbol residueSymbol : residueSymbols) {
                residueSymbol.unmark();
            }
        } catch (ConcurrentModificationException ex) {
        }
    }

    public void setLastSelectedResidueId(int lastSelectedResidueId) {
        this.lastSelectedResidueId = lastSelectedResidueId;
    }

    public void performShiftSelection(int endResidueId) {
        for (Residue residue : structure.getResidues()) {
            if ((residue.getId() >= lastSelectedResidueId) && (residue.getId() <= endResidueId)) {
                selectionController.setProgrammaticSelection();
                if (selectionController.isSelected(residue)) {
                    selectionController.deselect(residue);
                    unmarkResidue(residue);
                } else {
                    selectionController.select(residue);
                    markResidueCompletely(residue);
                }
            }
        }
    }

    /**
     * Start selection from a residue symbol at position [x,y].
     *
     * @param x x coordinate of current residue symbol
     * @param y y coordinate of current residue symbol
     * @param mouseX mouse x coordinate
     */
    public void startSelection(int x, int y, int mouseX) {
        selectedResidueLabels = new HashMap<>();

        ResidueSymbol startLabel = (ResidueSymbol) residueSequencePanel.getComponentAt(x + mouseX, y + 1);
        for (int i = 0; i < residueSymbols.size(); i++) {
            if (residueSymbols.get(i) == startLabel) {
                selectionStartIndex = i;
                lastSelectionEndIndex = i;
                break;
            }
        }
    }

    public void selectionsChanged() {
        for (GlobalSelection sel : selectionController.getActiveSelections()) {
            for (StructureSelection ssel : sel.getStructureSelections().values()) {
                ssel.selectionChanged();
            }
        }
    }

    /**
     * Updates selected residue symbols.
     *
     * @param x x coordinate of current residue symbol
     * @param y y coordinate of current residue symbol
     * @param mouseX mouse x coordinate
     */
    public void updateSelectedResidueSymbols(int x, int y, int mouseX, boolean isShiftDown) {
        if (residueSequencePanel.getComponentAt(x + mouseX, y + 1) instanceof ResidueSymbol) {
            ResidueSymbol endLabel = (ResidueSymbol) residueSequencePanel.getComponentAt(x + mouseX, y + 1);
            // current selection end index is determined
            for (int i = 0; i < residueSymbols.size(); i++) {
                if (residueSymbols.get(i) == endLabel) {
                    selectionEndIndex = i;
                    break;
                }
            }

            // if residue end index differs from the last
            if (selectionEndIndex != lastSelectionEndIndex) {
                if (selectionStartIndex < selectionEndIndex) {
                    for (int i = selectionStartIndex; i <= selectionEndIndex; i++) {
                        if (!selectedResidueLabels.containsKey(i)) {
                            selectedResidueLabels.put(i, residueSymbols.get(i));
                            if (!isShiftDown) {
                                selectionController.setProgrammaticSelection();
                                selectionController.invert(residueSymbols.get(i).getResidue());
                                residueSymbols.get(i).refreshSelection(selectionController);
                            } else {
                                selectionController.setProgrammaticSelection();
                                selectionController.select(residueSymbols.get(i).getResidue());
                                residueSymbols.get(i).markCompletely();
                            }
                        }
                    }
                    if (selectionEndIndex < lastSelectionEndIndex) {
                        for (int i = selectionEndIndex + 1; i <= lastSelectionEndIndex; i++) {
                            if (!isShiftDown) {
                                selectedResidueLabels.remove(i);
                                selectionController.setProgrammaticSelection();
                                selectionController.invert(residueSymbols.get(i).getResidue());
                                residueSymbols.get(i).refreshSelection(selectionController);
                            }
                        }
                    }
                } else {
                    for (int i = selectionStartIndex; i >= selectionEndIndex; i--) {
                        if (!selectedResidueLabels.containsKey(i)) {
                            selectedResidueLabels.put(i, residueSymbols.get(i));
                            if (!isShiftDown) {
                                selectionController.setProgrammaticSelection();
                                selectionController.invert(residueSymbols.get(i).getResidue());
                                residueSymbols.get(i).refreshSelection(selectionController);
                            } else {
                                selectionController.setProgrammaticSelection();
                                selectionController.select(residueSymbols.get(i).getResidue());
                                residueSymbols.get(i).markCompletely();
                            }
                        }
                    }
                    if (selectionEndIndex > lastSelectionEndIndex) {
                        for (int i = lastSelectionEndIndex; i < selectionEndIndex; i++) {
                            if (!isShiftDown) {
                                selectedResidueLabels.remove(i);
                                selectionController.setProgrammaticSelection();
                                selectionController.invert(residueSymbols.get(i).getResidue());
                                residueSymbols.get(i).refreshSelection(selectionController);
                            }
                        }
                    }
                }
                //renderManager.refresh();
            }
            lastSelectionEndIndex = selectionEndIndex;
        }
    }

    public void endSelection() {
        selectionController.setSelectionsChanged();
        selectedResidueLabels = new HashMap<>();        
        RenderingRefresher.requestRefresh();
    }

    public void markResidue(Residue residue) {
        residueSymbolsMap.get(residue).mark();
    }

    public void unmarkResidue(Residue residue) {
        if (residueSymbolsMap.get(residue) != null) {
            residueSymbolsMap.get(residue).unmark();
        }
    }

    public void markResidueCompletely(Residue residue) {
        residueSymbolsMap.get(residue).markCompletely();
    }

    public boolean isChainPickingEnabled() {
        return (pickManager.getPickMode() == PickMode.CHAIN);
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        setBackground(new java.awt.Color(255, 255, 255));
        setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 2, 0));

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 451, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 44, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents
    // Variables declaration - do not modify//GEN-BEGIN:variables
    // End of variables declaration//GEN-END:variables

    public void updateTitle() {
        structureLabel.setText(structure.getName());
    }
}
