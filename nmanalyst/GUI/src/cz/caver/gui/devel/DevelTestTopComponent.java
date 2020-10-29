package cz.caver.gui.devel;

import com.caversoft.core.utilities.DebugUtils;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.algorithm.HydrogenBondsComputation;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.sites.Site;
import com.caversoft.sites.SiteController;
import com.caversoft.sites.SiteSource;
import com.caversoft.structure.secondary.SecondaryStructureTypeFamily;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.caver2.api.Caver2Tunnel;
import cz.caver.caver2.api.Caver2TunnelResult;
import cz.caver.caver2.computation.MoreSitesViaSlicesChannelComputation;
import cz.caver.caver2.computation.ResidueChannelComputation;
import cz.caver.caver2.dynamics.AtomsStability;
import cz.caver.caver2.triangulations.DelaunayTriangulatorOld;
import cz.caver.caver2.triangulations.TriangulationRefinementTest;
import cz.caver.controller.algorithm.collisions.Collision;
import cz.caver.controller.algorithm.collisions.CollisionExample;
import cz.caver.controller.devel.AStarSearchTest;
import cz.caver.controller.devel.CenterPointEvent;
import cz.caver.controller.devel.CenterPointEventListener;
import cz.caver.controller.devel.DevelopmentController;
import cz.caver.controller.devel.NWidestEdgesTest;
import cz.caver.controller.devel.ResidueChannelTest;
import cz.caver.gui.functions.Functions;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.StructureRenderingType;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.strategy.deprecated.HydrogenBondsStrategy;
import cz.caver.renderer.strategy.deprecated.PartialChargeSphereStrategy;
import cz.caver.renderer.strategy.deprecated.VolumeOpacityCubesStrategy;
import cz.caver.renderer.strategy.structure.SphereIntersectionStrategy;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import java.awt.Component;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UnsupportedEncodingException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Stack;
import javax.swing.JFileChooser;
import javax.swing.JPanel;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import org.openide.util.NbBundle;
import org.openide.util.RequestProcessor;
import org.openide.windows.TopComponent;

/**
 * Top component which displays something.
 */
@SuppressWarnings("deprecation")
@ConvertAsProperties(dtd = "-//cz.caver.gui.devel//DevelTest//EN", autostore = false)
@TopComponent.Description(preferredID = "DevelTestTopComponent", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 90)
@ActionID(category = "Window", id = "cz.caver.gui.devel.DevelTestTopComponent")
@ActionReference(path = "Menu/Development", position = 10)
@TopComponent.OpenActionRegistration(displayName = "#CTL_DevelTestAction", preferredID = "DevelTestTopComponent")
public final class DevelTestTopComponent extends TopComponent implements CenterPointEventListener {

    private static Log log = new Log(DevelTestTopComponent.class);
    
    private StructureController sc;
    private NWidestEdgesTest nWidestTest = null;
    private ResidueChannelComputation residueComp = null;
    private MoreSitesViaSlicesChannelComputation slicesComp = null;
    private RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
    private DevelopmentController developmentController = null;
    private StructureController structureController = null;
    private SiteController siteController = null;
    private Stack<Float> minProbesStack = new Stack<>();
    private boolean surfaceWorkerContinue = true;
    private List<Integer> surfaceSubdivisions = new ArrayList<>(Arrays.asList(30, 50, 100, 150, 200, 300));
    private static RequestProcessor rp = new RequestProcessor("interruptible tasks", 1, true);
    private Set<RequestProcessor.Task> tasks = new HashSet<>();

    public DevelTestTopComponent() {
        initComponents();
        setName(NbBundle.getMessage(DevelTestTopComponent.class, "CTL_DevelTestTopComponent"));
        setToolTipText(NbBundle.getMessage(DevelTestTopComponent.class, "HINT_DevelTestTopComponent"));

        developmentController = Lookup.getDefault().lookup(DevelopmentController.class);
        developmentController.addCenterPositionChangedListener(this);
        siteController = Lookup.getDefault().lookup(SiteController.class);
        structureController = Lookup.getDefault().lookup(StructureController.class);

        sc = Lookup.getDefault().lookup(StructureController.class);

        this.setEnablePanel(widestEdgesP, true);
        this.setEnablePanel(residuesP, false);

        this.startSurfaceComputationThread();
        
        int lodDistsSpheres[] = { 15, 80, 140 };
        renderManager.registerRenderingStrategy(
                StructureRenderingType.STRUCTURE_HYDROGEN_BONDS, new HydrogenBondsStrategy());
        renderManager.registerRenderingStrategy(
                StructureRenderingType.STRUCTURE_PARTIAL_CHARGE, new PartialChargeSphereStrategy(4, lodDistsSpheres, 25, false));
        renderManager.registerRenderingStrategy(
                StructureRenderingType.STRUCTURE_VOLUME_OPACITY_CUBES, new VolumeOpacityCubesStrategy());
    }

