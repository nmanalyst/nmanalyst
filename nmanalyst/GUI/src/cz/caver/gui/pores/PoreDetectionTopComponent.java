package cz.caver.gui.pores;

import algorithms.triangulation.VoronoiDiagram;
import caver.CalculationSettings;
import caver.api.MovingAtomsFromMemory;
import chemistry.pdb.SnapId;
import com.caversoft.caverapi.caver3.api.Caver3;
import com.caversoft.caverapi.caver3.api.Caver3CalculationSettingsBuilder;
import com.caversoft.caverapi.caver3.api.Caver3Params;
import com.caversoft.caverapi.caver3.api.MultipleFrameProvider;
import com.caversoft.color.Color;
import com.caversoft.configuration.Configuration;
import com.caversoft.log.Log;
import com.caversoft.sites.Site;
import com.caversoft.sites.SiteController;
import com.caversoft.sites.SiteSource;
import com.caversoft.structure.Structure;
import com.caversoft.structure.boundingbox.StructureBoundingBox;
import com.caversoft.structure.boundingbox.StructureOOBoundingBox;
import com.caversoft.structure.boundingbox.StructureOOBoundingBoxController;
import com.caversoft.structure.controller.StructureActivityListener;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.primary.Atom;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.gui.TunnelDialogsHelper;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.caver2.math.Distance;
import cz.caver.caver2.math.VectorMath;
import cz.caver.controller.algorithm.pore.PoreComputation;
import cz.caver.controller.algorithm.pore.PoreComputationParams;
import cz.caver.controller.devel.DebugSphereManager;
import cz.caver.controller.gizmo.Gizmo;
import cz.caver.controller.gizmo.GizmoController;
import cz.caver.controller.gizmo.GizmoEvent;
import cz.caver.controller.gizmo.GizmoEventListener;
import cz.caver.controller.labeling.CustomLabelingController;
import cz.caver.controller.labeling.CustomPointLabel;
import cz.caver.gui.functions.Functions;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.StructureRenderingType;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.strategy.PoreAxisStrategy;
import cz.caver.renderer.strategy.deprecated.BoundingBoxStrategy;
import cz.caver.renderer.strategy.deprecated.TestingLineStrategy;
import geometry.primitives.Point;
import java.awt.Dimension;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import javax.swing.JSpinner;
import javax.swing.JSpinner.NumberEditor;
import javax.swing.SpinnerNumberModel;
import javax.swing.text.JTextComponent;
import javax.swing.text.NumberFormatter;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReferences;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.util.RequestProcessor;
import org.openide.util.actions.SystemAction;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * Pore computation dialog.
 */
@ConvertAsProperties(dtd = "-//cz.caver.gui.pores//Pore//EN", autostore = false)
@TopComponent.Description(preferredID = "PoreDetectionTopComponent", iconBase = "resources/pores.png",
        persistenceType = TopComponent.PERSISTENCE_ALWAYS)
//@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 11)
//@ActionID(category = "Window", id = "cz.caver.gui.pores.PoreDetectionTopComponent")
@ActionReferences({ //@ActionReference(path = "Menu/Pore", position = 30),
//@ActionReference(path = "Toolbars/Computation", position = 30)
})
//@TopComponent.OpenActionRegistration(displayName = "#CTL_PoreDetectionAction", preferredID = "PoreDetectionTopComponent")
@Messages({
    "CTL_PoreDetectionAction=Pore Computation",
    "CTL_PoreDetectionTopComponent=Pore Computation",
    "HINT_PoreDetectionTopComponent=Controls pore computation"
})
public final class PoreDetectionTopComponent extends TopComponent implements StructureListener, StructureActivityListener, GizmoEventListener {

    private Log log = new Log(PoreDetectionTopComponent.class);
    
    private final StructureController structureController;
    private final CustomLabelingController customLabelingController;
    private final GizmoController gizmoController;
    private final RenderManager renderManager;
    //private PoreService poreService;
    /**
     * Programmatic change of absolute position spinners.
     */
    private boolean programmaticPositionChange;
    private Map<Structure, Gizmo> startGizmos = new HashMap<>();
    private Map<Structure, Gizmo> endGizmos = new HashMap<>();
    private Structure structure;
    private VoronoiDiagram voronoiDiagram;
    private boolean showSuggestions = true;
    private boolean suggestionPerformed = false;

    public PoreDetectionTopComponent() {
        initComponents();

        resetToDefaultButton.setVisible(false);

        setName(Bundle.CTL_PoreDetectionTopComponent());
        setToolTipText(Bundle.HINT_PoreDetectionTopComponent());
        //putClientProperty(TopComponent.PROP_DRAGGING_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_MAXIMIZATION_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_SLIDING_DISABLED, Boolean.TRUE);
        //putClientProperty(TopComponent.PROP_UNDOCKING_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_KEEP_PREFERRED_SIZE_WHEN_SLIDED_IN, Boolean.TRUE);

        structureController = Lookup.getDefault().lookup(StructureController.class);
        gizmoController = Lookup.getDefault().lookup(GizmoController.class);
        renderManager = Lookup.getDefault().lookup(RenderManager.class);
        customLabelingController = Lookup.getDefault().lookup(CustomLabelingController.class);

        programmaticPositionChange = false;

        init();
        setupSpinners();
        refresh();

        //this.servicePanel.setVisible(false);
        //this.jButton1.setVisible(false);
        this.setGUIState(false);

        computePoresAdditionalButton.setVisible(false);
        servicePanel.setVisible(false);
        matejsPanel.setVisible(false);
        andrejsPanel.setVisible(false);
        // 2oan
        //this.setStartAbsolutePosition(new Vector3f(-41.09f, -7.84f, 31.43f));
        //this.setEndAbsolutePosition(new Vector3f(-95.54f, 41.67f, 86.77f));

        this.setMinimumSize(new Dimension(470, 0));
        this.setPreferredSize(new Dimension(530, 0));
    }

    @Override
    protected void componentOpened() {
        super.componentOpened();
        SystemAction.get(PoreDetectionToggleAction.class).setBooleanState(true);
        refresh();
    }

    @Override
    protected void componentClosed() {
        super.componentClosed();
        SystemAction.get(PoreDetectionToggleAction.class).setBooleanState(false);
    }

    private void init() {
        // register render strategies
        renderManager.registerRenderingStrategy(
                StructureRenderingType.STRUCTURE_TEST, new TestingLineStrategy(8));
        renderManager.registerRenderingStrategy(
                StructureRenderingType.STRUCTURE_BOUNDING_BOX, new BoundingBoxStrategy());
        // register listeners
        gizmoController.addListener(this);
        structureController.addStructureListener(this);
        structureController.addStructureActivityListener(this);
    }

    private void estimateStartPositions(Structure structure) {
        StructureOOBoundingBoxController bbController = Lookup.getDefault().lookup(StructureOOBoundingBoxController.class);

        if (bbController.getOoBoundingBox(structure) == null) {
            bbController.setOoBoundingBox(structure, new StructureOOBoundingBox(structure.getAllAtoms()));
        }

        StructureOOBoundingBox bb = bbController.getOoBoundingBox(structure);

        float width = bb.getWidth();
        float height = bb.getHeight();
        float depth = bb.getDepth();

        Vector3f startPosition = bb.getCenter();
        Vector3f endPosition = bb.getCenter();

        if (width > height) {
            if (width > depth) {
                // largest id WIDTH
                startPosition = VectorMath.plus(StructureOOBoundingBox.mult(new Vector3f(-width / 2, 0, 0), bb.getMatrix()), startPosition);
                endPosition = VectorMath.plus(StructureOOBoundingBox.mult(new Vector3f(width / 2, 0, 0), bb.getMatrix()), endPosition);
            } else {
                // largets is DEPTH
                startPosition = VectorMath.plus(StructureOOBoundingBox.mult(new Vector3f(0, -depth / 2, 0), bb.getMatrix()), startPosition);
                endPosition = VectorMath.plus(StructureOOBoundingBox.mult(new Vector3f(0, depth / 2, 0), bb.getMatrix()), endPosition);
            }
        } else {
            if (depth > height) {
                // largets is DEPTH
                startPosition = VectorMath.plus(StructureOOBoundingBox.mult(new Vector3f(0, -depth / 2, 0), bb.getMatrix()), startPosition);
                endPosition = VectorMath.plus(StructureOOBoundingBox.mult(new Vector3f(0, depth / 2, 0), bb.getMatrix()), endPosition);
            } else {
                // largets id HEIGHT
                startPosition = VectorMath.plus(StructureOOBoundingBox.mult(new Vector3f(0, 0, -height / 2), bb.getMatrix()), startPosition);
                endPosition = VectorMath.plus(StructureOOBoundingBox.mult(new Vector3f(0, 0, height / 2), bb.getMatrix()), endPosition);
            }
        }

        this.setStartAbsolutePosition(startPosition);
        this.setEndAbsolutePosition(endPosition);

        if (this.startGizmos.get(structure) != null) {
            this.startGizmos.get(structure).setStartingRotation(bb.getMatrix());
        }

        if (this.endGizmos.get(structure) != null) {
            this.endGizmos.get(structure).setStartingRotation(bb.getMatrix());
        }
    }

