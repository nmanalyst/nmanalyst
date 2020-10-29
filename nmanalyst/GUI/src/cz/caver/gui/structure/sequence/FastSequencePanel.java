package cz.caver.gui.structure.sequence;

import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.comparators.IdentifierChainComparator;
import com.caversoft.structure.comparators.SequenceResidueComparator;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.StructureSelection;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.pick.PickManager;
import cz.caver.renderer.pick.PickMode;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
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
 * <p>
 * TODO extract pick/selection logic
 */
public final class FastSequencePanel extends javax.swing.JPanel {

    private Log log = new Log(FastSequencePanel.class);
    
    private StructureColorController colorController = Lookup.getDefault().lookup(StructureColorController.class);
    private SelectionController selectionController;
    private PickManager pickManager;
    
    /**
     * Related structure.
     */
    private Structure structure;
    /**
     * Labels of all residues present in the structure.
     */
    private List<FastResidueSymbol> residueSymbols;
    private Map<String, FastResidueSymbol> residueSymbolsByIdentifiers;
    /**
     * Residue labels currently selected by mouse dragging.
     */
    private Map<Integer, FastResidueSymbol> selectedResidueLabels;
    /**
     * Helper variables for dragging selection.
     */
    private int selectionStartIndex, selectionEndIndex, lastSelectionEndIndex;
    private int lastSelectedResidueId;
    /**
     * Labels of all chains present in the structure.
     */
    private List<FastChainSymbol> chainSymbols;
    /**
     * Components.
     */
    private static final Border WRAPPER_BORDER = BorderFactory.createMatteBorder(1, 0, 1, 1, Color.CAVER_LIGHT_BLUE);
    private JPanel wrapperPanel;
    private JPanel sequencePanel;
    private FastRulerPanel rulerPanel;
    private FastResidueSequencePanel residueSequencePanel;
    /**
     * Pick listeners.
     */
    private List<SequencePickListener> listeners = new ArrayList<>();
    /**
     * Selection enabled.
     */
    private boolean selectionEnabled = true;

    public FastSequencePanel(Structure structure) {
        initComponents();
        
        this.structure = structure;

        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        pickManager = Lookup.getDefault().lookup(PickManager.class);

        setLayout(new BoxLayout(this, BoxLayout.LINE_AXIS));
        setAlignmentX(LEFT_ALIGNMENT);
        setBackground(Color.LIGHT_BLUE_BACKGROUND);

        wrapperPanel = new JPanel();
        wrapperPanel.setLayout(new BoxLayout(wrapperPanel, BoxLayout.LINE_AXIS));
        wrapperPanel.setBackground(Color.LIGHT_BLUE_BACKGROUND);
        wrapperPanel.setBorder(WRAPPER_BORDER);

        sequencePanel = new JPanel();
        sequencePanel.setLayout(new BoxLayout(sequencePanel, BoxLayout.PAGE_AXIS));
        sequencePanel.setBackground(Color.LIGHT_BLUE_BACKGROUND);

        rulerPanel = new FastRulerPanel();
        rulerPanel.setBackground(Color.LIGHT_BLUE_BACKGROUND);
        rulerPanel.setAlignmentX(LEFT_ALIGNMENT);

        residueSequencePanel = new FastResidueSequencePanel();
        residueSequencePanel.setBackground(Color.LIGHT_BLUE_BACKGROUND);
        residueSequencePanel.setAlignmentX(LEFT_ALIGNMENT);
        residueSequencePanel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                FastSymbol fs = residueSequencePanel.findSymbolAt(e.getX());
                
                if (fs instanceof FastChainSymbol) {
                    Chain chain = ((FastChainSymbol) fs).getChain();
                    // TODO extract to controller/mananger which will listen to residuePicked event
                    if (e.getButton() == MouseEvent.BUTTON1 && selectionEnabled) {
                        selectionController.invert(chain);
                    }
                    // order depends, selection is re-enabled after pick
                    fireChainPicked(chain);
                } else if (fs instanceof FastResidueSymbol) {
                    FastResidueSymbol frs = (FastResidueSymbol) fs;
                    if (frs.isRemoved()) {
                        return;
                    }

                    Residue residue = frs.getResidue();
                    
                    if (e.getButton() == MouseEvent.BUTTON1) {
                        // TODO extract to controller/mananger which will listen to residuePicked event
                        if (selectionEnabled) {
                            if (isChainPickingEnabled()) {
                                selectionController.setProgrammaticSelection();
                                selectionController.invert(residue.getChain());
                            } else {
                                if (e.isShiftDown()) {
                                    performShiftSelection(residue.getId());
                                } else {
                                    selectionController.setProgrammaticSelection();
                                    selectionController.invert(residue);
                                }
                                setLastSelectedResidueId(residue.getId());
                            }
                            ((FastResidueSymbol) fs).refreshSelection(selectionController);

                            fireSelectionChanged();

                            RenderingRefresher.requestRefresh();
                        }
                        // order depends, selection is re-enabled after pick
                        fireResiduePicked(residue);
                    } else if (e.getButton() == MouseEvent.BUTTON3) {
                        createPopupMenu(getStructure(), frs).show(FastSequencePanel.this, e.getX(), e.getY());
                    }
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                FastSymbol fs = residueSequencePanel.findSymbolAt(e.getX());
                if (!(fs instanceof FastResidueSymbol)) {
                    return;
                }

                FastResidueSymbol frs = (FastResidueSymbol) fs;
                if (frs.isRemoved()) {
                    return;
                }

                Residue residue = frs.getResidue();
                if (residue != null) {
                    FastSequencePanel.this.startSelection(getX(), getY(), e.getX());
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                FastSymbol fs = residueSequencePanel.findSymbolAt(e.getX());
                if (!(fs instanceof FastResidueSymbol)) {
                    return;
                }

                if (((FastResidueSymbol) fs).isRemoved()) {
                    selectionStartIndex = lastSelectionEndIndex;
                    return;
                }

                Residue residue = ((FastResidueSymbol) fs).getResidue();
                if (residue != null) {
                    FastSequencePanel.this.endSelection();
                }

                fireSelectionChanged();

                selectionStartIndex = lastSelectionEndIndex;
            }
        });

