package cz.caver.nma.gui.correlation;

import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionActivityListener;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.controller.selection.StructureSelection;
import cz.caver.nma.CorrelationSticksFlow;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.renderer.NMACorrelationListener;
import cz.caver.workspace.WorkspaceStateListener;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.awt.BorderLayout;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Logger;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector3f;
import net.tascalate.concurrent.Promise;
import org.jfree.data.general.DatasetChangeEvent;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.util.Lookup;
import org.openide.util.NbBundle;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * The normal mode analysis example top component.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@TopComponent.Description(preferredID = CorrelationTopComponent.UNIQUE_NAME, iconBase = "resources/correlation.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 10)
@ActionID(category = "Window", id = "#PACKAGE_CorrelationTopComponent" + "." + CorrelationTopComponent.UNIQUE_NAME)
@ActionReferences({
    @ActionReference(path = "Menu/NMA", position = 2, separatorAfter = 6),
    @ActionReference(path = "Toolbars/NMA", position = 2)})
@TopComponent.OpenActionRegistration(displayName = "#CTL_CorrelationTopComponent", preferredID = CorrelationTopComponent.UNIQUE_NAME)
@NbBundle.Messages({
    "CTL_CorrelationTopComponent=Correlation Chart",
    "HINT_CorrelationTopComponent=Correlation Chart",
    "PACKAGE_CorrelationTopComponent=cz.caver.nma.gui.correlation"
})
public class CorrelationTopComponent extends TopComponent implements NMACorrelationListener,
        StructureListener, IStructureActivityListener, SelectionActivityListener, SelectionListener,
        StructureModificationListener, WorkspaceStateListener,
        RenderingProgressManager.RenderingProgressListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The unique name under which this top component is registered in the
     * window manager.
     */
    public final static String UNIQUE_NAME = "CorrelationTopComponent";

    private static final Logger LOG = Logger.getLogger(CorrelationTopComponent.class.getName());

    /**
     * Flag indicating workspace is loading.
     */
    private boolean loading = false;

    private final StructureController structureController;
    private final NMAController nmaController;
    private final SelectionController selectionController;

    private volatile boolean isSelectionBeingAdded = false;

    /** True while a correlation computation started from this panel is running. */
    private volatile boolean correlationComputationRunning = false;

    private JPanel statusPanel;
    private JProgressBar progressBar;
    private JLabel statusLabel;

    /** How long a refusal of the matrix filter or of the distance cut-off stays shown in the control row. */
    private static final int REFUSAL_SHOWN_MS = 8000;
    /** The last refusal of the matrix filter or of the distance cut-off, in the control row after Reset; hidden otherwise. */
    private JLabel refusalLabel;
    /** Hides {@link #refusalLabel} when a refusal's time is up. */
    private javax.swing.Timer refusalTimer;

    //==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link CorrelationTopComponent} with default values.
     */
    public CorrelationTopComponent() {
        // Initialize all components.
        initComponents();
        makeControlRowResponsive();
        addRefusalLabel();

        setName(Bundle.CTL_CorrelationTopComponent());
        setToolTipText(Bundle.HINT_CorrelationTopComponent());
        putClientProperty(TopComponent.PROP_KEEP_PREFERRED_SIZE_WHEN_SLIDED_IN, Boolean.TRUE);

        structureController = Lookup.getDefault().lookup(StructureController.class);
        nmaController = Lookup.getDefault().lookup(NMAController.class);
        selectionController = Lookup.getDefault().lookup(SelectionController.class);

        init();
        refreshGUI();
        refresh();
    }

    private void init() {
        structureController.addStructureListener(this);
        structureController.addStructureActivityListener(this);
        structureController.addStructureModificationListener(this);;

        nmaController.registerListener(this);

        selectionController.addSelectionListener(this);
        selectionController.addSelectionActivityListener(this);

        nmaController.setCorrelationFilterDistanceSelectionSlider((int) this.distanceSelectionSlider.getValue());

        statusPanel = new JPanel(new BorderLayout());
        statusPanel.setBorder(BorderFactory.createEtchedBorder());

        progressBar = new JProgressBar(0, 100);
        progressBar.setStringPainted(true);
        progressBar.setString("");

        statusLabel = new JLabel(" ");
        statusLabel.setBorder(BorderFactory.createEmptyBorder(0, 5, 0, 5));

        statusPanel.add(progressBar, BorderLayout.EAST);
        statusPanel.add(statusLabel, BorderLayout.CENTER);

        this.add(statusPanel, BorderLayout.SOUTH);

        // Static tooltips, harmonised into Bundle.properties (see installTooltips()).
        installTooltips();
    }

    /**
     * Resolves a static tooltip string from {@code Bundle.properties} by component
     * name, i.e. the {@code CorrelationTopComponent.<name>.toolTipText} key.
     */
    private static String tip(String componentName) {
        return org.openide.util.NbBundle.getMessage(
                CorrelationTopComponent.class, "CorrelationTopComponent." + componentName + ".toolTipText");
    }

    /**
     * Lays the control row out so it reflows instead of dictating the window's minimum width.
     * <p>
     * The form gives {@code jPanel1} a GroupLayout sequential group, whose minimum width is the
     * sum of every control plus its fixed gaps — so the whole window could not be narrowed past
     * roughly 700px however little the matrix needed. Replacing that with a wrapping row lets the
     * controls reflow while the window is dragged, and drops the minimum to the widest single
     * control. The generated layout is replaced here rather than in the form because a wrapping
     * layout cannot be expressed in the GUI builder; the form still opens and edits normally.
     * <p>
     * Only this row is touched. The matrix below keeps its own layout untouched.
     */
    private void makeControlRowResponsive() {
        // The threshold readout, its unit and the slider are one control in three widgets. Left
        // loose in the wrapping row they can split across a line break — "10" ending one row and
        // "Å" starting the next — so they travel together in their own group.
        JPanel distanceGroup = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 4, 0));
        distanceGroup.setOpaque(false);
        distanceGroup.add(distanceThreshold);
        distanceGroup.add(jLabel3);
        distanceGroup.add(distanceSelectionSlider);

        java.awt.Component[] controlsInReadingOrder = {
            jPanel2, correlationSticksToggleButton, distanceCutoffJButton,
            distanceGroup, matrixSelectionFilterJButton, resetJButton
        };

        jPanel1.removeAll();
        jPanel1.setLayout(new WrapLayout(java.awt.FlowLayout.LEFT, 10, 4));
        for (java.awt.Component control : controlsInReadingOrder) {
            jPanel1.add(control);
        }
    }

    /**
     * Adds the refusal label to the control row, after Reset. A refusal of the matrix filter or of the distance
     * cut-off shows there, where the user pressed, red and bold as the NMA window's comparative feedback, whether or
     * not an NMA window is opened. Hidden until a refusal comes: a hidden label takes no place in the wrapping row.
     */
    private void addRefusalLabel() {
        refusalLabel = new JLabel();
        refusalLabel.setName("refusalLabel");
        refusalLabel.setForeground(java.awt.Color.RED);
        refusalLabel.setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 12));
        refusalLabel.setVisible(false);
        jPanel1.add(refusalLabel);
        refusalTimer = new javax.swing.Timer(REFUSAL_SHOWN_MS, e -> hideRefusal());
        refusalTimer.setRepeats(false);
    }

    /**
     * Shows a refusal of the matrix filter or of the distance cut-off in the control row for 8 s; a later refusal
     * takes its place and shows for its own 8 s. The text wraps to the row's width, so a narrow window shows all of it.
     *
     * @param message the refusal, the text the NMA window's feedback gives
     */
    public void showRefusal(String message) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> showRefusal(message));
            return;
        }
        String text = message.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        // The room is the window's own width less the row's insets and its two gaps: the row's minimum width is its
        // widest child's, so a wider label would widen the whole window's content and cut it. The CSS width is measured,
        // not trusted (Swing draws a CSS pixel wider than a screen pixel): it is narrowed until the label fits
        java.awt.Insets row = jPanel1.getInsets();
        int room = getWidth() - getInsets().left - getInsets().right - row.left - row.right
                - 2 * ((java.awt.FlowLayout) jPanel1.getLayout()).getHgap();
        int width = Math.max(120, room);
        refusalLabel.setText(refusalHtml(text, width));
        int wanted = refusalLabel.getPreferredSize().width;
        if (room > 0 && wanted > room) {
            width = Math.max(120, width * room / wanted);
            refusalLabel.setText(refusalHtml(text, width));
        }
        while (width > 120 && refusalLabel.getPreferredSize().width > room) {
            width -= 10;
            refusalLabel.setText(refusalHtml(text, width));
        }
        refusalLabel.setVisible(true);
        refusalTimer.restart();
        jPanel1.revalidate();
        jPanel1.repaint();
    }

    /** The refusal's text, already escaped, wrapped at the given CSS width. */
    private static String refusalHtml(String text, int width) {
        return "<html><div style='width:" + width + "px'>" + text + "</div></html>";
    }

    /** Hides the refusal at once: its 8 s are up, or the matrix filter or the distance cut-off has just succeeded. */
    public void hideRefusal() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::hideRefusal);
            return;
        }
        refusalTimer.stop();
        refusalLabel.setVisible(false);
        jPanel1.revalidate();
        jPanel1.repaint();
    }

    /**
     * Installs every static tooltip from {@code Bundle.properties}, keeping all fixed
     * tooltip text in one place instead of split between the form and code.
     */
    private void installTooltips() {
        correlationSticksToggleButton.setToolTipText(tip("correlationSticksToggleButton"));
        computedForChainsjLabel.setToolTipText(tip("computedForChainsjLabel"));
        distanceSelectionSlider.setToolTipText(tip("distanceSelectionSlider"));
        distanceCutoffJButton.setToolTipText(tip("distanceCutoffJButton"));
        distanceThreshold.setToolTipText(tip("distanceThreshold"));
        jLabel3.setToolTipText(tip("jLabel3"));
        matrixSelectionFilterJButton.setToolTipText(tip("matrixSelectionFilterJButton"));
        resetJButton.setToolTipText(tip("resetJButton"));
        refusalLabel.setToolTipText(tip("refusalLabel"));
    }

    /**
     * Handles rendering progress updates
     */
    @Override
    public void onRenderingProgressUpdate(Structure structure, int percentage, String message) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> updateProgress(structure, percentage, message));
        } else {
            updateProgress(structure, percentage, message);
        }
    }

    /**
     * Updates progress UI elements
     */
    private void updateProgress(Structure structure, int percentage, String message) {
        Structure currentStructure = nmaController.getSelectedStructure();
        if (currentStructure != null && currentStructure.equals(structure)) {
            if (progressBar != null) {
                progressBar.setValue(percentage);
                progressBar.setString(percentage + "%");
            }
            if (statusLabel != null) {
                statusLabel.setText(message);
            }
        }
    }

    public void refresh() {
        if (loading) {
            return;
        }
        refreshGUI();

        // Register for progress updates
        if (correlationPanel1 != null) {
            CorrelationPlot plot = correlationPanel1.getPlotFromPanel();
            if (plot != null) {
                plot.getRenderingManager().getProgressManager().addProgressListener(this);
            }
        }

        Structure structure = getSelectedStructure();
        if (structure == null) {
            return;
        }

        // currently active structure is set
    }

    @Override
    public void componentOpened() {
        super.componentOpened();
        // a closed window skips activeStructuresAdded: its chain label and its controls are read again when it opens
        refreshGUI();
        onCorrelationSticksChanged(null); // its sticks toggle, which otherwise only the controller's sticks notice sets
    }

    // Clean up listeners when component is closed
    @Override
    public void componentClosed() {
        super.componentClosed();

        // Unregister from progress listeners
        if (correlationPanel1 != null) {
            CorrelationPlot plot = correlationPanel1.getPlotFromPanel();
            if (plot != null) {
                plot.getRenderingManager().getProgressManager().removeProgressListener(this);
            }
        }
    }

    private void setWindowTitle(final String title) {
        if (title == null) {
            setName(cz.caver.nma.gui.correlation.Bundle.CTL_CorrelationTopComponent());
        } else {
            setName(cz.caver.nma.gui.correlation.Bundle.CTL_CorrelationTopComponent() + " (" + title + ")");
        }
    }

    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        correlationPanel1 = new cz.caver.nma.gui.correlation.CorrelationPanel();
        jPanel1 = new javax.swing.JPanel();
        correlationSticksToggleButton = new javax.swing.JToggleButton();
        distanceCutoffJButton = new javax.swing.JButton();
        distanceThreshold = new javax.swing.JLabel();
        jLabel3 = new javax.swing.JLabel();
        distanceSelectionSlider = new javax.swing.JSlider();
        matrixSelectionFilterJButton = new javax.swing.JButton();
        resetJButton = new javax.swing.JButton();
        jPanel2 = new javax.swing.JPanel();
        computedForChainsjLabel = new javax.swing.JLabel();

        setMinimumSize(new java.awt.Dimension(450, 0));
        setPreferredSize(new java.awt.Dimension(470, 400));

        javax.swing.GroupLayout correlationPanel1Layout = new javax.swing.GroupLayout(correlationPanel1);
        correlationPanel1.setLayout(correlationPanel1Layout);
        correlationPanel1Layout.setHorizontalGroup(
            correlationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 0, Short.MAX_VALUE)
        );
        correlationPanel1Layout.setVerticalGroup(
            correlationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 736, Short.MAX_VALUE)
        );

        org.openide.awt.Mnemonics.setLocalizedText(correlationSticksToggleButton, org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.correlationSticksToggleButton.text")); // NOI18N
        correlationSticksToggleButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                correlationSticksToggleButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(distanceCutoffJButton, org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.distanceCutoffJButton.text")); // NOI18N
        distanceCutoffJButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                distanceCutoffJButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(distanceThreshold, org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.distanceThreshold.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel3, org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.jLabel3.text")); // NOI18N

        distanceSelectionSlider.setMaximum(10);
        distanceSelectionSlider.setMinimum(1);
        distanceSelectionSlider.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                distanceSelectionSliderStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(matrixSelectionFilterJButton, org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.matrixSelectionFilterJButton.text")); // NOI18N
        matrixSelectionFilterJButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                matrixSelectionFilterJButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(resetJButton, org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.resetJButton.text")); // NOI18N
        resetJButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                resetJButtonActionPerformed(evt);
            }
        });

        jPanel2.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.jPanel2.border.title"))); // NOI18N

        computedForChainsjLabel.setBackground(new java.awt.Color(255, 255, 255));
        org.openide.awt.Mnemonics.setLocalizedText(computedForChainsjLabel, org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.computedForChainsjLabel.text")); // NOI18N

        javax.swing.GroupLayout jPanel2Layout = new javax.swing.GroupLayout(jPanel2);
        jPanel2.setLayout(jPanel2Layout);
        jPanel2Layout.setHorizontalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(computedForChainsjLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(73, Short.MAX_VALUE))
        );
        jPanel2Layout.setVerticalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addComponent(computedForChainsjLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 23, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 2, Short.MAX_VALUE))
        );

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jPanel2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(correlationSticksToggleButton)
                .addGap(18, 18, 18)
                .addComponent(distanceCutoffJButton)
                .addGap(10, 10, 10)
                .addComponent(distanceThreshold)
                .addGap(10, 10, 10)
                .addComponent(jLabel3)
                .addGap(28, 28, 28)
                .addComponent(distanceSelectionSlider, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(57, 57, 57)
                .addComponent(matrixSelectionFilterJButton)
                .addGap(18, 18, 18)
                .addComponent(resetJButton)
                .addContainerGap())
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jPanel2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel1Layout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(correlationSticksToggleButton)
                    .addComponent(distanceCutoffJButton)
                    .addComponent(distanceSelectionSlider, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(matrixSelectionFilterJButton)
                    .addComponent(resetJButton)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addGap(4, 4, 4)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(distanceThreshold)
                            .addComponent(jLabel3))))
                .addGap(20, 20, 20))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jPanel1, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(correlationPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 940, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(correlationPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 336, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void matrixSelectionFilterJButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_matrixSelectionFilterJButtonActionPerformed
        Structure structure = nmaController.getSelectedStructure();

        // FIX: Validate structure first
        if (structure == null) {
            LOG.warning("Matrix filter button pressed but no structure selected");
            updateButtonStates();
            return;
        }

        if (!hasExactlyOneActiveSelection()) {
            LOG.warning("Matrix filter button pressed but don't have exactly one active selection");
            updateButtonStates();
            return;
        }

        // FIX: Verify correlation data is actually available before setting filter state
        if (!hasCorrelationData(structure)) {
            LOG.warning("Matrix filter button pressed but no correlation data for " + structure.getName());
            updateButtonStates();
            return;
        }

        Boolean currentMatrixSelectionFilterState = nmaController.isMatrixSelectionFilterJButtonState();
        if (!currentMatrixSelectionFilterState) {
            nmaController.setMatrixSelectionFilterJButtonState(!currentMatrixSelectionFilterState);
        }

        Promise<Void> filterPromise = nmaController.filterCorrelationChart(structure);
        if (filterPromise != null) {
            filterPromise.whenComplete((r, t) -> {
                // FIX: Handle async task failure
                if (t != null) {
                    LOG.severe("Filter correlation chart failed: " + t.getMessage());
                    // Reset filter state on failure
                    nmaController.setMatrixSelectionFilterJButtonState(false);
                    nmaController.getIsCorrelationMatrixFilteredMapByStruct().put(structure, false);
                } else {
                    correlationPanel1.getPlotFromPanel().getPrecomputedBuffersByStruct().keySet()
                            .removeIf(k -> k.equals(structure));
                    correlationPanel1.getPlotFromPanel().datasetChanged(new DatasetChangeEvent(this, null));
                }
                WindowManager.getDefault().invokeWhenUIReady(() -> updateButtonStates());
            });
        } else {
            // FIX: filterCorrelationChart returned null — filter cannot proceed.
            // Reset the button state we just set above.
            LOG.warning("filterCorrelationChart returned null for " + structure.getName()
                    + " — resetting filter state");
            nmaController.setMatrixSelectionFilterJButtonState(false);
            SwingUtilities.invokeLater(() -> updateButtonStates());
        }
    }//GEN-LAST:event_matrixSelectionFilterJButtonActionPerformed

    private Vector3f calculateCentroid(GlobalSelection selection, List<Vector3f> atomPositions) {
        Vector3f centroid = new Vector3f();
        int atomCount = 0;
        for (Residue r : selection.getResidues()) {
            for (Atom a : r.getAtoms()) {
                centroid.add(atomPositions.get(a.getId()));
                atomCount++;
            }
        }
        centroid.scale(1.0f / atomCount);
        return centroid;
    }

    private void findAndAddAtomsWithinDistance(Atom refAtom, Structure struct, Set<Residue> resSet, double distanceThreshold) {
        Vector3f refPosition = refAtom.getPosition();
        for (Atom atom : struct.getAllAtoms()) {
            if (!atom.getResidue().isBase20AminoAcid()) {
                continue;
            }

            double dist = Math.abs(VecmathUtils.distance(refPosition, struct.getCurrentAtomPositions().get(atom.getId())));
            if (dist <= distanceThreshold) {
                resSet.add(atom.getResidue());
            }
        }
    }

    private GlobalSelection createNewSelection(SelectionController ssc, Set<Residue> resSet, Structure struct) {
        GlobalSelection gs = new GlobalSelection(ssc.generateSelectionId(), "Residues of " + struct.getName());
        for (Residue res : resSet) {
            gs.select(res);
        }
        return gs;
    }

    private void resetJButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_resetJButtonActionPerformed
        Structure structure = nmaController.getSelectedStructure();

        nmaController.setMatrixSelectionFilterJButtonState(false);

        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(getSelectedStructure());
        if (nmaResult.isPresent()) {
            CorrelationDataset dataset = nmaController.getPrecomputedCorrelationDatasetByStruct(
                    nmaResult.get().getNMAs(), structure, nmaController.getComputedChainsForStructure(structure));

            SelectionController ssc = SelectionController.getDefault();
            if (ssc.getSelections().size() > 0) {
                nmaController.resetFilteredCorrelationChart(structure, dataset);
            }
        }

        // Update button states after reset
        // This will now disable the reset button since filtering is no longer active
        // and re-enable the matrix filter button if there's still an active selection
        SwingUtilities.invokeLater(() -> updateButtonStates());
    }//GEN-LAST:event_resetJButtonActionPerformed

    private void distanceCutoffJButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_distanceCutoffJButtonActionPerformed
        NMAController controller = NMAController.getDefault();
        SelectionController ssc = SelectionController.getDefault();

        // Verify we have exactly one active selection
        if (!hasExactlyOneActiveSelection()) {
            LOG.warning("Distance cutoff button pressed but don't have exactly one active selection");
            updateButtonStates();
            return;
        }

        // The cut-off works on the active structure, in its own geometry, and refuses as the matrix filter does when the
        // active selection holds none of its residues: another structure's residues and atoms never are references (no
        // alignment relates them)
        Structure struct = nmaController.getSelectedStructure();
        if (struct == null) {
            LOG.warning("Distance cutoff button pressed but no structure selected");
            updateButtonStates();
            return;
        }
        Set<Residue> own = nmaController.ownResiduesOfActiveSelections(struct);
        if (own.isEmpty()) {
            nmaController.showFilterActivationFeedback(struct, "The active selection holds no residue of " + struct.getName()
                    + ". Select residues of " + struct.getName() + " to use the distance cut-off.", false);
            updateButtonStates();
            return;
        }

        GlobalSelection activeSelection = ssc.getActiveSelections().get(0);

        // Deactivate the current selection before creating new one
        ssc.deactivateSelection(activeSelection);

        // The references are the selection's own atoms of the active structure: a residue of which only some atoms are
        // selected gives those atoms, not all of its own (getAtoms() would merge the structures' atoms by their ids)
        StructureSelection ownSelection = activeSelection.getStructureSelections().get(struct);
        Set<Atom> ownAtoms = ownSelection == null ? new HashSet<>() : ownSelection.getAllAtoms();
        Set<Residue> resSet = new HashSet<>();
        for (Atom selectedAtom : ownAtoms) {
            findAndAddAtomsWithinDistance(selectedAtom, struct, resSet,
                    nmaController.getCorrelationFilterDistanceSelectionSlider());
        }

        ssc.removeEmptySelections();
        GlobalSelection gs = createNewSelection(ssc, resSet, struct);
        ssc.addSelection("residues of " + struct.getName(), gs);
        hideRefusal();

        // Update button states after creating new selection
        SwingUtilities.invokeLater(() -> updateButtonStates());
    }//GEN-LAST:event_distanceCutoffJButtonActionPerformed

    private void distanceSelectionSliderStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_distanceSelectionSliderStateChanged
        int dist = (int) this.distanceSelectionSlider.getValue();
        nmaController.setCorrelationFilterDistanceSelectionSlider(dist);
        this.distanceThreshold.setText(String.format("%d", dist));
    }//GEN-LAST:event_distanceSelectionSliderStateChanged

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JLabel computedForChainsjLabel;
    private javax.swing.JToggleButton correlationSticksToggleButton;
    private cz.caver.nma.gui.correlation.CorrelationPanel correlationPanel1;
    private javax.swing.JButton distanceCutoffJButton;
    private javax.swing.JSlider distanceSelectionSlider;
    private javax.swing.JLabel distanceThreshold;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JButton matrixSelectionFilterJButton;
    private javax.swing.JButton resetJButton;
    // End of variables declaration//GEN-END:variables

    /**
     * Helper method to check if correlation data is available for the selected
     * structure
     */
    private boolean hasCorrelationData(Structure structure) {
        if (structure == null) {
            return false;
        }

        // FIX: Use the new method that resolves through the CURRENT NMAResult,
        // correctly finding datasets that were transferred after recomputation.
        // The old getCorrMapByStruct could miss the dataset when the NMAResult ID
        // changed from the transfer (e.g., ID 607 -> 608).
        return nmaController.hasCorrelationDataForCurrentNMA(structure);
    }

    /**
     * Helper method to check if there is EXACTLY ONE active selection. Both
     * buttons require exactly one active selection, not zero or multiple.
     */
    private boolean hasExactlyOneActiveSelection() {
        return selectionController != null && selectionController.getActiveSelectionCount() == 1;
    }

    /**
     * Helper method to check if filtering has been applied to the correlation
     * matrix
     */
    private boolean isFilteringActive(Structure structure) {
        if (structure == null) {
            return false;
        }
        Map<Structure, Boolean> filterMap = nmaController.getIsCorrelationMatrixFilteredMapByStruct();
        return filterMap != null && filterMap.containsKey(structure) && filterMap.get(structure);
    }

    /**
     * Updates the enabled state of all buttons based on current application
     * state. This is the single source of truth for button enabling logic.
     */

    private void correlationSticksToggleButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_correlationSticksToggleButtonActionPerformed
        java.util.Set<Structure> structures = nmaController.getSelectedStructuresFromFirst(); // every active structure, as the other two controls
        if (structures == null) {
            return;
        }

        new CorrelationSticksFlow(nmaController).apply(structures, nmaController.correlationSticksPressTurnsOn(structures),
                new CorrelationSticksFlow.Ui() {
            @Override
            public void refreshControls() {
                SwingUtilities.invokeLater(() -> updateButtonStates());
            }

            @Override
            public void setBusy(boolean busy) {
                correlationComputationRunning = busy;
                SwingUtilities.invokeLater(() -> updateButtonStates());
            }
        });
    }//GEN-LAST:event_correlationSticksToggleButtonActionPerformed

    private void updateButtonStates() {
        Structure selectedStructure = getSelectedStructure();
        boolean hasCorrelation = hasCorrelationData(selectedStructure);
        boolean hasExactlyOneActive = hasExactlyOneActiveSelection();
        boolean filteringActive = isFilteringActive(selectedStructure);

        // ADD THIS: Debug logging to track button state changes
        if (LOG.isLoggable(java.util.logging.Level.FINE)) {
            LOG.fine(String.format("updateButtonStates: hasCorrelation=%b, hasExactlyOneActive=%b, filteringActive=%b, activeCount=%d",
                    hasCorrelation, hasExactlyOneActive, filteringActive,
                    selectionController != null ? selectionController.getActiveSelectionCount() : -1));
        }

        // Distance cutoff button: needs correlation data AND exactly one active selection
        if (distanceCutoffJButton != null) {
            distanceCutoffJButton.setEnabled(hasCorrelation && hasExactlyOneActive);
        }

        // Matrix filter button: needs correlation data AND exactly one active selection
        // IMPORTANT: Should be disabled if no active selections
        if (matrixSelectionFilterJButton != null) {
            boolean shouldEnable = hasCorrelation && hasExactlyOneActive;
            matrixSelectionFilterJButton.setEnabled(shouldEnable);

            // ADD THIS: If we're disabling and it was selected, deselect it
            if (!shouldEnable && matrixSelectionFilterJButton.isSelected()) {
                matrixSelectionFilterJButton.setSelected(false);
            }
        }

        // Reset button: needs correlation data AND filtering must be active
        if (resetJButton != null) {
            resetJButton.setEnabled(hasCorrelation && filteringActive);
        }

        // Distance threshold label: always enabled when correlation data exists
        if (distanceThreshold != null) {
            distanceThreshold.setEnabled(hasCorrelation);
        }

        // Distance slider: needs correlation data AND exactly one active selection
        if (distanceSelectionSlider != null) {
            distanceSelectionSlider.setEnabled(hasCorrelation && hasExactlyOneActive);
        }
    }

    /**
     * Resets all container panels and updates GUI components. Updates the
     * "Computed for chain(s)" label to reflect current computation.
     */
    public void refreshGUI() {
        // window title with current structure is cleared
        setWindowTitle(null);

        Structure selectedStructure = getSelectedStructure();
        if (selectedStructure != null
                && nmaController.getLatestCompletedNMAResultByStructure(selectedStructure) != null) {

            StringBuilder sb = new StringBuilder();

            Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(selectedStructure);
            if (nmaResult.isPresent()) {
                // the shown matrix's own chains, once one was drawn; else the modes'
                List<String> shownChains = nmaController.getShownCorrelationChains(selectedStructure);
                List<String> computedForChainList = shownChains != null && !shownChains.isEmpty()
                        ? shownChains : nmaResult.get().getNMAs().getComputedForChainList();

                if (computedForChainList != null && !computedForChainList.isEmpty()) {
                    // Join chains with comma separator
                    computedForChainList.forEach(s -> sb.append(s).append(", "));
                    // Remove trailing comma and space
                    sb.setLength(sb.length() - 2);

                    // Update label on EDT
                    final String chainText = sb.toString();
                    if (SwingUtilities.isEventDispatchThread()) {
                        computedForChainsjLabel.setText(chainText);
                    } else {
                        SwingUtilities.invokeLater(() -> computedForChainsjLabel.setText(chainText));
                    }

                    LOG.info("Updated chain label to: " + chainText);
                } else {
                    computedForChainsjLabel.setText("");
                }
            }
        } else {
            computedForChainsjLabel.setText("");
        }

        // Update button states based on current state
        updateButtonStates();

        revalidate();
        repaint();
    }

    /**
     * Sets the channel computation's window GUI enabled/disabled. Now delegates
     * to updateButtonStates() for consistent behavior.
     *
     * @param enabled - deprecated parameter, kept for backward compatibility
     */
    public void setGUIEnabled(boolean enabled) {
        // Always update based on actual current state, not the parameter
        updateButtonStates();

        if (correlationPanel1 != null) {
            correlationPanel1.repaint();
        }
    }

    /**
     * @deprecated Use updateButtonStates() directly instead
     */
    private void setSelectionGUIEnabled(boolean enabled) {
        // This method is now deprecated - just delegate to updateButtonStates
        updateButtonStates();
    }

    /**
     * Returns currently selected structure for channel computation.
     *
     * @return
     */
    private Structure getSelectedStructure() {
        if (structureController != null) {
            if (structureController.getActiveStructureCount() != 1) {
                return null;
            }
            return structureController.getFirstActiveStructure();
        } else {
            return Lookup.getDefault().lookup(StructureController.class).getFirstActiveStructure();
        }
    }

    public CorrelationPanel getCorrelationPanel1() {
        return correlationPanel1;
    }

    public void refreshCorrelationPanel() {
        correlationPanel1.repaint();
    }

    @Override
    public void onCorrelationsComputed(Structure structure) {
        refreshGUI();
        // Explicitly update after correlation computation
        SwingUtilities.invokeLater(() -> updateButtonStates());
    }

    @Override
    public void onCorrelationThresholdChanged() {
        // May need to update button states if threshold affects availability
        SwingUtilities.invokeLater(() -> updateButtonStates());
    }

    @Override
    public void onCorrelationSticksChanged(Structure structure) {
        java.util.Set<Structure> s = nmaController.getSelectedStructuresFromFirst(); // the sticks toggle now, over every active structure, in the same pass as the other two controls; the rest after
        correlationSticksToggleButton.setSelected(nmaController.shouldCorrelationToggleShowOn(s));
        correlationSticksToggleButton.setEnabled(s != null && s.stream().anyMatch(x -> nmaController.getLatestCompletedNMAResultByStructure(x).isPresent()) && s.stream().noneMatch(nmaController::isCorrelationComputationActive));
        SwingUtilities.invokeLater(() -> updateButtonStates());
    }

    @Override
    public void structureAdded(StructureEvent e) {
        refresh();
        updateButtonStates();
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        refresh();
        updateButtonStates();
    }

    @Override
    public void structureChanged(StructureEvent e) {
        Structure structure = getSelectedStructure();
        if (structure == null) {
            setWindowTitle(null);
        } else {
            setWindowTitle(structure.getName());
        }
        refresh();
        updateButtonStates();
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        if (!isOpened()) {
            return;
        }

        refresh();
        // Explicitly update button states when structure becomes active
        SwingUtilities.invokeLater(() -> updateButtonStates());
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        refresh();
        // Immediately update button states when structure is deactivated
        // This should disable all buttons since no valid structure is selected
        updateButtonStates();

        // Also clear any filtering state
        SwingUtilities.invokeLater(() -> {
            if (matrixSelectionFilterJButton != null && matrixSelectionFilterJButton.isSelected()) {
                matrixSelectionFilterJButton.setSelected(false);
                nmaController.setMatrixSelectionFilterJButtonState(false);
            }
        });
    }

    @Override
    public void activeSelectionsAdded(Collection<GlobalSelection> selections) {
        // Use invokeLater to ensure selection state is fully updated before checking
        // An activated selection never filters again: the filtered view keeps the set it was made from until Reset
        SwingUtilities.invokeLater(() -> updateButtonStates());
    }

    @Override
    public void activeSelectionsRemoved(Collection<GlobalSelection> selections) {
        // When selections are deactivated, immediately update button states
        // This ensures buttons are disabled when no active selections remain

        // Use invokeLater to ensure selection state is fully updated before checking
        SwingUtilities.invokeLater(() -> {
            updateButtonStates();

            // Additional check: if no active selections and filtering is on, turn it off
            Structure structure = nmaController.getSelectedStructure();
            if (!hasExactlyOneActiveSelection() && isFilteringActive(structure)) {
                nmaController.setMatrixSelectionFilterJButtonState(false);
                // Filtering should be cleared when no selection is active
            }
        });
    }

    @Override
    public void selectionAdded(GlobalSelection selection) {
        // Simply update button states - no need for the isSelectionBeingAdded flag
        SwingUtilities.invokeLater(() -> updateButtonStates());
    }

    @Override
    public void selectionRemoved(GlobalSelection selection) {
        SwingUtilities.invokeLater(() -> updateButtonStates());
    }

    @Override
    public void selectionPropertiesChanged(GlobalSelection selection) {
        SwingUtilities.invokeLater(() -> updateButtonStates());
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onWorkspaceSaveStarted() {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onWorkspaceSaveFinished() {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onWorkspaceLoadFinished() {
        loading = false;

        // Restore slider value
        distanceSelectionSlider.setValue(nmaController.getCorrelationFilterDistanceSelectionSlider());

        // Restore matrix filter button state
        matrixSelectionFilterJButton.setSelected(nmaController.isMatrixSelectionFilterJButtonState());

        // Update button enabled states after workspace load
        SwingUtilities.invokeLater(() -> updateButtonStates());
    }

    @Override
    public void onWorkspaceLoadStarted() {
        loading = true;
    }
}