    /**
     * This method is called from within the constructor to initialize the form. WARNING: Do NOT modify this code. The content of
     * this method is always regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jButton1 = new javax.swing.JButton();
        jComboBox1 = new javax.swing.JComboBox<>();
        widestEdgesP = new javax.swing.JPanel();
        jCheckBox1 = new javax.swing.JCheckBox();
        maxWidth = new javax.swing.JLabel();
        jSlider1 = new javax.swing.JSlider();
        jLabel2 = new javax.swing.JLabel();
        distanceSlider = new javax.swing.JSlider();
        minWidth = new javax.swing.JLabel();
        jLabel6 = new javax.swing.JLabel();
        distanceLBL = new javax.swing.JLabel();
        jSlider3 = new javax.swing.JSlider();
        distance = new javax.swing.JLabel();
        centerPoint = new javax.swing.JLabel();
        centerPointTB = new javax.swing.JTextField();
        jButton3 = new javax.swing.JButton();
        jCheckBox2 = new javax.swing.JCheckBox();
        jCheckBox3 = new javax.swing.JCheckBox();
        jLabel3 = new javax.swing.JLabel();
        jScrollPane1 = new javax.swing.JScrollPane();
        includedItems = new javax.swing.JTextPane();
        jButton12 = new javax.swing.JButton();
        residuesP = new javax.swing.JPanel();
        jButton6 = new javax.swing.JButton();
        residuesStartTB = new javax.swing.JTextField();
        centerPoint1 = new javax.swing.JLabel();
        jButton7 = new javax.swing.JButton();
        jButton4 = new javax.swing.JButton();
        jButton5 = new javax.swing.JButton();
        jButton8 = new javax.swing.JButton();
        jButton2 = new javax.swing.JButton();
        jButton9 = new javax.swing.JButton();
        jButton10 = new javax.swing.JButton();
        jButton11 = new javax.swing.JButton();
        hydrogenBondsButton = new javax.swing.JToggleButton();
        jButton13 = new javax.swing.JButton();
        jPanel1 = new javax.swing.JPanel();
        jButton14 = new javax.swing.JButton();
        jSpinner1 = new javax.swing.JSpinner();
        centerPoint2 = new javax.swing.JLabel();
        jLabel1 = new javax.swing.JLabel();
        maxJitterSpinner = new javax.swing.JSpinner();
        jPanel2 = new javax.swing.JPanel();
        structure1Label = new javax.swing.JTextField();
        structure2Label = new javax.swing.JTextField();
        structure2ResidueLabel = new javax.swing.JTextField();
        solveButton = new javax.swing.JButton();
        jButton15 = new javax.swing.JButton();
        jPanel3 = new javax.swing.JPanel();
        jButton16 = new javax.swing.JButton();
        jButton17 = new javax.swing.JButton();
        exportSSButton = new javax.swing.JButton();
        ConvertSSToStructureButton = new javax.swing.JButton();
        exceptionButton = new javax.swing.JButton();

        org.openide.awt.Mnemonics.setLocalizedText(jButton1, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jButton1.text_1")); // NOI18N
        jButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });

        jComboBox1.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "n widest edges", "among residues", "more binding sites" }));
        jComboBox1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jComboBox1ActionPerformed(evt);
            }
        });

        widestEdgesP.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.widestEdgesP.border.title"))); // NOI18N
        widestEdgesP.setName(""); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jCheckBox1, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jCheckBox1.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(maxWidth, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.maxWidth.text")); // NOI18N

        jSlider1.setMaximum(5000);
        jSlider1.setMinimum(100);
        jSlider1.setValue(1600);
        jSlider1.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                jSlider1StateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jLabel2, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jLabel2.text")); // NOI18N

        distanceSlider.setMaximum(3000);
        distanceSlider.setMinimum(10);
        distanceSlider.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                distanceSliderStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(minWidth, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.minWidth.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel6, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jLabel6.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(distanceLBL, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.distanceLBL.text")); // NOI18N

        jSlider3.setMaximum(5000);
        jSlider3.setMinimum(100);
        jSlider3.setValue(1200);
        jSlider3.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                jSlider3StateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(distance, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.distance.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(centerPoint, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.centerPoint.text")); // NOI18N

        centerPointTB.setText(org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.centerPointTB.text")); // NOI18N
        centerPointTB.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                centerPointTBActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jButton3, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jButton3.text")); // NOI18N
        jButton3.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton3ActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jCheckBox2, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jCheckBox2.text")); // NOI18N
        jCheckBox2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jCheckBox2ActionPerformed(evt);
            }
        });

        jCheckBox3.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(jCheckBox3, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jCheckBox3.text")); // NOI18N
        jCheckBox3.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jCheckBox3ActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jLabel3, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jLabel3.text")); // NOI18N

        includedItems.setText(org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.includedItems.text")); // NOI18N
        jScrollPane1.setViewportView(includedItems);

        org.openide.awt.Mnemonics.setLocalizedText(jButton12, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jButton12.text")); // NOI18N
        jButton12.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton12ActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout widestEdgesPLayout = new javax.swing.GroupLayout(widestEdgesP);
        widestEdgesP.setLayout(widestEdgesPLayout);
        widestEdgesPLayout.setHorizontalGroup(
            widestEdgesPLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(widestEdgesPLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(widestEdgesPLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(widestEdgesPLayout.createSequentialGroup()
                        .addGroup(widestEdgesPLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, widestEdgesPLayout.createSequentialGroup()
                                .addGroup(widestEdgesPLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                                    .addComponent(jLabel2, javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(maxWidth, javax.swing.GroupLayout.Alignment.LEADING))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(jSlider1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                            .addGroup(widestEdgesPLayout.createSequentialGroup()
                                .addGroup(widestEdgesPLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(jLabel6)
                                    .addComponent(minWidth))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(jSlider3, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                        .addContainerGap())
                    .addGroup(widestEdgesPLayout.createSequentialGroup()
                        .addGroup(widestEdgesPLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(widestEdgesPLayout.createSequentialGroup()
                                .addComponent(jCheckBox1)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(jCheckBox2)
                                .addGap(18, 18, 18)
                                .addComponent(jCheckBox3))
                            .addGroup(widestEdgesPLayout.createSequentialGroup()
                                .addComponent(jLabel3)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 239, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(jButton12, javax.swing.GroupLayout.PREFERRED_SIZE, 80, javax.swing.GroupLayout.PREFERRED_SIZE)))
                        .addGap(0, 0, Short.MAX_VALUE))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, widestEdgesPLayout.createSequentialGroup()
                        .addGroup(widestEdgesPLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addGroup(widestEdgesPLayout.createSequentialGroup()
                                .addComponent(centerPoint)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(centerPointTB)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(jButton3, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(widestEdgesPLayout.createSequentialGroup()
                                .addGap(1, 1, 1)
                                .addGroup(widestEdgesPLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(distanceLBL)
                                    .addComponent(distance))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(distanceSlider, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                        .addGap(14, 14, 14))))
        );
        widestEdgesPLayout.setVerticalGroup(
            widestEdgesPLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(widestEdgesPLayout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(widestEdgesPLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(centerPoint)
                    .addComponent(centerPointTB, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jButton3))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(widestEdgesPLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addGroup(widestEdgesPLayout.createSequentialGroup()
                        .addComponent(distanceLBL)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(distance))
                    .addComponent(distanceSlider, javax.swing.GroupLayout.PREFERRED_SIZE, 34, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(18, 18, 18)
                .addGroup(widestEdgesPLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addGroup(widestEdgesPLayout.createSequentialGroup()
                        .addComponent(jLabel6)
                        .addGap(3, 3, 3)
                        .addComponent(minWidth))
                    .addComponent(jSlider3, javax.swing.GroupLayout.PREFERRED_SIZE, 31, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(18, 18, 18)
                .addGroup(widestEdgesPLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addGroup(widestEdgesPLayout.createSequentialGroup()
                        .addComponent(jLabel2)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(maxWidth))
                    .addComponent(jSlider1, javax.swing.GroupLayout.PREFERRED_SIZE, 34, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(18, 18, 18)
                .addGroup(widestEdgesPLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jCheckBox1)
                    .addComponent(jCheckBox2)
                    .addComponent(jCheckBox3))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(widestEdgesPLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(widestEdgesPLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                        .addComponent(jScrollPane1, javax.swing.GroupLayout.DEFAULT_SIZE, 23, Short.MAX_VALUE)
                        .addComponent(jLabel3, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addComponent(jButton12)))
        );

        residuesP.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.residuesP.border.title"))); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jButton6, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jButton6.text")); // NOI18N
        jButton6.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton6ActionPerformed(evt);
            }
        });

        residuesStartTB.setText(org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.residuesStartTB.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(centerPoint1, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.centerPoint1.text")); // NOI18N

        jButton7.setLabel(org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jButton7.label")); // NOI18N
        jButton7.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton7ActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout residuesPLayout = new javax.swing.GroupLayout(residuesP);
        residuesP.setLayout(residuesPLayout);
        residuesPLayout.setHorizontalGroup(
            residuesPLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(residuesPLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(centerPoint1)
                .addGap(18, 18, 18)
                .addGroup(residuesPLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(residuesStartTB, javax.swing.GroupLayout.DEFAULT_SIZE, 159, Short.MAX_VALUE)
                    .addComponent(jButton7, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(18, 18, 18)
                .addComponent(jButton6, javax.swing.GroupLayout.PREFERRED_SIZE, 64, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(79, Short.MAX_VALUE))
        );
        residuesPLayout.setVerticalGroup(
            residuesPLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(residuesPLayout.createSequentialGroup()
                .addGroup(residuesPLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(centerPoint1)
                    .addComponent(residuesStartTB, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jButton6))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jButton7))
        );

        org.openide.awt.Mnemonics.setLocalizedText(jButton4, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jButton4.text")); // NOI18N
        jButton4.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton4ActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jButton5, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jButton5.text")); // NOI18N
        jButton5.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton5ActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jButton8, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jButton8.text")); // NOI18N
        jButton8.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton8ActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jButton2, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jButton2.text")); // NOI18N
        jButton2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton2ActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jButton9, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jButton9.text")); // NOI18N
        jButton9.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton9ActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jButton10, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jButton10.text")); // NOI18N
        jButton10.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton10ActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jButton11, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jButton11.text")); // NOI18N
        jButton11.setActionCommand(org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jButton11.actionCommand")); // NOI18N
        jButton11.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton11ActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(hydrogenBondsButton, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.hydrogenBondsButton.text")); // NOI18N
        hydrogenBondsButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                hydrogenBondsButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jButton13, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jButton13.text")); // NOI18N
        jButton13.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton13ActionPerformed(evt);
            }
        });

        jPanel1.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jPanel1.border.title"))); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jButton14, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jButton14.text")); // NOI18N
        jButton14.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton14ActionPerformed(evt);
            }
        });

        jSpinner1.setValue(5);

        org.openide.awt.Mnemonics.setLocalizedText(centerPoint2, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.centerPoint2.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel1, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jLabel1.text")); // NOI18N

        maxJitterSpinner.setModel(new javax.swing.SpinnerNumberModel(Float.valueOf(0.8f), Float.valueOf(0.3f), Float.valueOf(5.0f), Float.valueOf(1.0f)));

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addComponent(centerPoint2)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSpinner1, javax.swing.GroupLayout.PREFERRED_SIZE, 58, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jButton14)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jLabel1)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(maxJitterSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 60, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                .addComponent(centerPoint2)
                .addComponent(jSpinner1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(jButton14)
                .addComponent(jLabel1)
                .addComponent(maxJitterSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
        );

        jPanel2.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jPanel2.border.title"))); // NOI18N

        structure1Label.setText(org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.structure1Label.text")); // NOI18N

        structure2Label.setText(org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.structure2Label.text")); // NOI18N

        structure2ResidueLabel.setText(org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.structure2ResidueLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(solveButton, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.solveButton.text")); // NOI18N
        solveButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                solveButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel2Layout = new javax.swing.GroupLayout(jPanel2);
        jPanel2.setLayout(jPanel2Layout);
        jPanel2Layout.setHorizontalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addComponent(structure1Label, javax.swing.GroupLayout.PREFERRED_SIZE, 92, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(structure2Label, javax.swing.GroupLayout.PREFERRED_SIZE, 92, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(structure2ResidueLabel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(solveButton)
                .addGap(0, 0, Short.MAX_VALUE))
        );
        jPanel2Layout.setVerticalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(structure1Label, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(structure2Label, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(structure2ResidueLabel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(solveButton))
                .addGap(0, 0, Short.MAX_VALUE))
        );

        org.openide.awt.Mnemonics.setLocalizedText(jButton15, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jButton15.text")); // NOI18N
        jButton15.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton15ActionPerformed(evt);
            }
        });

        jPanel3.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jPanel3.border.title"))); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jButton16, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jButton16.text")); // NOI18N
        jButton16.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton16ActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel3Layout = new javax.swing.GroupLayout(jPanel3);
        jPanel3.setLayout(jPanel3Layout);
        jPanel3Layout.setHorizontalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel3Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jButton16)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel3Layout.setVerticalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jButton16)
        );

        org.openide.awt.Mnemonics.setLocalizedText(jButton17, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jButton17.text")); // NOI18N
        jButton17.setActionCommand(org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.jButton17.actionCommand")); // NOI18N
        jButton17.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton17ActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(exportSSButton, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.exportSSButton.text")); // NOI18N
        exportSSButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                exportSSButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(ConvertSSToStructureButton, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.ConvertSSToStructureButton.text")); // NOI18N
        ConvertSSToStructureButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ConvertSSToStructureButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(exceptionButton, org.openide.util.NbBundle.getMessage(DevelTestTopComponent.class, "DevelTestTopComponent.exceptionButton.text")); // NOI18N
        exceptionButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                exceptionButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jPanel3, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(jPanel2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                                .addComponent(hydrogenBondsButton)
                                .addGap(39, 39, 39)
                                .addComponent(jButton13)
                                .addGap(40, 40, 40)
                                .addComponent(jButton15)
                                .addGap(37, 37, 37))
                            .addComponent(jComboBox1, javax.swing.GroupLayout.PREFERRED_SIZE, 260, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(residuesP, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addGroup(layout.createSequentialGroup()
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                                        .addComponent(jButton2, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                        .addComponent(jButton1, javax.swing.GroupLayout.Alignment.LEADING))
                                    .addComponent(jButton8)
                                    .addComponent(exportSSButton))
                                .addGap(29, 29, 29)
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                    .addGroup(layout.createSequentialGroup()
                                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addComponent(ConvertSSToStructureButton)
                                            .addComponent(jButton17))
                                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addGroup(layout.createSequentialGroup()
                                                .addGap(55, 55, 55)
                                                .addComponent(jButton9, javax.swing.GroupLayout.PREFERRED_SIZE, 118, javax.swing.GroupLayout.PREFERRED_SIZE))
                                            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                                .addComponent(exceptionButton))))
                                    .addGroup(layout.createSequentialGroup()
                                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                            .addComponent(jButton5, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                            .addComponent(jButton11))
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addComponent(jButton4, javax.swing.GroupLayout.Alignment.TRAILING)
                                            .addComponent(jButton10, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, 103, javax.swing.GroupLayout.PREFERRED_SIZE)))))
                            .addComponent(widestEdgesP, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(hydrogenBondsButton)
                    .addComponent(jButton13)
                    .addComponent(jButton15))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 25, Short.MAX_VALUE)
                .addComponent(jPanel3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jComboBox1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(widestEdgesP, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(residuesP, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(jButton9)
                        .addGap(25, 25, 25))
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jButton8)
                            .addComponent(jButton17))
                        .addGap(2, 2, 2)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jButton2)
                            .addComponent(jButton11)
                            .addComponent(jButton4))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jButton1)
                            .addComponent(jButton5)
                            .addComponent(jButton10))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(exportSSButton)
                            .addComponent(ConvertSSToStructureButton)
                            .addComponent(exceptionButton)))))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed
        Functions.removeWaterResidues(new HashSet<>(this.sc.getStructures()));

        switch (this.jComboBox1.getSelectedIndex()) {
            case 0:
                this.testNWidestChannels();
                break;
            case 1:
                this.testResidueChannels();
                break;
        }

    }//GEN-LAST:event_jButton1ActionPerformed

    private void startSurfaceComputationThread() {
        Runnable r = new Runnable() {
            @Override
            public void run() {
                try {
                    recomputationWorker();
                } catch (InterruptedException ex) {
                    startSurfaceComputationThread();
                }
            }
        };

        new Thread(r).start();
    }

    private void recomputationWorker() throws InterruptedException {
//        while (surfaceWorkerContinue) {
//            try {
//                if (!minProbesStack.isEmpty()) {
//                    if (tasks != null && tasks.size() > 0) {
//                        for (RequestProcessor.Task t : tasks) {
//                            t.cancel();
//                        }
//                        tasks.clear();
//                    }
//                    minProbesStack.clear();
//                    nWidestTest.actionPerformed(null);
//
//                    if (nWidestTest.getRenderSurface()) {
//                        final List<Vector4f> spheres = nWidestTest.getSurfaceSpheres();
//                        for (int i = 0; i < surfaceSubdivisions.size(); i++) {
//                            final int subdivision = surfaceSubdivisions.get(i);
//
//                            Runnable r = new Runnable() {
//                                @Override
//                                public void run() {
//                                    RenderManager.sphereSurfaceStrategy.computeSurface(spheres, subdivision);
//
//                                    WindowManager.getDefault().invokeWhenUIReady(new Runnable() {
//                                        @Override
//                                        public void run() {
//                                            RenderingRefresher.requestRefresh();
//                                        }
//                                    });
//
//                                }
//                            };
//                            RequestProcessor.Task task = rp.create(r);
//                            tasks.add(task);
//                            task.schedule(0);
//
//                            Thread.sleep(20);
//
//                            if (!minProbesStack.isEmpty()) {
//                                if (task != null) {
//                                    task.cancel();
//                                }
//                                break;
//                            }
//                        }
//                    }
//
//                    RenderingRefresher.requestRefresh();
//                } else {
//                    Thread.sleep(20);
//                }
//            } catch (NullPointerException ex) {
//            }
//        }
    }

    private float getMaxSliderValue() {
        return ((float) this.jSlider1.getValue()) / 1000;
    }

    private float getMinSliderValue() {
        return ((float) this.jSlider3.getValue()) / 1000;
    }

    private float getDistanceSliderValue() {
        return ((float) this.distanceSlider.getValue()) / 100;
    }

    private void jComboBox1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jComboBox1ActionPerformed

        this.setEnablePanel(widestEdgesP, false);
        this.setEnablePanel(residuesP, false);

        switch (this.jComboBox1.getSelectedIndex()) {
            case 0:
                this.setEnablePanel(widestEdgesP, true);
                break;
            case 1:
                this.setEnablePanel(residuesP, true);
                break;
        }
    }//GEN-LAST:event_jComboBox1ActionPerformed

    private void jButton4ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton4ActionPerformed
        //KinectWindow.run();
    }//GEN-LAST:event_jButton4ActionPerformed

    private void jButton5ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton5ActionPerformed
        AStarSearchTest test = new AStarSearchTest();
        test.run();
    }//GEN-LAST:event_jButton5ActionPerformed

    private void jButton6ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton6ActionPerformed
        if (this.sc.isEmpty()) {
            return;
        }

        Site bs = siteController.getSites(this.sc.getFirstStructure()).get(0);

        bs.calculatePosition();

        this.residuesStartTB.setText(String.format("%.3f", bs.getPosition().x) + ";"
                + String.format("%.3f", bs.getPosition().y) + ";"
                + String.format("%.3f", bs.getPosition().z));
    }//GEN-LAST:event_jButton6ActionPerformed

    private void jButton7ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton7ActionPerformed
        this.testAmongResiduesChannels();
    }//GEN-LAST:event_jButton7ActionPerformed

    private void jButton8ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton8ActionPerformed
        TriangulationRefinementTest ref = new TriangulationRefinementTest();
        ref.runTest();
    }//GEN-LAST:event_jButton8ActionPerformed

    private void jButton2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton2ActionPerformed
        //JOCLSample.testJOCL();
        //System.out.println(System.getProperty("java.library.path"));
        //JOCLSimpleMandelbrot.runMandelbrot();
    }//GEN-LAST:event_jButton2ActionPerformed

    private void jButton9ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton9ActionPerformed
//        File idxFile = new File("D:/author_test.idx");
//        File targetDir = new File("D:/PDBTest");
//
//        C3AllPDBsTest test = new C3AllPDBsTest(idxFile, targetDir);
//
//        test.run();
    }//GEN-LAST:event_jButton9ActionPerformed

    private void jButton10ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton10ActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_jButton10ActionPerformed

    private void jCheckBox3ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jCheckBox3ActionPerformed
        if (this.nWidestTest != null) {
            this.nWidestTest.renderTestingSpheres(jCheckBox3.isSelected());
        }

        RenderingRefresher.requestRefresh();
    }//GEN-LAST:event_jCheckBox3ActionPerformed

    private void jCheckBox2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jCheckBox2ActionPerformed
        RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);

        if (this.nWidestTest != null) {
            this.nWidestTest.renderSurface(this.jCheckBox2.isSelected());
        }

        if (sc.getStructures().size() > 0) {
            Structure structure = sc.getFirstStructure();
            
            if (jCheckBox2.isSelected()) {
                renderManager.activateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_LIVE_SURFACE);
            } else {
                renderManager.deactivateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_LIVE_SURFACE);
            }
        }

        RenderingRefresher.requestRefresh();
    }//GEN-LAST:event_jCheckBox2ActionPerformed

    private void jButton3ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton3ActionPerformed
        Site bs = siteController.getSites(this.sc.getFirstStructure()).get(0);

        bs.calculatePosition();

        this.centerPointTB.setText(String.format("%.3f", bs.getPosition().x) + ";"
                + String.format("%.3f", bs.getPosition().y) + ";"
                + String.format("%.3f", bs.getPosition().z));

        this.testNWidestChannels();
    }//GEN-LAST:event_jButton3ActionPerformed

    private void centerPointTBActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_centerPointTBActionPerformed
        if (nWidestTest != null) {
            nWidestTest.requestRecompute();
        }
    }//GEN-LAST:event_centerPointTBActionPerformed

    private void jSlider3StateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_jSlider3StateChanged
        this.minWidth.setText(String.format("%.2f", this.getMinSliderValue()));

        if (this.jCheckBox1.isSelected()) {
            this.testNWidestChannels();
        }
    }//GEN-LAST:event_jSlider3StateChanged

    private void distanceSliderStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_distanceSliderStateChanged
        this.distance.setText(String.format("%.2f", this.getDistanceSliderValue()));

        if (this.jCheckBox1.isSelected()) {
            this.testNWidestChannels();
        }
    }//GEN-LAST:event_distanceSliderStateChanged

    private void jSlider1StateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_jSlider1StateChanged
        this.maxWidth.setText(String.format("%.2f", this.getMaxSliderValue()));

        if (this.jCheckBox1.isSelected()) {
            this.testNWidestChannels();
        }
    }//GEN-LAST:event_jSlider1StateChanged

    private void jButton11ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton11ActionPerformed
        if (this.sc.isEmpty()) {
            return;
        }

        Structure cs = this.sc.getFirstActiveStructure();

        AtomsStability as = new AtomsStability();
        as.compute(cs);

        cs.setAtomsColors(as.getAtomsColors());

        this.renderManager.activateStructureRenderingType(cs, StructureRenderingType.STRUCTURE_ATOM_COLOR);

    }//GEN-LAST:event_jButton11ActionPerformed

    private void jButton12ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton12ActionPerformed
        if (this.jCheckBox1.isSelected()) {
            this.nWidestTest.requestRecompute();
            this.testNWidestChannels();
        }
    }//GEN-LAST:event_jButton12ActionPerformed

    private void hydrogenBondsButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_hydrogenBondsButtonActionPerformed
        if (!structureController.getActiveStructures().isEmpty()) {
            if (hydrogenBondsButton.isSelected()) {
                for (Structure struct : structureController.getActiveStructures()) {
                    if (!struct.isHydrogenPresent()) {
                        Functions.computeHydrogens(Collections.singleton(struct));
                    }

                    if (struct.getHydrogenBonds().isEmpty()) {
                        HydrogenBondsComputation.computeHydrogenBonds(struct);
                    }
                }
                renderManager.activateStructureRenderingType(StructureRenderingType.STRUCTURE_HYDROGEN_BONDS, true);
            } else {
                renderManager.deactivateStructureRenderingType(StructureRenderingType.STRUCTURE_HYDROGEN_BONDS, true);
            }
        }
    }//GEN-LAST:event_hydrogenBondsButtonActionPerformed

    private void jButton13ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton13ActionPerformed
    }//GEN-LAST:event_jButton13ActionPerformed

    private void jButton14ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton14ActionPerformed
        Structure structure = structureController.getFirstActiveStructure();
        PseudoDynamicsGenerator.create(structure, (int) this.jSpinner1.getValue(), (float) maxJitterSpinner.getValue());

        structureController.updateStructure(structure);

        RenderingRefresher.requestRefresh();
    }//GEN-LAST:event_jButton14ActionPerformed

    private void solveButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_solveButtonActionPerformed
        // strukture vuci ktere se budou hledat kolize
        Structure structure1 = structureController.getStructure(this.structure1Label.getText());

        // pomocna struktura obsahujici pozadovane residuum
        Structure structure2 = structureController.getStructure(this.structure2Label.getText());
        Residue residue = structure2.findResidue(this.structure2ResidueLabel.getText());

        // ziskam si vsechny kolize
        Set<Collision> collisions = CollisionExample.solveCollision(structure1, residue, 0);

        // ziskam si IDcka koliznich atomu
        List<List<Integer>> intersectionLists = CollisionExample.getIntersectionLists(collisions);

        // aktivuji renderovaci strategii a ziskam si na ni odkaz
        renderManager.activateStructureRenderingType(structure1, StructureRenderingType.STRUCTURE_SPHERE_COLLISIONS);
        renderManager.activateStructureRenderingType(structure2, StructureRenderingType.STRUCTURE_SPHERE_COLLISIONS);
        StructureRenderingStrategy rs = renderManager.getStructureRenderingStrategy(StructureRenderingType.STRUCTURE_SPHERE_COLLISIONS);

        // vyrenderuji kolize
        ((SphereIntersectionStrategy) rs).renderCollisions(structure1, residue, intersectionLists);
    }//GEN-LAST:event_solveButtonActionPerformed

    private void jButton15ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton15ActionPerformed

        Structure structure = structureController.getFirstActiveStructure();
        RenderableStructure rs = renderManager.getRenderableStructure(structure);

        Vector3f pos = new Vector3f(1f, 0f, 0f);

        for (Atom a : structure.getAllAtoms()) {
            a.getPosition().add(pos);
        }

        pos.negate();

        structureController.updateStructure(structure);
        //Vector3f translation = new Vector3f(rs.getTranslation());
        //translation.add(pos);
        //rs.getTranslation().set(new Vector3f());
        //rs.setTranslation(new Vector3f());
        //rs.updateTransformation();

        RenderingRefresher.requestRefresh();
    }//GEN-LAST:event_jButton15ActionPerformed

    private void jButton16ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton16ActionPerformed
        if (renderManager.isStructureRenderingTypePresent(StructureRenderingType.STRUCTURE_VOLUME_OPACITY_CUBES)) {
            renderManager.deactivateStructureRenderingType(StructureRenderingType.STRUCTURE_VOLUME_OPACITY_CUBES, true);
        } else {
            renderManager.activateStructureRenderingType(StructureRenderingType.STRUCTURE_VOLUME_OPACITY_CUBES, true);
        }
        RenderingRefresher.requestRefresh();
    }//GEN-LAST:event_jButton16ActionPerformed

    private void jButton17ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton17ActionPerformed
        if (this.sc.isEmpty()) {
            return;
        }

        Structure cs = this.sc.getFirstActiveStructure();

        //cs.setAtomsColors(as.getAtomsColors());
        this.renderManager.activateStructureRenderingType(cs, StructureRenderingType.STRUCTURE_PARTIAL_CHARGE);
    }//GEN-LAST:event_jButton17ActionPerformed

    private void exportSSButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_exportSSButtonActionPerformed
        // generate SS file
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        Structure structure = sc.getFirstActiveStructure();
        RenderableStructure renderable = renderManager.getRenderableStructure(structure);
        PrintWriter writer;
        try {
            writer = new PrintWriter(new FileOutputStream(new File("SS_" + structure.getName() + ".csv"), false));
            writer.println("x,y,z,type");
            for (Atom alpha : structure.getCAlphaAtoms()) {
                Vector4f pos = new Vector4f(alpha.getPosition());
                pos.w = 1;
                Matrix4f m = new Matrix4f(renderable.getTransformation());
                m.transpose();
                m.transform(pos);
                writer.println(pos.x + "," + pos.y + "," + pos.z + "," + (alpha.getResidue().getSecondaryStructureFamily() == SecondaryStructureTypeFamily.UNDEFINED ? SecondaryStructureTypeFamily.COIL : alpha.getResidue().getSecondaryStructureFamily()));
            }
            writer.close();
        } catch (FileNotFoundException ex) {
            Exceptions.printStackTrace(ex);
        }

    }//GEN-LAST:event_exportSSButtonActionPerformed

    private void ConvertSSToStructureButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_ConvertSSToStructureButtonActionPerformed
        JFileChooser chooser = new JFileChooser();

        // load positions
        chooser.setDialogTitle("Choose a SS file");
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();

        PrintWriter writer = null;
        try {
            writer = new PrintWriter(file.getName() + ".pqr", "UTF-8");
        } catch (FileNotFoundException | UnsupportedEncodingException ex) {
            Exceptions.printStackTrace(ex);
        }

        if (writer != null) {
            BufferedReader br = null;
            try {
                br = new BufferedReader(new FileReader(file));
                String line = br.readLine();
                boolean notfirst = false;
                int i = 0;
                while (line != null) {
                    StringBuilder sb = new StringBuilder();
                    String[] data = line.split(",");

                    if (notfirst) {
                        i++;
                        sb.append("ATOM   ").append(i).append(" N PCA  A  ").append(i).append(" ");
                        sb.append(data[0]).append("  ");
                        sb.append(data[1]).append("  ");
                        sb.append(data[2]).append("  0 0");

                        String result = sb.toString();
                        writer.println(result);
                    }
                    notfirst = true;
                    line = br.readLine();
                }
            } catch (FileNotFoundException ex) {
                Exceptions.printStackTrace(ex);
            } catch (IOException ex) {
                Exceptions.printStackTrace(ex);
            }
            writer.close();
        }

    }//GEN-LAST:event_ConvertSSToStructureButtonActionPerformed

    private void exceptionButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_exceptionButtonActionPerformed
        throw new RuntimeException("Exception");
//        Logger logger = Logger.getLogger(getClass().getName());
//        logger.log(Level.SEVERE, "Manual exception", new Exception("Manual exception"));
    }//GEN-LAST:event_exceptionButtonActionPerformed

    private void setEnablePanel(JPanel panel, boolean state) {
        panel.setEnabled(state);

        for (Component com : panel.getComponents()) {
            com.setEnabled(state);
        }
    }
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton ConvertSSToStructureButton;
    private javax.swing.JLabel centerPoint;
    private javax.swing.JLabel centerPoint1;
    private javax.swing.JLabel centerPoint2;
    private javax.swing.JTextField centerPointTB;
    private javax.swing.JLabel distance;
    private javax.swing.JLabel distanceLBL;
    private javax.swing.JSlider distanceSlider;
    private javax.swing.JButton exceptionButton;
    private javax.swing.JButton exportSSButton;
    private javax.swing.JToggleButton hydrogenBondsButton;
    private javax.swing.JTextPane includedItems;
    private javax.swing.JButton jButton1;
    private javax.swing.JButton jButton10;
    private javax.swing.JButton jButton11;
    private javax.swing.JButton jButton12;
    private javax.swing.JButton jButton13;
    private javax.swing.JButton jButton14;
    private javax.swing.JButton jButton15;
    private javax.swing.JButton jButton16;
    private javax.swing.JButton jButton17;
    private javax.swing.JButton jButton2;
    private javax.swing.JButton jButton3;
    private javax.swing.JButton jButton4;
    private javax.swing.JButton jButton5;
    private javax.swing.JButton jButton6;
    private javax.swing.JButton jButton7;
    private javax.swing.JButton jButton8;
    private javax.swing.JButton jButton9;
    private javax.swing.JCheckBox jCheckBox1;
    private javax.swing.JCheckBox jCheckBox2;
    private javax.swing.JCheckBox jCheckBox3;
    private javax.swing.JComboBox<String> jComboBox1;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel6;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JSlider jSlider1;
    private javax.swing.JSlider jSlider3;
    private javax.swing.JSpinner jSpinner1;
    private javax.swing.JSpinner maxJitterSpinner;
    private javax.swing.JLabel maxWidth;
    private javax.swing.JLabel minWidth;
    private javax.swing.JPanel residuesP;
    private javax.swing.JTextField residuesStartTB;
    private javax.swing.JButton solveButton;
    private javax.swing.JTextField structure1Label;
    private javax.swing.JTextField structure2Label;
    private javax.swing.JTextField structure2ResidueLabel;
    private javax.swing.JPanel widestEdgesP;
    // End of variables declaration//GEN-END:variables

    @Override
    public void componentOpened() {
        // TODO add custom code on component opening
    }

    @Override
    public void componentClosed() {
        // TODO add custom code on component closing
    }

    void writeProperties(java.util.Properties p) {
        // better to version settings since initial version as advocated at
        // http://wiki.apidesign.org/wiki/PropertyFiles
        p.setProperty("version", "1.0");
        // TODO store your settings
    }

    void readProperties(java.util.Properties p) {
        String version = p.getProperty("version");
        // TODO read your settings according to their version
    }

    private Set<String> parseIncludedItems() {
        Set<String> items = new HashSet<>(Arrays.asList(this.includedItems.getText().split(";")));

        return items;
    }

    private void testNWidestChannels() {
        if (this.nWidestTest == null) {
            this.nWidestTest = new NWidestEdgesTest();
        }

        //nWidestTest.setNumberOfChannels(Integer.parseInt(this.jTextField1.getText()));
        nWidestTest.setMinEdgeWidth(this.getMinSliderValue());
        nWidestTest.setMaxDistance(this.getDistanceSliderValue());
        nWidestTest.setMaxEdgeWidth(this.getMaxSliderValue());
        nWidestTest.setCenter(this.parseVector(this.centerPointTB.getText()));
        nWidestTest.setIncludedItems(this.parseIncludedItems());

        this.minProbesStack.add(this.getMinSliderValue());
//        if (nWidestTest.getSurfaceSpheres() != null) {
//
//        }
        //sc.getStructures().get(0).getBindingSites().get(0).recalculatePosition();
        //nWidestTest.setCenter(sc.getStructures().get(0).getBindingSites().get(0).getPosition());

        //this.rm.refresh();
    }

    private void testAmongResiduesChannels() {
        if (this.residueComp == null) {
            this.residueComp = new ResidueChannelComputation();
        }

        this.residueComp.setActiveSite(this.parseVector(this.residuesStartTB.getText()));
        this.residueComp.getParams().setTunnelCount(1);
        this.residueComp.setResidues(this.sc.getFirstStructure().getResidues());
        this.residueComp.setTriangulator(new DelaunayTriangulatorOld());

        // TunnelResult result = this.residueComp.compute();
        // Converts Caver2Tunnels to Tunnels
        // !!! NOT TESTED
        List<Tunnel> tunnels = new ArrayList<>();
        TunnelResult result = new TunnelResult();
        Caver2TunnelResult c2tunnels = this.residueComp.compute();
        for (Caver2Tunnel c2t : c2tunnels.getTunnels()) {
            Tunnel t = new Tunnel(c2t);
            t.setTunnelResult(result);
            tunnels.add(t);
        }
        result.addTunnels(tunnels);

        this.addResultToUI(result);
    }

    private void addResultToUI(TunnelResult result) {
//        Structure cStructure = this.sc.getStructures().get(0);
//
//        BindingSite bs = new BindingSite(0, cStructure.getStructure());
//
//        TunnelResult computedChannels = new TunnelResult(0, bs, new HashSet<String>());
//
//        List<Tunnel> resultingChannels = new ArrayList<Tunnel>();
//
//        int id = 0;
//        Random numGen = new Random();
//        for(int i = 0; i < result.getTunnelCount(); i++)
//        {
////            for (int j = 0; j < result.getGroup(i).getChannelCount(); j++) {
////
////                Channel channel = result.getGroup(i).getChannel(j);
////                List<Vector3f> colors = new ArrayList<Vector3f>();
////
////                Vector3f col = new Vector3f(numGen.nextFloat(), numGen.nextFloat(), numGen.nextFloat());
////
////                for(int s = 0; s < channel.getSpheres().size(); s++)
////                    colors.add(col);
////
////                channel.setId(id++);
////                channel.setColorProfile(cStructure.getColorProfile());
////
////                resultingChannels.add(channel);
////            }
//
//	    resultingChannels.addAll(result.getTunnel(i).getTunnelSnapshots());
//        }
//
//        computedChannels.addTunnels(resultingChannels);
//        TunnelController channelCtrl = Lookup.getDefault().lookup(TunnelController.class);
//        channelCtrl.addChannelSet(cStructure, computedChannels);
    }

    private void testResidueChannels() {
        ResidueChannelTest test = new ResidueChannelTest();
        test.actionPerformed(null);

    }

    private Vector3f parseVector(String str) {
        Vector3f pos = new Vector3f();

        String[] splitted = str.split(";");
        pos.x = Float.parseFloat(splitted[0]);
        pos.y = Float.parseFloat(splitted[1]);
        pos.z = Float.parseFloat(splitted[2]);

        return pos;
    }

    private Site parseBindingSite(String str, int id, Structure struct) {
        Site bs = new Site(struct, SiteSource.CUSTOM);
        bs.setExternalId(id);
        bs.setPosition(this.parseVector(str));

        return bs;
    }

    @Override
    public void centerPointChanged(CenterPointEvent e) {
        Vector3f point = e.getCenterPoint();
        this.centerPointTB.setText(Float.toString(point.x) + ";" + Float.toString(point.y) + ";" + Float.toString(point.z));

        this.testNWidestChannels();
    }
    
    
//    @OnStart
    public static class Registration implements Runnable {

        @Override
        public void run() {
            if (!DebugUtils.isDebugEnabled()) {
                // AJ: I was not able to find hidden file object
//                FileObject develHiddenFile = FileUtil.getConfigRoot()
//                        .getFileObject("Menu/Development_hidden");
//                
//                if (develHiddenFile != null) {
//                    try {
//                        develHiddenFile.delete();
//                    } catch (IOException ex) {
//                        log.error(ex);
//                    }
//                }

                // disable this component registration
                // add <file name="Development_hidden"/> to Menu folder
                FileObject menuFolder = FileUtil.getConfigRoot().getFileObject("Menu");
                if (menuFolder != null) {
                    try {
                        menuFolder.createData("Development_hidden");
                    } catch (IOException ex) {
                        log.error(ex);
                    }
                }
            }
        }
        
    }
    
}
