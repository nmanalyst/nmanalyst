package cz.caver.gui.structure.sequence;

import com.caversoft.color.ColorListener;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.controller.StructuresEvent;
import com.caversoft.structure.controller.StructuresOrderListener;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionActivityListener;
import cz.caver.controller.selection.SelectionChangeListener;
import cz.caver.controller.selection.SelectionController;
import cz.visitlab.gui.molecule.structure.StructureTopComponent;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.StructureRenderingEvent;
import java.awt.Color;
import java.awt.EventQueue;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JPanel;
import javax.swing.JViewport;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.util.RequestProcessor;
import org.openide.util.Task;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;
import cz.visitlab.renderer.events.IStructureRenderingListener;

/**
 * Window displaying sequence of structures' residues.
 */
@ConvertAsProperties(dtd = "-//cz.caver.gui.structure.sequence//Sequence//EN", autostore = false)
@TopComponent.Description(preferredID = SequenceTopComponent.ID, iconBase = "resources/sequence.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "controller", openAtStartup = true, position = 20)
@ActionID(category = "Window", id = "cz.caver.gui.structure.sequence.SequenceTopComponent")
@ActionReference(path = "Menu/Structure", position = 50)
@TopComponent.OpenActionRegistration(displayName = "#CTL_SequenceAction", preferredID = "SequenceTopComponent")
@Messages({
    "CTL_SequenceAction=Sequence",
    "CTL_SequenceTopComponent=Structure Sequence",
    "HINT_SequenceTopComponent=Displays sequence of loaded structures' residues"
})
public final class SequenceTopComponent extends TopComponent implements StructureListener, StructureModificationListener,
        SelectionChangeListener, SelectionActivityListener, IStructureRenderingListener, StructuresOrderListener,
        ColorListener {

    public static final String ID = "SequenceTopComponent";

    private StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private SelectionController selectionController = Lookup.getDefault().lookup(SelectionController.class);
    private RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
    /**
     * Maps each structure with its {@code FastSequencePanel}.
     */
    private Map<Structure, FastSequencePanel> sequencePanels = new HashMap<>();
    private Map<Structure, SequenceHeaderPanel> headerPanels = new HashMap<>();
    /**
     * Wrapper panel which contains sequence headers.
     */
    private JPanel headersPanel;
    /**
     * Sequence pick listeners.
     */
    private List<SequencePickListener> pickListeners = new ArrayList<>();

    public SequenceTopComponent() {
        initComponents();
        setName(Bundle.CTL_SequenceTopComponent());
        setToolTipText(Bundle.HINT_SequenceTopComponent());
        putClientProperty(TopComponent.PROP_MAXIMIZATION_DISABLED, Boolean.TRUE);
        //putClientProperty(TopComponent.PROP_SLIDING_DISABLED, Boolean.TRUE);
        //putClientProperty(TopComponent.PROP_KEEP_PREFERRED_SIZE_WHEN_SLIDED_IN, Boolean.TRUE);

        headersPanel = new JPanel();
        headersPanel.setBackground(Color.WHITE);
        headersPanel.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 0));
        headersPanel.setLayout(new BoxLayout(headersPanel, BoxLayout.PAGE_AXIS));

        sequencesScrollPane.setRowHeaderView(headersPanel);
        sequencesScrollPane.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        sequencesScrollPane.getViewport().addChangeListener(e -> {
            for (SequenceHeaderPanel hp : headerPanels.values()) {
                int left = sequencesScrollPane.getViewport().getViewPosition().x;
                hp.refreshChain(left);
            }
        });

        init();

        refresh();
        refreshSelection();
    }

    private void init() {
        structureController.addStructureListener(this);
        structureController.addStructureModificationListener(this);
        structureController.addStructuresOrderChangedListener(this);
        selectionController.addSelectionActivityListener(this);
        selectionController.addSelectionChangeListener(this);
        renderManager.registerListener(this);
        StructureColorController.getDefault().addColorListener(this);
    }

    /**
     * Refreshes currently present sequences according to loaded structures.
     */
    private void refresh() {
        // sequences for all structures, which are not already present are added
        for (Structure structure : structureController.getStructures()) {
            if (!sequencePanels.containsKey(structure)) {
                addSequence(structure);
            }
        }
    }

    /**
     * Sequence panel for given structure is refreshed for structure/sequence changes.
     *
     * @param structure
     */
    private void refreshSequence(Structure structure) {
        SequenceHeaderPanel header = headerPanels.get(structure);
        if (header != null) {
            header.refresh();
        }
        FastSequencePanel panel = sequencePanels.get(structure);
        if (panel != null) {
            panel.refresh();
            panel.refreshSelection();
        }
    }

    /**
     * Selected elements are refreshed for all sequence panels.
     */
    private void refreshSelection() {
        if (!structureController.isEmpty()) {
            for (FastSequencePanel sequencePanel : sequencePanels.values()) {
                sequencePanel.refreshSelection();
            }
        }
    }

    /**
     * Sequence panel colors for given structure are refreshed.
     *
     * @param structure
     */
    public void refreshSequenceColors(Structure structure) {
        sequencePanels.get(structure).refreshColors();
    }

    /**
     * Creates a new sequence panel based on given structure.
     *
     * @param structure
     */
    private void addSequence(Structure structure) {
        RequestProcessor rp = new RequestProcessor("CA-Sequence-Tasks", 1, true);
        RequestProcessor.Task task;

        // progress handle for the file opening task is created
        ProgressHandle ph = ProgressHandleFactory.createHandle("Building sequence for " + structure.getName() + "...");

        Runnable r = () -> {
            ph.start();

            FastSequencePanel sequencePanel = new FastSequencePanel(structure);
            SequenceHeaderPanel headerPanel = new SequenceHeaderPanel(sequencePanel);

            boolean visible = renderManager.getRenderableStructure(structure).isVisible();
            SequencePickListener listener = new SequencePickListener() {
                @Override
                public void chainPicked(Chain chain) {
                    fireChainPicked(chain);
                }

                @Override
                public void residuePicked(Residue residue) {
                    fireResiduePicked(residue);
                }
            };

            headerPanel.setVisible(visible);
            headerPanel.addSequencePickListener(listener);
            sequencePanel.setVisible(visible);
            sequencePanel.addSequencePickListener(listener);

            try {
                // headersPanel and sequencesPanel are visible, they have to be
                // updated on EDT
                // also let all structureAdded events to be processed
                EventQueue.invokeAndWait(() -> {
                    headersPanel.add(headerPanel);
                    sequencesPanel.add(sequencePanel);
                });
            } catch (InterruptedException ex) {
                // wait interrupted, nothing to do
            } catch (InvocationTargetException ex) {
                // unxpected error, rethrow
                throw new RuntimeException(ex);
            }

            headerPanels.put(structure, headerPanel);
            sequencePanels.put(structure, sequencePanel);
        };

        // create the task
        task = rp.create(r);
        task.addTaskListener((Task t) -> {
            ph.finish();
            EventQueue.invokeLater(() -> {
                headersPanel.revalidate();
                headersPanel.repaint();
                sequencesPanel.revalidate();
                sequencesPanel.repaint();

                headerPanels.get(structure).refresh();
                // AJ: this should not be necessary, remove in future
                sequencePanels.get(structure).refreshSelection();

                StructureTopComponent stc
                        = (StructureTopComponent) WindowManager.getDefault().findTopComponent(StructureTopComponent.UNIQUE_ID);
                stc.getStructurePanel(structure).setCloseEnabled(true);
            });
        });

        // start the task
        task.schedule(0);
    }

    public void setSelectionEnabled(boolean enabled) {
        for (SequenceHeaderPanel p : headerPanels.values()) {
            p.setSelectionEnabled(enabled);
        }
        for (FastSequencePanel p : sequencePanels.values()) {
            p.setSelectionEnabled(enabled);
        }
    }

    public void addSequencePickListener(SequencePickListener l) {
        pickListeners.add(l);
    }

    public void removeSequencePickListener(SequencePickListener l) {
        pickListeners.remove(l);
    }

    private void fireChainPicked(Chain chain) {
        for (SequencePickListener l : pickListeners) {
            l.chainPicked(chain);
        }
    }

    private void fireResiduePicked(Residue residue) {
        for (SequencePickListener l : pickListeners) {
            l.residuePicked(residue);
        }
    }

    @Override
    public void structureAdded(StructureEvent e) {
        addSequence(e.getStructure());
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        Structure structure = e.getStructure();
        // remove header
        SequenceHeaderPanel hp = headerPanels.remove(structure);
        headersPanel.remove(hp);
        headersPanel.revalidate();
        headersPanel.repaint();
        // remove sequence
        FastSequencePanel sp = sequencePanels.remove(structure);
        sequencesPanel.remove(sp);
        sequencesPanel.revalidate();
        sequencesPanel.repaint();
    }

    @Override
    public void structureChanged(StructureEvent e) {
        refreshSequence(e.getStructure());
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        refreshSequence(structure);
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        refreshSequence(structure);
    }

    @Override
    public void selectionElementsAdded(GlobalSelection selection, Collection<StructureElement> elements) {
        for (StructureElement element : elements) {
            if (element instanceof Atom) {
                Atom a = (Atom) element;
                if (selectionController.isSelected(a.getResidue())) {
                    sequencePanels.get(a.getStructure()).markResidueCompletely(a.getResidue());
                } else {
                    sequencePanels.get(a.getStructure()).markResidue(a.getResidue());
                }
            } else if (element instanceof Residue) {
                Residue r = (Residue) element;
                sequencePanels.get(r.getStructure()).markResidueCompletely(r);
            } else if (element instanceof Chain) {
                Chain m = (Chain) element;
                for (Residue r : m.getResidues()) {
                    sequencePanels.get(m.getStructure()).markResidueCompletely(r);
                }
            } else if (element instanceof Structure) {
                Structure s = (Structure) element;
                for (Residue r : s.getResidues()) {
                    if (selectionController.isSelected(r)) {
                        sequencePanels.get(s).markResidueCompletely(r);
                    }
                }
            }
        }

        for (FastSequencePanel p : sequencePanels.values()) {
            p.repaint();
        }
    }

    @Override
    public void selectionElementsRemoved(GlobalSelection selection, Collection<StructureElement> elements) {
        for (StructureElement element : elements) {
            if (element == null) {
                refreshSelection();
            } else if (element instanceof Atom) {
                Atom a = (Atom) element;
                if (selectionController.hasSelectedChildren(a.getResidue())) {
                    sequencePanels.get(a.getStructure()).markResidue(a.getResidue());
                } else {
                    sequencePanels.get(a.getStructure()).unmarkResidue(a.getResidue());
                }
            } else if (element instanceof Residue) {
                Residue r = (Residue) element;
                sequencePanels.get(r.getStructure()).unmarkResidue(r);
            } else if (element instanceof Chain) {
                Chain m = (Chain) element;
                for (Residue r : m.getResidues()) {
                    if (!selectionController.isSelected(r)) {
                        sequencePanels.get(m.getStructure()).unmarkResidue(r);
                    } else {
                        if (selectionController.hasSelectedChildren(r)) {
                            sequencePanels.get(m.getStructure()).markResidueCompletely(r);
                        } else {
                            sequencePanels.get(m.getStructure()).markResidue(r);
                        }
                    }
                }
            }
        }

        for (FastSequencePanel p : sequencePanels.values()) {
            p.repaint();
        }
    }

    @Override
    public void selectionChanged(GlobalSelection selection) {
        refreshSelection();
    }
    
    @Override
    public void selectionNameChanged(GlobalSelection selection) {
        // nothing
    }

    @Override
    public void activeSelectionsAdded(Collection<GlobalSelection> selections) {
        refreshSelection();
    }

    @Override
    public void activeSelectionsRemoved(Collection<GlobalSelection> selections) {
        refreshSelection();
    }

    @Override
    public void structureRenderingStarted() {
        // nothing
    }

    @Override
    public void structureRenderingFinished() {
        // nothing
    }

    @Override
    public void structureRenderingTypeActivated(StructureRenderingEvent e) {
        // nothing
    }

    @Override
    public void structureRenderingTypeDeactivated(StructureRenderingEvent e) {
        // nothing
    }

    @Override
    public void activeStructuresRemoved() {
        // nothing
    }

    @Override
    public void structureVisibilityChanged(StructureRenderingEvent e) {
        Structure structure = e.getStructure();
        SequenceHeaderPanel hp = headerPanels.get(structure);
        FastSequencePanel sp = sequencePanels.get(structure);
        if (hp != null && sp != null) {
            boolean visible = renderManager.getRenderableStructure(structure).isVisible();
            hp.setVisible(visible);
            sp.setVisible(visible);
        }
    }

    @Override
    public void structureLockStateChanged(StructureRenderingEvent e) {
        // nothing
    }

    /**
     * A letter is colored when its symbol is built, so a change of the structure coloring has to recolor the
     * letters that exist.
     */
    @Override
    public void coloringChanged(ColoringGlobalType type) {
        if (type != ColoringGlobalType.STRUCTURE) {
            return;
        }
        EventQueue.invokeLater(() -> {
            for (FastSequencePanel panel : sequencePanels.values()) {
                panel.refreshColors();
                panel.repaint();
            }
        });
    }

    @Override
    public void colorableAdded(Colorable colorable) {
        // nothing
    }

    @Override
    public void colorableRemoved(Colorable colorable) {
        // nothing
    }

    @Override
    public void activeColorableChanged(Colorable colorable) {
        // nothing
    }

    @Override
    public void coloringGroupRegistered() {
        // nothing
    }

    @Override
    public void structuresOrderChanged(StructuresEvent e) {
        headersPanel.removeAll();
        sequencesPanel.removeAll();

        Set<Structure> added = new HashSet<>();

        for (Structure s : e.getStructures()) {
            headersPanel.add(headerPanels.get(s));
            sequencesPanel.add(sequencePanels.get(s));
            added.add(s);
        }

        for (Map.Entry<Structure, FastSequencePanel> sp : sequencePanels.entrySet()) {
            Structure s = sp.getKey();
            if (!added.contains(s)) {
                headersPanel.add(headerPanels.get(s));
                sequencesPanel.add(sp.getValue());
            }
        }

        headersPanel.revalidate();
        headersPanel.repaint();
        sequencesPanel.revalidate();
        sequencesPanel.repaint();
    }

    /**
     * This method is called from within the constructor to initialize the form. WARNING: Do NOT modify this code. The
     * content of this method is always regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        sequencesScrollPane = new javax.swing.JScrollPane();
        sequencesPanel = new javax.swing.JPanel();

        sequencesScrollPane.setBorder(null);
        sequencesScrollPane.setViewportBorder(null);

        sequencesPanel.setBackground(new java.awt.Color(254, 254, 254));
        sequencesPanel.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 0, 2, 2));
        sequencesPanel.setLayout(new javax.swing.BoxLayout(sequencesPanel, javax.swing.BoxLayout.Y_AXIS));
        sequencesScrollPane.setViewportView(sequencesPanel);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(sequencesScrollPane, javax.swing.GroupLayout.DEFAULT_SIZE, 400, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(sequencesScrollPane, javax.swing.GroupLayout.DEFAULT_SIZE, 109, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JPanel sequencesPanel;
    private javax.swing.JScrollPane sequencesScrollPane;
    // End of variables declaration//GEN-END:variables

    void writeProperties(java.util.Properties p) {
        p.setProperty("version", "1.0");
    }

    void readProperties(java.util.Properties p) {
        String version = p.getProperty("version");
    }

}