    private void setWindowTitle(final String title) {
        WindowManager.getDefault().invokeWhenUIReady(new Runnable() {
            @Override
            public void run() {
                if (title == null) {
                    setName(cz.caver.gui.pores.Bundle.CTL_PoreDetectionTopComponent());
                } else {
                    setName(cz.caver.gui.pores.Bundle.CTL_PoreDetectionTopComponent() + " (" + title + ")");
                }
            }
        });
    }

    private void createGizmos() {
        if (gizmoController.getStructureGizmos(structure) == null) {
            // create 2 gizmos for start and end point
            //this.gizmoController.removeAllGizmos(structure);
            this.startGizmos.put(structure, new Gizmo(getStartAbsolutePosition(), Gizmo.Type.PORE));
            this.startGizmos.get(structure).setVisible(showGizmoCheckBox.isSelected());
            this.startGizmos.get(structure).setActive(showGizmoCheckBox.isSelected());
            this.gizmoController.addGizmoToStructure(structure, startGizmos.get(structure));
            
            this.endGizmos.put(structure, new Gizmo(getEndAbsolutePosition(), Gizmo.Type.PORE));
            this.endGizmos.get(structure).setVisible(showGizmoCheckBox.isSelected());
            this.endGizmos.get(structure).setActive(showGizmoCheckBox.isSelected());
            this.gizmoController.addGizmoToStructure(structure, endGizmos.get(structure));
        }
    }

    private void updateGizmos() {
        gizmoController.setVisibleGizmosOfType(Gizmo.Type.PORE, showGizmoCheckBox.isSelected());
        RenderingRefresher.requestRefresh();
    }

    private void updateSpinners() {
        Gizmo startGizmo = startGizmos.get(structure);
        Gizmo endGizmo = endGizmos.get(structure);

        if (startGizmo == null || endGizmo == null) {
            return;
        }

        setStartAbsolutePosition(startGizmo.getCenter());
        setEndAbsolutePosition(endGizmo.getCenter());
    }

    private void refresh() {
        // if single structure is selected
        if (structureController.getActiveStructures().size() > 0) {
            // creating gizmos
            structure = structureController.getFirstActiveStructure();

            setWindowTitle(structure.toString());

            createGizmos();
            updateSpinners();
            //updateGizmos();
            updateSuggestedPoreAxis();

            setGUIState(true);
        } else {
            setWindowTitle(null);

            setGUIState(false);
        }
    }

    /**
     * Allows other components to choose structure for channel computation.
     *
     * @param structure
     */
//    public void setStructure(Structure structure) {
//        structureComboBoxModel.setSelectedItem(structure);
//    }
    private List<Site> getPointsOfInterest(Structure structure) {
        List<Site> sites = new ArrayList<>();

        Site bs = new Site(/*0, */structure, SiteSource.CUSTOM);
        bs.setPosition(this.getStartAbsolutePosition());
        sites.add(bs);

        bs = new Site(/*0, */structure, SiteSource.CUSTOM);
        bs.setPosition(this.getEndAbsolutePosition());
        sites.add(bs);

        return sites;
    }

    private float computeShellRadius(List<Site> sites) {
        float totalDist = 0;
        for (int i = 1; i < sites.size(); i++) {
            totalDist += Distance.dist(sites.get(i - 1).getPosition(), sites.get(i).getPosition());
        }

        totalDist /= (sites.size() * 2);

        return totalDist;
    }

    /**
     * Checks if all sites are unique.
     *
     * @param sites
     * @return
     */
    private boolean checkSites(List<Site> sites) {
        // minimum distance among 2 sites
        float threshold = 2;

        for (int i = sites.size() - 1; i > 0; i--) {
            for (int j = i - 1; j >= 0; j--) {
                if (sites.get(i).getPosition().equals(sites.get(j).getPosition())
                        || Distance.dist(sites.get(i).getPosition(), sites.get(j).getPosition()) < threshold) {
                    return false;
                }
            }
        }

        return true;
    }

    /**
     *
     */
    private void runComputation() {
        final Structure cs = structureController.getFirstActiveStructure();

        List<Site> sites = getPointsOfInterest(cs);

        if (!checkSites(sites)) {
            TunnelDialogsHelper.sitesTooClose();
            return;
        }

        // according to the distance of bindingsites determine the shell radius parameter
        float shellRadius = computeShellRadius(sites);
        Caver3Params params = new Caver3Params();

        params.setShellDepth(3f);
        params.setShellRadius(shellRadius);
        params.setMinProbeRadius(0.9f);
        params.setApproximationNumber(1);
        params.setIncludedResidueTypes(new HashSet<>());
        params.getIncludedResidueTypes().add("AA");
        params.setExcludedResidueTypes(new HashSet<>());
        params.getExcludedResidueTypes().add("HOH");

        this.setGUIState(false);

        Functions.computePores(sites, params);
    }

    private void updateStartPosition(Vector3f position) {
        if (this.startGizmos.get(structure) != null) {
            this.startGizmos.get(structure).setCenter(position);
        }
        updateSuggestedPoreAxis();
        RenderingRefresher.requestRefresh();
    }

    private void updateEndPosition(Vector3f position) {
        if (this.endGizmos.get(structure) != null) {
            this.endGizmos.get(structure).setCenter(position);
        }
        updateSuggestedPoreAxis();
        RenderingRefresher.requestRefresh();
    }

    /**
     * Returns currently set binding site's absolute position.
     *
     * @return absolute position coordinates
     */
    private Vector3f getStartAbsolutePosition() {
        return new Vector3f((Float) xCoordSpinner.getValue(), (Float) yCoordSpinner.getValue(), (Float) zCoordSpinner.getValue());
    }

    private Vector3f getEndAbsolutePosition() {
        return new Vector3f((Float) xCoordSpinner1.getValue(), (Float) yCoordSpinner1.getValue(), (Float) zCoordSpinner1.getValue());
    }

    /**
     * Sets the starting point's absolute position.
     *
     * @param position given position.
     */
    private void setStartAbsolutePosition(Vector3f position) {
        programmaticPositionChange = true;
        xCoordSpinner.setValue(position.x);
        yCoordSpinner.setValue(position.y);
        zCoordSpinner.setValue(position.z);

        if (this.startGizmos.get(structure) != null) {
            this.startGizmos.get(structure).setCenter(position);
        }

        updateSuggestedPoreAxis();

        RenderingRefresher.requestRefresh();

        programmaticPositionChange = false;
    }

    private void setEndAbsolutePosition(Vector3f position) {
        programmaticPositionChange = true;
        xCoordSpinner1.setValue(position.x);
        yCoordSpinner1.setValue(position.y);
        zCoordSpinner1.setValue(position.z);

        if (this.endGizmos.get(structure) != null) {
            this.endGizmos.get(structure).setCenter(position);
        }

        updateSuggestedPoreAxis();

        RenderingRefresher.requestRefresh();

        programmaticPositionChange = false;
    }

    /**
     * Resets starting point's absolute position.
     */
    private void resetStartAbsolutePosition() {
        xCoordSpinner.setValue(0f);
        yCoordSpinner.setValue(0f);
        zCoordSpinner.setValue(0f);
    }

    private void resetEndAbsolutePosition() {
        xCoordSpinner1.setValue(0f);
        yCoordSpinner1.setValue(0f);
        zCoordSpinner1.setValue(0f);
    }