        residueSequencePanel.addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseDragged(MouseEvent e) {
                FastSequencePanel.this.updateSelectedResidueSymbols(getX(), getY(), e.getX(), e.isShiftDown());
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                FastSymbol fs = residueSequencePanel.findSymbolAt(e.getX());
                if (fs != null && !fs.toString().equals("-")) {
                    residueSequencePanel.setToolTipText(fs.getTooltip());
                } else {
                    residueSequencePanel.setToolTipText(null);
                }
            }
        });

        residueSymbols = new ArrayList<>();
        chainSymbols = new ArrayList<>();
        residueSymbolsByIdentifiers = new HashMap<>();
        selectedResidueLabels = new HashMap<>();

        add(wrapperPanel);
        wrapperPanel.add(sequencePanel);
        sequencePanel.add(rulerPanel);
        sequencePanel.add(residueSequencePanel);

        refresh();
    }

    /**
     * Creates popup menu of atoms for the residue label.
     *
     * @return created popup menu
     */
    private JPopupMenu createPopupMenu(Structure structure, FastResidueSymbol frs) {
        JPopupMenu popupMenu = new JPopupMenu();
        ColorProfile colorProfile = getColorProfile();

        Residue residue = frs.getResidue();

        // for each residue's atom menu item is added to the menu
        for (Atom atom : residue.getAtoms()) {
            ResiduePopupMenuItem rpmi = new ResiduePopupMenuItem(atom, structure);
            Color color = colorProfile.getColor(StructureColorController.getDefault().ATOM_COLORING_TYPE, atom.getElement());
            if ((Color.pythDist(color, Color.BLACK) < 280) && (color.getGreen() < 180)) {
                rpmi.setForeground(color.toColor());
            } else {
                color = new Color((int) (color.getRed() * 0.7f), (int) (color.getGreen() * 0.7f), (int) (color.getBlue() * 0.7f));
                rpmi.setForeground(color.toColor());
            }
            popupMenu.add(rpmi);
        }
        
        return popupMenu;
    }

    private void fireSelectionChanged() {
        // refresh all selections if necessary
        List<GlobalSelection> active = selectionController.getActiveSelections();
        if (!active.isEmpty()) {
            for (GlobalSelection selection : active) {
                if (selection.isChanged()) {
                    selectionController.updateSelection(selection);
                }
            }
        }
    }

    public Structure getStructure() {
        return structure;
    }
    
    public Chain findClosestFollowingChainAt(int x) {
        FastSymbol symbol = residueSequencePanel.findClosestFollowingSymbolAt(x);
        if (symbol instanceof FastResidueSymbol) {
            return ((FastResidueSymbol) symbol).getChain();
        } else if (symbol instanceof FastChainSymbol) {
            return ((FastChainSymbol) symbol).getChain();
        }
        return null;
    }

    public StructureColorProfile getColorProfile() {
        return (StructureColorProfile) colorController.getColorProfile(StructureColoringGroup.ATOMS_AND_BONDS, structure);
    }

    public boolean isSelectionEnabled() {
        return selectionEnabled;
    }

    public void setSelectionEnabled(boolean selectionEnabled) {
        this.selectionEnabled = selectionEnabled;
    }
    
    /**
     * Recreates the sequence of molecule and residue items.
     */
    public void refresh() {
        residueSymbols.clear();
        chainSymbols.clear();
        residueSymbolsByIdentifiers.clear();
        
        // remove residue symbols and ruler markers
        rulerPanel.removeAllLabels();
        residueSequencePanel.clear();

        rulerPanel.setLocation(0, 0);
        rulerPanel.setSize(new Dimension(0, 0));

        FastChainSymbol ms;
        FastResidueSymbol rs;
        FastRulerLabel rl = new FastRulerLabel("");
        int rulerSize = 0;

        Set<Chain> chains = new TreeSet<>(new IdentifierChainComparator());
        chains.addAll(structure.getChains());
        
        Set<Residue> sorted = new TreeSet<>(new SequenceResidueComparator(structure.getChains()));
        sorted.addAll(structure.getResidues());
        // add removed residues from present chains only
        structure.getRemovedResidues().stream()
                .filter(r -> chains.contains(r.getChain()))
                .forEach(sorted::add);

        List<Residue> residues = new ArrayList<>(sorted);

        int left = 0;
        int top = rulerPanel.getY() + rulerPanel.getHeight() + 2;
        
        // hash removed residues to hash map, optimization N^2 -> N log N
        Set<String> removedResidues = new HashSet<>();
        for (Residue residue : structure.getRemovedResidues()) {
            removedResidues.add(residue.getChainSequenceIdef());
        }
        
        String currentChainIdentifier = null;
        int rulerTotalSize = 0;
        for (int i = 0; i < residues.size(); i++) {
            Residue residue = residues.get(i);

            if (currentChainIdentifier != null) {
                if (!residue.getChain().getIdentifier().equals(currentChainIdentifier)) {
                    currentChainIdentifier = residue.getChain().getIdentifier();
                    ms = new FastChainSymbol(new Point(left, top), residue.getChain(), this, true);
                    //residueSequencePanel.add(ms);
                    residueSequencePanel.addSymbol(ms);

                    chainSymbols.add(ms);
                    rulerSize += ms.getSize().getWidth();
                    left += ms.getSize().getWidth();
                }
            } else {
                // skip first identifier
                currentChainIdentifier = residue.getChain().getIdentifier();
            }

            // add empty spaces into the sequence panel - sequence alignment output!
            String key = residue.getChain().getIdentifier() + ":" + residue.getSequenceNumber();
            if (structure.getSequenceGaps().containsKey(key)) {
                for (int g = 0; g < structure.getSequenceGaps().get(key); g++) {
                    FastResidueSymbol gapLabel = new FastResidueSymbol(new Point(left, top), residue.getChain(), this);
                    residueSequencePanel.addSymbol(gapLabel);
                    rulerSize += gapLabel.getSize().getWidth();
                    left += gapLabel.getSize().getWidth();
                }
            }

            if ((residue.getSequenceNumber() % 10) == 0) {
                rulerTotalSize += rulerSize;
                rl.setSize(new Dimension(rulerSize, 12));
                rulerPanel.addLabel(rl);
                rl = new FastRulerLabel(Integer.toString(residue.getSequenceNumber()));
                rulerSize = 0;
            }

            // test removed residues, optimization N^2 -> N log N
            boolean removed = removedResidues.contains(residue.getChainSequenceIdef());
            rs = new FastResidueSymbol(new Point(left, top), residue, removed, this);

            //residueSequencePanel.add(residueLabel);
            residueSequencePanel.addSymbol(rs);
            //}
            residueSymbols.add(rs);
            residueSymbolsByIdentifiers.put(residue.getChainSequenceIdef(), rs);
            rulerSize += rs.getSize().getWidth();
            left += rs.getSize().getWidth();

            if ((i == (residues.size() - 1)) || (!currentChainIdentifier.equals(residues.get(i + 1).getChain().getIdentifier()))) {
                ms = new FastChainSymbol(new Point(left, top), residue.getChain(), this, false);
                //residueSequencePanel.add(ms);
                residueSequencePanel.addSymbol(ms);
                chainSymbols.add(ms);
                rulerSize += ms.getSize().getWidth();
                left += ms.getSize().getWidth();
            }
        }

        rulerTotalSize += rulerSize;
        rl.setSize(new Dimension(rulerSize, 12));
        rulerPanel.addLabel(rl);
        rulerPanel.updateSize(new Dimension(rulerTotalSize, 14));
        
        // this is needed as size of rulerPanel is being changed
        sequencePanel.revalidate();
        
        repaint();
    }

    /**
     * Updates currently displayed selected items.
     */
    public void refreshSelection() {
        unmarkAll();
        if (!selectionController.getActiveSelections().isEmpty()) {
            Set<Residue> selectedResidues = new HashSet<>();
            Set<Residue> partiallySelectedResidues = new HashSet<>();
            for (GlobalSelection selection : selectionController.getActiveSelections()) {
                selectedResidues.addAll(selection.getStructureSelections().get(structure).getResidues());
                partiallySelectedResidues.addAll(selection.getStructureSelections().get(structure).getPartiallySelectedResidues());
            }
            for (Residue residue : selectedResidues) {
                FastResidueSymbol rs = getSymbol(residue);
                if (rs != null) {
                    rs.markCompletely();
                }
            }
            for (Residue residue : partiallySelectedResidues) {
                FastResidueSymbol rs = getSymbol(residue);
                if (rs != null) {
                    rs.mark();
                }
            }
        }

        repaint();
    }
    
    /**
     * Updates colors.
     */
    void refreshColors() {
        for (FastResidueSymbol residueSymbol : residueSymbols) {
            residueSymbol.refreshColor(getColorProfile());
        }
        for (FastChainSymbol moleculeSymbol : chainSymbols) {
            moleculeSymbol.refreshColor(getColorProfile());
        }
    }

    public void unmarkAll() {
        // FIXME brute way to suppress CME
        try {
            for (FastResidueSymbol residueSymbol : residueSymbols) {
                residueSymbol.unmark();
            }
        } catch (ConcurrentModificationException ex) {
            log.error("Error unmarking residue symbols: " + ex.getMessage());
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

        FastSymbol startLabel = residueSequencePanel.findSymbolAt(x + mouseX); // (ResidueSymbol) residueSequencePanel.getComponentAt(x + mouseX, y + 1);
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
        FastSymbol fs = residueSequencePanel.findSymbolAt(x + mouseX);

        if (fs instanceof FastResidueSymbol) {
            FastResidueSymbol endLabel = (FastResidueSymbol) fs; // residueSequencePanel.getComponentAt(x + mouseX, y + 1);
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
                        if (residueSymbols.get(i).isRemoved()) {
                            continue;
                        }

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
                            if (residueSymbols.get(i).isRemoved()) {
                                continue;
                            }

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
                            if (residueSymbols.get(i).isRemoved()) {
                                continue;
                            }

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
                            if (residueSymbols.get(i).isRemoved()) {
                                continue;
                            }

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
        FastResidueSymbol rs = getSymbol(residue);
        if (rs != null) {
            rs.mark();
        }
    }

    public void unmarkResidue(Residue residue) {
        FastResidueSymbol rs = getSymbol(residue);
        if (rs != null) {
            rs.unmark();
        }
    }

    public void markResidueCompletely(Residue residue) {
        FastResidueSymbol rs = getSymbol(residue);
        if (rs != null) {
            rs.markCompletely();
        }
    }

    private FastResidueSymbol getSymbol(Residue residue) {
        return residueSymbolsByIdentifiers.get(residue.getChainSequenceIdef());
    }
    
    public boolean isChainPickingEnabled() {
        return (pickManager.getPickMode() == PickMode.CHAIN);
    }
    
    public void addSequencePickListener(SequencePickListener l) {
        listeners.add(l);
    }
    
    public void removeSequencePickListener(SequencePickListener l) {
        listeners.remove(l);
    }
    
    private void fireChainPicked(Chain chain) {
        for (SequencePickListener l : listeners) {
            l.chainPicked(chain);
        }
    }
    
    private void fireResiduePicked(Residue residue) {
        for (SequencePickListener l : listeners) {
            l.residuePicked(residue);
        }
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
        setMaximumSize(new java.awt.Dimension(999999999, 36));
        setMinimumSize(new java.awt.Dimension(0, 36));

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 451, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 34, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents
    // Variables declaration - do not modify//GEN-BEGIN:variables
    // End of variables declaration//GEN-END:variables
    
}