    /**
     * Sets the channel computation's window GUI enabled/disabled.
     *
     * @param enabled
     */
    public void setGUIState(boolean enabled) {
        showGizmoCheckBox.setEnabled(enabled);

        xCoordLabel.setEnabled(enabled);
        yCoordLabel.setEnabled(enabled);
        zCoordLabel.setEnabled(enabled);
        xCoordSpinner.setEnabled(enabled);
        yCoordSpinner.setEnabled(enabled);
        zCoordSpinner.setEnabled(enabled);

        xCoordLabel1.setEnabled(enabled);
        yCoordLabel1.setEnabled(enabled);
        zCoordLabel1.setEnabled(enabled);
        xCoordSpinner1.setEnabled(enabled);
        yCoordSpinner1.setEnabled(enabled);
        zCoordSpinner1.setEnabled(enabled);

        computePoresAdditionalButton.setEnabled(enabled);

        computationIncludedItemsPanel.setGUIEnabled(enabled);

        suggestButton.setEnabled(enabled);
        computePoreButton.setEnabled(enabled);
        suggestAxisButton.setEnabled(enabled);
        showSuggestedAxisCheckBox.setEnabled(enabled);
        
        employSymmetryCheckBox.setEnabled(enabled);
    }

    /**
     * Adds focus listener selecting all text on focus gain to given spinner.
     *
     * @param spinner
     */
    private void addFocusListener(final JSpinner spinner) {
        ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField().addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                // a trick I found on JavaRanch.com, without this, some components don't honor selectAll
                JTextComponent component = (JTextComponent) ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField();
                component.setText(component.getText());
                component.selectAll();
            }
        });
    }

    private void setupSpinners() {
        NumberEditor xEditor = new JSpinner.NumberEditor(xCoordSpinner, "0.00");
        xCoordSpinner.setEditor(xEditor);
        ((JSpinner.DefaultEditor) xCoordSpinner.getEditor()).getTextField().setText("0.00");
        enableImmediateValidation(xCoordSpinner);

        NumberEditor yEditor = new JSpinner.NumberEditor(yCoordSpinner, "0.00");
        yCoordSpinner.setEditor(yEditor);
        ((JSpinner.DefaultEditor) yCoordSpinner.getEditor()).getTextField().setText("0.00");
        enableImmediateValidation(yCoordSpinner);

        NumberEditor zEditor = new JSpinner.NumberEditor(zCoordSpinner, "0.00");
        zCoordSpinner.setEditor(zEditor);
        ((JSpinner.DefaultEditor) zCoordSpinner.getEditor()).getTextField().setText("0.00");
        enableImmediateValidation(zCoordSpinner);

        NumberEditor x1Editor = new JSpinner.NumberEditor(xCoordSpinner1, "0.00");
        xCoordSpinner1.setEditor(x1Editor);
        ((JSpinner.DefaultEditor) xCoordSpinner1.getEditor()).getTextField().setText("0.00");
        enableImmediateValidation(xCoordSpinner1);

        NumberEditor y1Editor = new JSpinner.NumberEditor(yCoordSpinner1, "0.00");
        yCoordSpinner1.setEditor(y1Editor);
        ((JSpinner.DefaultEditor) yCoordSpinner1.getEditor()).getTextField().setText("0.00");
        enableImmediateValidation(yCoordSpinner1);

        NumberEditor z1Editor = new JSpinner.NumberEditor(zCoordSpinner1, "0.00");
        zCoordSpinner1.setEditor(z1Editor);
        ((JSpinner.DefaultEditor) zCoordSpinner1.getEditor()).getTextField().setText("0.00");
        enableImmediateValidation(zCoordSpinner1);

        //enableImmediateValidation(approximationNumberCombo);
        addFocusListener(xCoordSpinner);
        addFocusListener(yCoordSpinner);
        addFocusListener(zCoordSpinner);
        addFocusListener(xCoordSpinner1);
        addFocusListener(yCoordSpinner1);
        addFocusListener(zCoordSpinner1);
    }

    @Override
    public void structureAdded(StructureEvent e) {
        WindowManager.getDefault().invokeWhenUIReady(new Runnable() {
            @Override
            public void run() {
                if (PoreDetectionTopComponent.this.isVisible() && PoreDetectionTopComponent.this.isOpened()) {
                    computationIncludedItemsPanel.refreshResidueTypeItems();

                    PoreDetectionTopComponent.this.setGUIState(!structureController.getStructures().isEmpty());
                }
            }
        });

        refresh();
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        startGizmos.remove(e.getStructure());
        endGizmos.remove(e.getStructure());
        WindowManager.getDefault().invokeWhenUIReady(new Runnable() {
            @Override
            public void run() {
                setGUIState(!structureController.getStructures().isEmpty());
            }
        });

        refresh();
    }

    @Override
    public void structureChanged(StructureEvent e) {
        refresh();
    }

    /**
     * This method is called from within the constructor to initialize the form. WARNING: Do NOT modify this code. The content of
     * this method is always regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        startingPointButtonGroup = new javax.swing.ButtonGroup();
        channelComputationTypeButtonGroup = new javax.swing.ButtonGroup();
        jScrollPane1 = new javax.swing.JScrollPane();
        jScrollPane2 = new javax.swing.JScrollPane();
        jPanelContainer = new javax.swing.JPanel();
        startingPointPanel = new javax.swing.JPanel();
        jPanel1 = new javax.swing.JPanel();
        xCoordLabel = new javax.swing.JLabel();
        xCoordSpinner = new javax.swing.JSpinner();
        yCoordSpinner = new javax.swing.JSpinner();
        yCoordLabel = new javax.swing.JLabel();
        zCoordLabel = new javax.swing.JLabel();
        zCoordSpinner = new javax.swing.JSpinner();
        jPanel2 = new javax.swing.JPanel();
        xCoordLabel1 = new javax.swing.JLabel();
        xCoordSpinner1 = new javax.swing.JSpinner();
        yCoordSpinner1 = new javax.swing.JSpinner();
        yCoordLabel1 = new javax.swing.JLabel();
        zCoordLabel1 = new javax.swing.JLabel();
        zCoordSpinner1 = new javax.swing.JSpinner();
        suggestAxisButton = new javax.swing.JButton();
        showSuggestedAxisCheckBox = new javax.swing.JCheckBox();
        showGizmoCheckBox = new javax.swing.JCheckBox();
        channelSettingsPanel = new javax.swing.JPanel();
        computationIncludedItemsPanel = new cz.caver.gui.controls.ComputationIncludedItemsPanel();
        employSymmetryCheckBox = new javax.swing.JCheckBox();
        computePoreButton = new javax.swing.JButton();
        computePoresAdditionalButton = new javax.swing.JButton();
        servicePanel = new javax.swing.JPanel();
        showBBCheckBox = new javax.swing.JCheckBox();
        computeChannelsButton = new javax.swing.JButton();
        resetToDefaultButton = new javax.swing.JButton();
        matejsPanel = new javax.swing.JPanel();
        samplingLabel = new javax.swing.JLabel();
        samplingSpinner = new javax.swing.JSpinner();
        generateAtomsSetsCheckbox = new javax.swing.JCheckBox();
        suggestButton = new javax.swing.JButton();
        pointInPlaneButton = new javax.swing.JButton();
        andrejsPanel = new javax.swing.JPanel();
        jButton2 = new javax.swing.JButton();
        jButton3 = new javax.swing.JButton();
        computePoresButton1 = new javax.swing.JButton();

        jPanelContainer.setPreferredSize(new java.awt.Dimension(429, 490));

        startingPointPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createEtchedBorder(), org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.startingPointPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11), Color.CAVER_DARK_BLUE)); // NOI18N

        jPanel1.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.jPanel1.border.title"))); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(xCoordLabel, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.xCoordLabel.text")); // NOI18N

        xCoordSpinner.setModel(new javax.swing.SpinnerNumberModel(0.0f, null, null, 0.1f));
        xCoordSpinner.setMaximumSize(new java.awt.Dimension(35, 20));
        xCoordSpinner.setMinimumSize(new java.awt.Dimension(35, 20));
        xCoordSpinner.setPreferredSize(new java.awt.Dimension(45, 20));
        xCoordSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                xCoordSpinnerStateChanged(evt);
            }
        });

        yCoordSpinner.setModel(new javax.swing.SpinnerNumberModel(0.0f, null, null, 0.1f));
        yCoordSpinner.setMaximumSize(new java.awt.Dimension(35, 20));
        yCoordSpinner.setMinimumSize(new java.awt.Dimension(35, 20));
        yCoordSpinner.setPreferredSize(new java.awt.Dimension(35, 20));
        yCoordSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                yCoordSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(yCoordLabel, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.yCoordLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(zCoordLabel, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.zCoordLabel.text")); // NOI18N

        zCoordSpinner.setModel(new javax.swing.SpinnerNumberModel(0.0f, null, null, 0.1f));
        zCoordSpinner.setMaximumSize(new java.awt.Dimension(35, 20));
        zCoordSpinner.setMinimumSize(new java.awt.Dimension(35, 20));
        zCoordSpinner.setPreferredSize(new java.awt.Dimension(35, 20));
        zCoordSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                zCoordSpinnerStateChanged(evt);
            }
        });

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addComponent(xCoordLabel)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(xCoordSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 80, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(yCoordLabel)
                .addGap(2, 2, 2)
                .addComponent(yCoordSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 80, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(zCoordLabel)
                .addGap(2, 2, 2)
                .addComponent(zCoordSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 80, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(xCoordLabel)
                    .addComponent(yCoordLabel)
                    .addComponent(yCoordSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(zCoordLabel)
                    .addComponent(zCoordSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(xCoordSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(5, 5, 5))
        );

        jPanel2.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.jPanel2.border.title"))); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(xCoordLabel1, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.xCoordLabel1.text")); // NOI18N

        xCoordSpinner1.setModel(new javax.swing.SpinnerNumberModel(0.0f, null, null, 0.1f));
        xCoordSpinner1.setMaximumSize(new java.awt.Dimension(35, 20));
        xCoordSpinner1.setMinimumSize(new java.awt.Dimension(35, 20));
        xCoordSpinner1.setPreferredSize(new java.awt.Dimension(45, 20));
        xCoordSpinner1.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                xCoordSpinner1StateChanged(evt);
            }
        });

        yCoordSpinner1.setModel(new javax.swing.SpinnerNumberModel(0.0f, null, null, 0.1f));
        yCoordSpinner1.setMaximumSize(new java.awt.Dimension(35, 20));
        yCoordSpinner1.setMinimumSize(new java.awt.Dimension(35, 20));
        yCoordSpinner1.setPreferredSize(new java.awt.Dimension(35, 20));
        yCoordSpinner1.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                yCoordSpinner1StateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(yCoordLabel1, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.yCoordLabel1.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(zCoordLabel1, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.zCoordLabel1.text")); // NOI18N

        zCoordSpinner1.setModel(new javax.swing.SpinnerNumberModel(0.0f, null, null, 0.1f));
        zCoordSpinner1.setMaximumSize(new java.awt.Dimension(35, 20));
        zCoordSpinner1.setMinimumSize(new java.awt.Dimension(35, 20));
        zCoordSpinner1.setPreferredSize(new java.awt.Dimension(35, 20));
        zCoordSpinner1.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                zCoordSpinner1StateChanged(evt);
            }
        });

        javax.swing.GroupLayout jPanel2Layout = new javax.swing.GroupLayout(jPanel2);
        jPanel2.setLayout(jPanel2Layout);
        jPanel2Layout.setHorizontalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addComponent(xCoordLabel1)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(xCoordSpinner1, javax.swing.GroupLayout.PREFERRED_SIZE, 80, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(yCoordLabel1)
                .addGap(2, 2, 2)
                .addComponent(yCoordSpinner1, javax.swing.GroupLayout.PREFERRED_SIZE, 80, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(zCoordLabel1)
                .addGap(2, 2, 2)
                .addComponent(zCoordSpinner1, javax.swing.GroupLayout.PREFERRED_SIZE, 80, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel2Layout.setVerticalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(xCoordLabel1)
                    .addComponent(yCoordLabel1)
                    .addComponent(yCoordSpinner1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(zCoordLabel1)
                    .addComponent(zCoordSpinner1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(xCoordSpinner1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(5, 5, 5))
        );

        suggestAxisButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(suggestAxisButton, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.suggestAxisButton.text")); // NOI18N
        suggestAxisButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                suggestAxisButtonActionPerformed(evt);
            }
        });

        showSuggestedAxisCheckBox.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(showSuggestedAxisCheckBox, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.showSuggestedAxisCheckBox.text")); // NOI18N
        showSuggestedAxisCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                showSuggestedAxisCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(showGizmoCheckBox, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.showGizmoCheckBox.text")); // NOI18N
        showGizmoCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                showGizmoCheckBoxActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout startingPointPanelLayout = new javax.swing.GroupLayout(startingPointPanel);
        startingPointPanel.setLayout(startingPointPanelLayout);
        startingPointPanelLayout.setHorizontalGroup(
            startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(startingPointPanelLayout.createSequentialGroup()
                .addGap(4, 4, 4)
                .addGroup(startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(startingPointPanelLayout.createSequentialGroup()
                        .addGroup(startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(jPanel2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addGap(5, 5, 5))
                    .addGroup(startingPointPanelLayout.createSequentialGroup()
                        .addComponent(suggestAxisButton, javax.swing.GroupLayout.PREFERRED_SIZE, 137, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(showSuggestedAxisCheckBox)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(showGizmoCheckBox)
                        .addGap(0, 0, Short.MAX_VALUE))))
        );
        startingPointPanelLayout.setVerticalGroup(
            startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(startingPointPanelLayout.createSequentialGroup()
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(5, 5, 5)
                .addGroup(startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(suggestAxisButton)
                    .addComponent(showSuggestedAxisCheckBox)
                    .addComponent(showGizmoCheckBox))
                .addGap(5, 5, 5))
        );

        channelSettingsPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createEtchedBorder(), org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.channelSettingsPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11), Color.CAVER_DARK_BLUE)); // NOI18N

        employSymmetryCheckBox.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(employSymmetryCheckBox, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.employSymmetryCheckBox.text")); // NOI18N

        javax.swing.GroupLayout channelSettingsPanelLayout = new javax.swing.GroupLayout(channelSettingsPanel);
        channelSettingsPanel.setLayout(channelSettingsPanelLayout);
        channelSettingsPanelLayout.setHorizontalGroup(
            channelSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(computationIncludedItemsPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addGroup(channelSettingsPanelLayout.createSequentialGroup()
                .addGap(10, 10, 10)
                .addComponent(employSymmetryCheckBox)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        channelSettingsPanelLayout.setVerticalGroup(
            channelSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(channelSettingsPanelLayout.createSequentialGroup()
                .addComponent(employSymmetryCheckBox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(computationIncludedItemsPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        computePoreButton.setBackground(Color.CAVER_ORANGE);
        computePoreButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(computePoreButton, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.computePoreButton.text")); // NOI18N
        computePoreButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computePoreButtonActionPerformed(evt);
            }
        });

        computePoresAdditionalButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(computePoresAdditionalButton, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.computePoresAdditionalButton.text")); // NOI18N
        computePoresAdditionalButton.setFocusable(false);
        computePoresAdditionalButton.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseEntered(java.awt.event.MouseEvent evt) {
                computePoresAdditionalButtonMouseEntered(evt);
            }
        });
        computePoresAdditionalButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computePoresAdditionalButtonActionPerformed(evt);
            }
        });

        servicePanel.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.servicePanel.border.title"))); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(showBBCheckBox, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.showBBCheckBox.text")); // NOI18N
        showBBCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                showBBCheckBoxActionPerformed(evt);
            }
        });

        computeChannelsButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(computeChannelsButton, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.computeChannelsButton.text")); // NOI18N
        computeChannelsButton.setFocusable(false);
        computeChannelsButton.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseEntered(java.awt.event.MouseEvent evt) {
                computeChannelsButtonMouseEntered(evt);
            }
        });
        computeChannelsButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computeChannelsButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(resetToDefaultButton, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.resetToDefaultButton.text")); // NOI18N
        resetToDefaultButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                resetToDefaultButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout servicePanelLayout = new javax.swing.GroupLayout(servicePanel);
        servicePanel.setLayout(servicePanelLayout);
        servicePanelLayout.setHorizontalGroup(
            servicePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(servicePanelLayout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addComponent(showBBCheckBox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(servicePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(computeChannelsButton, javax.swing.GroupLayout.PREFERRED_SIZE, 143, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(resetToDefaultButton, javax.swing.GroupLayout.PREFERRED_SIZE, 143, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(31, 31, 31))
        );
        servicePanelLayout.setVerticalGroup(
            servicePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(servicePanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(servicePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(servicePanelLayout.createSequentialGroup()
                        .addComponent(computeChannelsButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(resetToDefaultButton))
                    .addComponent(showBBCheckBox))
                .addContainerGap(17, Short.MAX_VALUE))
        );

        matejsPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.matejsPanel.border.title"))); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(samplingLabel, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.samplingLabel.text")); // NOI18N

        samplingSpinner.setModel(new javax.swing.SpinnerNumberModel(Float.valueOf(1.0f), Float.valueOf(0.1f), Float.valueOf(5.0f), Float.valueOf(1.0f)));

        org.openide.awt.Mnemonics.setLocalizedText(generateAtomsSetsCheckbox, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.generateAtomsSetsCheckbox.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(suggestButton, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.suggestButton.text")); // NOI18N
        suggestButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                suggestButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(pointInPlaneButton, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.pointInPlaneButton.text")); // NOI18N
        pointInPlaneButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                pointInPlaneButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout matejsPanelLayout = new javax.swing.GroupLayout(matejsPanel);
        matejsPanel.setLayout(matejsPanelLayout);
        matejsPanelLayout.setHorizontalGroup(
            matejsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(matejsPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(matejsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(matejsPanelLayout.createSequentialGroup()
                        .addGroup(matejsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(suggestButton)
                            .addGroup(matejsPanelLayout.createSequentialGroup()
                                .addGap(169, 169, 169)
                                .addComponent(pointInPlaneButton, javax.swing.GroupLayout.PREFERRED_SIZE, 143, javax.swing.GroupLayout.PREFERRED_SIZE)))
                        .addGap(66, 66, 66))
                    .addGroup(matejsPanelLayout.createSequentialGroup()
                        .addComponent(samplingLabel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(samplingSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 47, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(generateAtomsSetsCheckbox)
                        .addGap(84, 84, 84))))
        );
        matejsPanelLayout.setVerticalGroup(
            matejsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, matejsPanelLayout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(suggestButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(matejsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(samplingLabel)
                    .addComponent(samplingSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(generateAtomsSetsCheckbox))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(pointInPlaneButton)
                .addContainerGap())
        );

        andrejsPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.andrejsPanel.border.title"))); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jButton2, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.jButton2.text")); // NOI18N
        jButton2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton2ActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jButton3, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.jButton3.text")); // NOI18N
        jButton3.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton3ActionPerformed(evt);
            }
        });

        computePoresButton1.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(computePoresButton1, org.openide.util.NbBundle.getMessage(PoreDetectionTopComponent.class, "PoreDetectionTopComponent.computePoresButton1.text")); // NOI18N
        computePoresButton1.setFocusable(false);
        computePoresButton1.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseEntered(java.awt.event.MouseEvent evt) {
                computePoresButton1MouseEntered(evt);
            }
        });
        computePoresButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computePoresButton1ActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout andrejsPanelLayout = new javax.swing.GroupLayout(andrejsPanel);
        andrejsPanel.setLayout(andrejsPanelLayout);
        andrejsPanelLayout.setHorizontalGroup(
            andrejsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(andrejsPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jButton3)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jButton2)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(computePoresButton1)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        andrejsPanelLayout.setVerticalGroup(
            andrejsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(andrejsPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(andrejsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jButton2)
                    .addComponent(jButton3)
                    .addComponent(computePoresButton1))
                .addContainerGap(17, Short.MAX_VALUE))
        );

        javax.swing.GroupLayout jPanelContainerLayout = new javax.swing.GroupLayout(jPanelContainer);
        jPanelContainer.setLayout(jPanelContainerLayout);
        jPanelContainerLayout.setHorizontalGroup(
            jPanelContainerLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(startingPointPanel, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(channelSettingsPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addGroup(jPanelContainerLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanelContainerLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(servicePanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(matejsPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(andrejsPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(jPanelContainerLayout.createSequentialGroup()
                        .addGroup(jPanelContainerLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(computePoreButton, javax.swing.GroupLayout.PREFERRED_SIZE, 137, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(computePoresAdditionalButton))
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addContainerGap())
        );
        jPanelContainerLayout.setVerticalGroup(
            jPanelContainerLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanelContainerLayout.createSequentialGroup()
                .addGap(8, 8, 8)
                .addComponent(startingPointPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(channelSettingsPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(computePoreButton)
                .addGap(43, 43, 43)
                .addComponent(computePoresAdditionalButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(servicePanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(matejsPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(andrejsPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(68, 68, 68))
        );

        jScrollPane2.setViewportView(jPanelContainer);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane2, javax.swing.GroupLayout.DEFAULT_SIZE, 501, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane2, javax.swing.GroupLayout.DEFAULT_SIZE, 911, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents

    private void computeChannelsButtonMouseEntered(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_computeChannelsButtonMouseEntered
    }//GEN-LAST:event_computeChannelsButtonMouseEntered

    private void zCoordSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_zCoordSpinnerStateChanged
        if (!programmaticPositionChange) {
            this.updateStartPosition(getStartAbsolutePosition());
        }
    }//GEN-LAST:event_zCoordSpinnerStateChanged

    private void yCoordSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_yCoordSpinnerStateChanged
        if (!programmaticPositionChange) {
            this.updateStartPosition(getStartAbsolutePosition());
        }
    }//GEN-LAST:event_yCoordSpinnerStateChanged

    private void xCoordSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_xCoordSpinnerStateChanged
        if (!programmaticPositionChange) {
            this.updateStartPosition(getStartAbsolutePosition());
        }
    }//GEN-LAST:event_xCoordSpinnerStateChanged

    private void resetToDefaultButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_resetToDefaultButtonActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_resetToDefaultButtonActionPerformed

    private void xCoordSpinner1StateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_xCoordSpinner1StateChanged
        if (!programmaticPositionChange) {
            this.updateEndPosition(getEndAbsolutePosition());
        }
    }//GEN-LAST:event_xCoordSpinner1StateChanged

    private void yCoordSpinner1StateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_yCoordSpinner1StateChanged
        if (!programmaticPositionChange) {
            this.updateEndPosition(getEndAbsolutePosition());
        }
    }//GEN-LAST:event_yCoordSpinner1StateChanged

    private void zCoordSpinner1StateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_zCoordSpinner1StateChanged
        if (!programmaticPositionChange) {
            this.updateEndPosition(getEndAbsolutePosition());
        }
    }//GEN-LAST:event_zCoordSpinner1StateChanged

    private void computePoresAdditionalButtonMouseEntered(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_computePoresAdditionalButtonMouseEntered
        // TODO add your handling code here:
    }//GEN-LAST:event_computePoresAdditionalButtonMouseEntered

    private void computePoresAdditionalButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computePoresAdditionalButtonActionPerformed
        this.runComputation();
    }//GEN-LAST:event_computePoresAdditionalButtonActionPerformed

    private void computeChannelsButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computeChannelsButtonActionPerformed
        if (structureController.getActiveStructures().size() > 0) {
            this.estimateStartPositions(this.structureController.getFirstActiveStructure());
        }
    }//GEN-LAST:event_computeChannelsButtonActionPerformed

    private void showGizmoCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_showGizmoCheckBoxActionPerformed
        createGizmos();
        updateGizmos();
    }//GEN-LAST:event_showGizmoCheckBoxActionPerformed

    private void showBBCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_showBBCheckBoxActionPerformed
        if (this.showBBCheckBox.isSelected()) {
            this.renderManager.activateStructureRenderingType(StructureRenderingType.STRUCTURE_BOUNDING_BOX, true);
        } else {
            this.renderManager.activateStructureRenderingType(StructureRenderingType.STRUCTURE_BOUNDING_BOX, true);
        }
    }//GEN-LAST:event_showBBCheckBoxActionPerformed

    private void suggestButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_suggestButtonActionPerformed

        StructureBoundingBox sbb = new StructureBoundingBox(structure.getAtoms());

        PoreService poreService = Lookup.getDefault().lookup(PoreService.class);

        try {
            poreService.computeSSLimits(structure, employSymmetryCheckBox.isSelected());
        } catch (Exception ex) {
            log.error(ex);
            return;
        }

        Vector3f startPoint = poreService.averageVertexPosition(poreService.getSsStartPoints());
        Vector3f endPoint = poreService.averageVertexPosition(poreService.getSsEndPoints());

        setStartAbsolutePosition(startPoint);
        setEndAbsolutePosition(endPoint);

        Vector3f poreVector = poreService.createVector(startPoint, endPoint);
        if (poreVector.length() != 0) {
            poreVector.normalize();

            Vector3f startPointOptim = new Vector3f(startPoint);

            while ((startPointOptim.x < sbb.getMaxXYZ().x) && (startPointOptim.y < sbb.getMaxXYZ().y) && (startPointOptim.z < sbb.getMaxXYZ().z)
                    && (startPointOptim.x > sbb.getMinXYZ().x) && (startPointOptim.y > sbb.getMinXYZ().y) && (startPointOptim.z > sbb.getMinXYZ().z)) {
                startPointOptim.add(poreVector);
            }

            //startPointOptim.add(poreVector);
            Vector3f endPointOptim = new Vector3f(endPoint);
            //endPointOptim.add(poreVector);
            poreVector.negate();

            while ((endPointOptim.x < sbb.getMaxXYZ().x) && (endPointOptim.y < sbb.getMaxXYZ().y) && (endPointOptim.z < sbb.getMaxXYZ().z)
                    && (endPointOptim.x > sbb.getMinXYZ().x) && (endPointOptim.y > sbb.getMinXYZ().y) && (endPointOptim.z > sbb.getMinXYZ().z)) {
                endPointOptim.add(poreVector);
            }

            setStartAbsolutePosition(startPointOptim);
            setEndAbsolutePosition(endPointOptim);
        }

        if (this.showSuggestions) {
            updateSuggestedPoreAxis();
        }

        this.suggestionPerformed = true;
    }//GEN-LAST:event_suggestButtonActionPerformed

    /**
     *
     */
    private void updateSuggestedPoreAxis() {
        Vector3f start = getStartAbsolutePosition();
        Vector3f end = getEndAbsolutePosition();

        if (this.showSuggestions) {
            PoreAxisStrategy strategy = (PoreAxisStrategy) renderManager.getStructureRenderingStrategy(StructureRenderingType.STRUCTURE_PORE_AXIS);

            if (strategy != null) {
                strategy.clear(structure);
                strategy.addPoint(structure, new Vector4f(start.x, start.y, start.z, 1f), new Color(0f, 1f, 0f));
                strategy.addPoint(structure, new Vector4f(end.x, end.y, end.z, 1f), new Color(1f, 0f, 0f));
            }

            renderManager.activateStructureRenderingType(StructureRenderingType.STRUCTURE_PORE_AXIS, false);
        } else {
            renderManager.deactivateStructureRenderingType(StructureRenderingType.STRUCTURE_PORE_AXIS, false);
        }
    }

    private void runVoronoiComputation() {
        final Structure s = structureController.getFirstActiveStructure();

        final ProgressHandle ph = ProgressHandleFactory.createHandle("Computing Voronoi ...");

        Runnable r = new Runnable() {
            @Override
            public void run() {
                ph.start();
                
                renderManager.setRenderableStructureLocked(s, true);
                
                CountDownLatch latch = new CountDownLatch(1);
                Functions.removeWaterResidues(new HashSet<>(Arrays.asList(s)), () -> {
                    latch.countDown();
                });
                
                try {
                    latch.await();
                } catch (InterruptedException ex) {
                    // nothing, cancellation not supported
                }

                structure.refreshPresentElementTypes();
                
                renderManager.setRenderableStructureLocked(s, false);
                renderManager.setRenderableStructureVisible(s, true);

                Caver3 c3 = new Caver3();

                // nastaveni vypoctu - pro VD dulezite approximation radius
                Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
                File caver3Dir = new File((String) configuration.getParameter("CAVER_HOME_DIR"), Caver3.CAVER_3_DIR);
                File configFile = new File(caver3Dir.getAbsoluteFile(), Caver3.CONFIG_FILE);
                CalculationSettings cs = Caver3CalculationSettingsBuilder.initCalculationSettings(caver3Dir, null, configFile);
                try {
                    cs.readFile();
                } catch (Exception ex) {
                }
                cs.setNumberOfSpheres(1);

                // poskytovatel dat
                List<Atom> atoms = s.getAtoms(); // s.getAllAtoms();
                MultipleFrameProvider rmd = new MultipleFrameProvider(s.getSources(), atoms, Arrays.asList(0), cs);
                SnapId snapId = SnapId.create(s.getSources().get(0));
//                rmd.updateFramePos(snapId, 0);

                MovingAtomsFromMemory ma = new MovingAtomsFromMemory(cs.getPeriodicTable(), cs, rmd);

                voronoiDiagram = c3.computeVoronoi(ma, snapId, cs);
                ph.finish();

                visualizeVoronoiDiagram();
                //this.customLabelingController.addCustomLabel(new CustomLabel(element, text, fontSize, color));

                // turn on and refresh current view
                //this.renderManager.activateStructureRenderingType(StructureRenderingType.STRUCTURE_CUSTOM_LABELS);
            }
        };

        RequestProcessor rp = new RequestProcessor("interruptible tasks", 1, true);
        RequestProcessor.Task task = null;
        task = rp.create(r);

        // start the task
        task.schedule(0);

        // CustomLabel
    }

    private class PoreLinePoint {

        private Double radius;
        private Integer number;

        private PoreLinePoint(Double radius, Integer number) {
            this.radius = radius;
            this.number = number;
        }

        private Double getRadius() {
            return radius;
        }

        private void setRadius(Double radius) {
            this.radius = radius;
        }

        private Integer getNumber() {
            return number;
        }

        private void setNumber(Integer number) {
            this.number = number;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }

            PoreLinePoint that = (PoreLinePoint) o;

            if (number != null ? !number.equals(that.number) : that.number != null) {
                return false;
            }
            if (radius != null ? !radius.equals(that.radius) : that.radius != null) {
                return false;
            }

            return true;
        }

        @Override
        public int hashCode() {
            int result = radius != null ? radius.hashCode() : 0;
            result = 31 * result + (number != null ? number.hashCode() : 0);
            return result;
        }
    }

    private void visualizeVoronoiDiagram() {
        DebugSphereManager dsm = Lookup.getDefault().lookup(DebugSphereManager.class);
        
        dsm.clearSpheres(structure);
        dsm.clearSphereColors(structure);
        customLabelingController.removeAllLabels();

        // compute centre of molecule
        final Point center = getDiagramCenter();

        // outer nodes to start search from
        SortedSet<Integer> outerNodes = new TreeSet<>(voronoiDiagram.getOuterNodes());

        // map of list of probe radius for each outer node (node number as key)
        Map<Integer, List<PoreLinePoint>> radiusMap = new HashMap<>();

        /**
         * Number of node in voronoi diagram is a key. Value is vector computed from actual node and his parent
         */
        Map<Integer, Vector3f> vectorMap = new HashMap<>();

        Set<Integer> visited = new HashSet<>();
        Stack<Integer> toVisit = new Stack<>();
        toVisit.addAll(outerNodes); // initialize - add all outer nodes

        Vector3f previousVector = null;
        int step = 0;
        List<PoreLinePoint> radiuses = new ArrayList<>();

        while (!toVisit.isEmpty()) {
            Integer actualNode = toVisit.pop();
            visited.add(actualNode);

            // Reset settings for each starting of new line from outer node
            if (outerNodes.contains(actualNode)) {

                if (!radiuses.isEmpty()) {
                    radiusMap.put(actualNode, radiuses);
                    radiuses = new ArrayList<>();
                }

                previousVector = null;
                step = 0;
            }

            // Get neighbours
            for (int neighbour : voronoiDiagram.getNeighbours(actualNode)) {

                if (!visited.contains(neighbour)) {

                    Point actualPoint = voronoiDiagram.getPoint(actualNode);
                    Point neighbourPoint = voronoiDiagram.getPoint(neighbour);

                    Vector3f actualVector = getVector(actualPoint, neighbourPoint);

                    // Chose suitable. The one that is going towards the center of molecule
                    boolean pointIsCloserToCenter = neighbourPoint.distance(center) < actualPoint.distance(center);
                    if (previousVector == null || (isDeviationLowerThan90Degrees(previousVector, actualVector) && pointIsCloserToCenter)) {
                        previousVector = actualVector;
                        toVisit.add(neighbour);

                        /* adding of radiuses */
                        // some vertices has negative radius. Temporarily fix by absolute value
                        double vertexRadius = Math.abs(voronoiDiagram.getVertexRadius(actualNode));
                        radiuses.add(new PoreLinePoint(vertexRadius, step));

                        // adding of sphere radiuses
//                        VE segmentByNodes = voronoiDiagram.getSegmentByNodes(actualNode, neighbour);
//                        if (segmentByNodes.getA() == null) {
//                            System.out.println("Null point found");
//                            break;
//                        } else {
//
//                            if (segmentByNodes.getNodeA() != actualNode) {
//                                segmentByNodes = segmentByNodes.flip(); //flipWithNull()
//                            }
//
//                            List<Sphere> spheres = new ArrayList<>();
//                            segmentByNodes.getSpheres(0.1, 0, spheres);
//
//                            for (Sphere sphere : spheres) {
//                                radiuses.add(new PoreLinePoint(sphere.getR(),null));
//
//                            }
//                        }
                        drawLine(dsm, actualPoint, neighbourPoint);

                        // if label is for outer node, make fancy green label
                        if (step == 0) {
                            drawLabel(actualNode.toString() + "-" + String.valueOf(step), toVector3f(actualPoint), 15, Color.GREEN);
                        } else {
                            drawLabel(String.valueOf(step), toVector3f(actualPoint), 10, Color.WHITE);
                        }

                        step++;
                        break;
                    }
                }
            }
        }

//        dumpRadiusMapToFiles(radiusMap);
        renderManager.activateStructureRenderingType(StructureRenderingType.STRUCTURE_TEST, true);
    }

    private Vector3f toVector3f(Point point) {
        return new Vector3f(new float[]{(float) point.getX(), (float) point.getY(), (float) point.getZ()});
    }

    private void drawLabel(String value, Vector3f point, int fontSize, Color color) {
        point.add(renderManager.getRenderableStructure(structure).getCenteringTranslation());
        this.customLabelingController.addCustomLabel(new CustomPointLabel(point, value, fontSize, color));
    }

    private void jButton2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton2ActionPerformed
        visualizeVoronoiDiagram();

    }//GEN-LAST:event_jButton2ActionPerformed

    private void jButton3ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton3ActionPerformed
        this.runVoronoiComputation();
    }//GEN-LAST:event_jButton3ActionPerformed

    private void computePoresButton1MouseEntered(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_computePoresButton1MouseEntered
        // TODO add your handling code here:
    }//GEN-LAST:event_computePoresButton1MouseEntered

    private void computePoresButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computePoresButton1ActionPerformed
        this.runTunnelsComputation();
    }//GEN-LAST:event_computePoresButton1ActionPerformed

    private void computePoreButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computePoreButtonActionPerformed
        if (!this.suggestionPerformed) {
            suggestButtonActionPerformed(null);
        }

        Vector3f start = getStartAbsolutePosition();
        Vector3f end = getEndAbsolutePosition();

        RenderableStructure rs = renderManager.getRenderableStructure(structure);

        PoreComputationParams params = new PoreComputationParams();
        params.setSampling(0.3f); //(float) samplingSpinner.getValue());
        params.setTranslation(rs.getTranslation());
        params.testGenerateAtomsSets(generateAtomsSetsCheckbox.isSelected());
        params.setIncludedResiduesTypes(computationIncludedItemsPanel.getIncludedResidueTypes());
        params.setExcludedResiduesTypes(computationIncludedItemsPanel.getExcludedResidueTypes());
        params.setExcludedResiduesExact(computationIncludedItemsPanel.getExcludedResidues());
        params.setExcludedAtomsExact(computationIncludedItemsPanel.getExcludedAtoms());

        // computes the pore
        TunnelResult tr = new PoreComputation().computePore(structure, start, end, params);

        TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        tunnelController.addTunnelResult(structure, tr, null);
    }//GEN-LAST:event_computePoreButtonActionPerformed

    private void pointInPlaneButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_pointInPlaneButtonActionPerformed
        TestingLineStrategy.POINTS.clear();
        TestingLineStrategy.COLORS.clear();

        // plane
        Vector3f planeP1 = new Vector3f(-0.3f, 0.6f, 0.9f);
        Vector3f planeNormal = new Vector3f(-0.1f, -0.01f, -0.94f);
        planeNormal.normalize();

        Vector3f planeP2 = new Vector3f(planeP1);
        planeP2.add(planeNormal);

        TestingLineStrategy.POINTS.add(planeP1);
        TestingLineStrategy.POINTS.add(planeP2);
        TestingLineStrategy.COLORS.add(Color.RED);

        renderManager.activateStructureRenderingType(StructureRenderingType.STRUCTURE_TEST, true);

        // arbitrary vector
        Vector3f vect = new Vector3f(0.3f, 0.2f, -0.5f);
        vect.normalize();
        //vect.negate();
        TestingLineStrategy.POINTS.add(planeP1);
        TestingLineStrategy.POINTS.add(new Vector3f(planeP1.x + vect.x, planeP1.y + vect.y, planeP1.z + vect.z));
        TestingLineStrategy.COLORS.add(Color.BLUE);

        // projected vector
        Vector3f projectedVect = VectorMath.projectVectorToPlane(planeNormal, vect);
        projectedVect.normalize();
        TestingLineStrategy.POINTS.add(planeP1);
        TestingLineStrategy.POINTS.add(new Vector3f(planeP1.x + projectedVect.x, planeP1.y + projectedVect.y, planeP1.z + projectedVect.z));
        TestingLineStrategy.COLORS.add(Color.GREEN);

        Vector3f negation = new Vector3f(projectedVect);
        negation.negate();
        TestingLineStrategy.POINTS.add(planeP1);
        TestingLineStrategy.POINTS.add(new Vector3f(planeP1.x + negation.x, planeP1.y + negation.y, planeP1.z + negation.z));
        TestingLineStrategy.COLORS.add(Color.YELLOW);

    }//GEN-LAST:event_pointInPlaneButtonActionPerformed

    private void suggestAxisButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_suggestAxisButtonActionPerformed
        suggestButtonActionPerformed(null);
    }//GEN-LAST:event_suggestAxisButtonActionPerformed

    private void showSuggestedAxisCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_showSuggestedAxisCheckBoxActionPerformed
        this.showSuggestions = showSuggestedAxisCheckBox.isSelected();
        updateSuggestedPoreAxis();
    }//GEN-LAST:event_showSuggestedAxisCheckBoxActionPerformed

    private void runTunnelsComputation() {
        final Structure cs = structureController.getFirstActiveStructure();

        List<Site> sites = getPointsOfInterest(cs);

        // working with only the first given site
        SiteController siteController = Lookup.getDefault().lookup(SiteController.class);
        siteController.addSite(cs, sites.get(0));
        siteController.setCurrentSite(sites.get(0));

        // according to the distance of bindingsites determine the shell radius parameter
        float shellRadius = 4; //computeShellRadius(sites);
        Caver3Params params = new Caver3Params();

        params.setSite(sites.get(0));

        params.setShellDepth(3f);
        params.setShellRadius(shellRadius);
        params.setMinProbeRadius(0.7f);
        params.setApproximationNumber(1);
        //params.setExcludedResiduesTypes(new HashSet<String>());
        //params.getExcludedResiduesTypes().add("HOH");
        params.setIncludedResidueTypes(new HashSet<String>());
        params.getIncludedResidueTypes().add("AA");

        // CHANGE this parameter according to the needs!
        params.setTunnelSamplingStep(0.5);

        // disables the GUI
        this.setGUIState(false);

        // computes pores - sync method
        TunnelResult result = Functions.computeStaticTunnelsSync(params, false);

        // now, if something has been computed in previous
        List<Tunnel> tunnels = result.getTunnels();

        for (Tunnel t : tunnels) {
            // I have only one snapshot!!!
            TunnelSnapshot ts = t.getTunnelsInSnapshot(0).get(0);

            // spheres obtained by .computeProfile() method but transformed into
            // Vector4f object
            // the density can be controled a few rows above by the argument in .setTunnelSamplingStep() method.
            List<Vector4f> spheres = ts.getSpheres();
        }

        // enables the GUI
        this.setGUIState(true);
    }

    private int countRadiuses(Map<Integer, List<Double>> map) {
        int result = 0;
        for (Integer integer : map.keySet()) {
            result += map.get(integer).size();
        }

        return result;
    }

    private void drawLine(DebugSphereManager dsm, Point x, Point y) {
        dsm.addSphere(structure, new Vector4f((float) x.getX(), (float) x.getY(), (float) x.getZ(), 0f));
        dsm.addSphere(structure, new Vector4f((float) y.getX(), (float) y.getY(), (float) y.getZ(), 0f));
        dsm.addSphereColor(structure, Color.RED);
        dsm.addSphereColor(structure, Color.RED);
    }

    private void dumpRadiusMapToFiles(final Map<Integer, List<PoreLinePoint>> radiusMap) {
        int i = 0;

        for (Integer integer : radiusMap.keySet()) {
            StringBuilder sb = new StringBuilder();

            List<PoreLinePoint> radiuses = radiusMap.get(integer);

            if (radiuses.size() >= 7) {
                for (PoreLinePoint poreLinePoint : radiuses) {
                    String numberValue = (poreLinePoint.getNumber() == null) ? "" : poreLinePoint.getRadius().toString();
                    String numberLabel = (poreLinePoint.getNumber() == null) ? "" : poreLinePoint.getNumber().toString();
                    sb
                            .append(poreLinePoint.getRadius())
                            .append(";")
                            .append(numberValue)
                            .append(";")
                            .append(numberLabel)
                            .append("\n");
                }

                Path path = FileSystems.getDefault().getPath("/Users/kurochenko/Dropbox/Documents/caver/csv", integer + ".csv");
                try {
                    Files.write(path, sb.toString().getBytes(), StandardOpenOption.CREATE);
                } catch (IOException e) {
                    e.printStackTrace();  //To change body of catch statement use File | Settings | File Templates.
                }

                i++;
            }
        }
    }

    private int getSizeOfBiggestList(final Map<Integer, List<PoreLinePoint>> radiusMap) {

        int maxSize = 0;

        for (Integer integer : radiusMap.keySet()) {
            int acualSize = radiusMap.get(integer).size();
            if (acualSize > maxSize) {
                maxSize = acualSize;
            }
        }

        return maxSize;
    }

    private Point getDiagramCenter() {
        Point center = new Point(0f, 0f, 0f);
        int diagramSize = voronoiDiagram.countNodes();
        for (int i = 0; i < diagramSize; i++) {
            Point point = voronoiDiagram.getPoint(i);
            center = center.plus(point);
        }

        return new Point(center.getX() / diagramSize, center.getY() / diagramSize, center.getZ() / diagramSize);
    }

    private boolean isDeviationLowerThan90Degrees(Vector3f first, Vector3f second) {
        return getDeviation(first, second) < (Math.PI / 2);
    }

    private Vector3f getVector(final Point firstPoint, final Point secondPoint) {

        double x = secondPoint.getX() - firstPoint.getX();
        double y = secondPoint.getY() - firstPoint.getY();
        double z = secondPoint.getZ() - firstPoint.getZ();

        return new Vector3f((float) x, (float) y, (float) z);
    }

    private double getDeviation(Vector3f first, Vector3f second) {
        double numerator = first.getX() * second.getX() + first.getY() * second.getY() + first.getZ() * second.getZ();

        double squareRootFirst = Math.sqrt(Math.pow(first.getX(), 2) + Math.pow(first.getY(), 2) + Math.pow(first.getZ(), 2));
        double squareRootSecond = Math.sqrt(Math.pow(second.getX(), 2) + Math.pow(second.getY(), 2) + Math.pow(second.getZ(), 2));

        double denominator = squareRootFirst * squareRootSecond;

        return Math.acos(numerator / denominator);
    }
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JPanel andrejsPanel;
    private javax.swing.ButtonGroup channelComputationTypeButtonGroup;
    private javax.swing.JPanel channelSettingsPanel;
    private cz.caver.gui.controls.ComputationIncludedItemsPanel computationIncludedItemsPanel;
    private javax.swing.JButton computeChannelsButton;
    private javax.swing.JButton computePoreButton;
    private javax.swing.JButton computePoresAdditionalButton;
    private javax.swing.JButton computePoresButton1;
    private javax.swing.JCheckBox employSymmetryCheckBox;
    private javax.swing.JCheckBox generateAtomsSetsCheckbox;
    private javax.swing.JButton jButton2;
    private javax.swing.JButton jButton3;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JPanel jPanelContainer;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JPanel matejsPanel;
    private javax.swing.JButton pointInPlaneButton;
    private javax.swing.JButton resetToDefaultButton;
    private javax.swing.JLabel samplingLabel;
    private javax.swing.JSpinner samplingSpinner;
    private javax.swing.JPanel servicePanel;
    private javax.swing.JCheckBox showBBCheckBox;
    private javax.swing.JCheckBox showGizmoCheckBox;
    private javax.swing.JCheckBox showSuggestedAxisCheckBox;
    private javax.swing.ButtonGroup startingPointButtonGroup;
    private javax.swing.JPanel startingPointPanel;
    private javax.swing.JButton suggestAxisButton;
    private javax.swing.JButton suggestButton;
    private javax.swing.JLabel xCoordLabel;
    private javax.swing.JLabel xCoordLabel1;
    private javax.swing.JSpinner xCoordSpinner;
    private javax.swing.JSpinner xCoordSpinner1;
    private javax.swing.JLabel yCoordLabel;
    private javax.swing.JLabel yCoordLabel1;
    private javax.swing.JSpinner yCoordSpinner;
    private javax.swing.JSpinner yCoordSpinner1;
    private javax.swing.JLabel zCoordLabel;
    private javax.swing.JLabel zCoordLabel1;
    private javax.swing.JSpinner zCoordSpinner;
    private javax.swing.JSpinner zCoordSpinner1;
    // End of variables declaration//GEN-END:variables

    void writeProperties(java.util.Properties p) {
        // better to version settings since initial version as advocated at
        // http://wiki.apidesign.org/wiki/PropertyFiles
        p.setProperty("version", "1.0");
    }

    void readProperties(java.util.Properties p) {
        String version = p.getProperty("version");
    }

    private void initNumberSpinner(JSpinner spinner, double min, double max, double value) {
        SpinnerNumberModel numModel = new SpinnerNumberModel(value, min, max, 0.1);
        spinner.setModel(numModel);
        enableImmediateValidation(spinner);
    }

    public void enableImmediateValidation(JSpinner spinner) {
        NumberEditor editor = (NumberEditor) spinner.getEditor();
        NumberFormatter formatter = (NumberFormatter) editor.getTextField().getFormatter();
        formatter.setCommitsOnValidEdit(true);
    }

    private Double getPreciseDoubleValue(JSpinner spinner) throws NumberFormatException {
        JSpinner.DefaultEditor editor = (JSpinner.DefaultEditor) spinner.getEditor();
        BigDecimal bd = new BigDecimal(editor.getTextField().getText());

        if (Math.abs(bd.doubleValue() - (Double) spinner.getValue()) > 1e-3) {
            throw new NumberFormatException("Values doesn't correspond!");
        }
        return bd.doubleValue();
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        refresh();
        computationIncludedItemsPanel.refreshResidueTypeItems();
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        refresh();
        computationIncludedItemsPanel.refreshResidueTypeItems();
    }

    @Override
    public void gizmoChanged(GizmoEvent e) {
        if (this.startGizmos.get(structure) != null && this.startGizmos.get(structure).equals(e.getGizmo())) {
            this.setStartAbsolutePosition(e.getGizmo().getCenter());
        } else if (this.endGizmos.get(structure) != null && this.endGizmos.get(structure).equals(e.getGizmo())) {
            this.setEndAbsolutePosition(e.getGizmo().getCenter());
        }
    }
    
}
