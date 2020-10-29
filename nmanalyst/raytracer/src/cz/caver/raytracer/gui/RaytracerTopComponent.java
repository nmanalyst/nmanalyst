package cz.caver.raytracer.gui;

import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.primary.Atom;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.raytracer.RayCaster;
import cz.caver.raytracer.RayTracer;
import cz.caver.raytracer.primitive.Light;
import cz.caver.raytracer.primitive.Material;
import cz.caver.raytracer.primitive.Sphere;
import cz.caver.raytracer.utils.Vector3D;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.StructureRenderingType;
import cz.caver.renderer.TunnelRenderingType;
import cz.caver.renderer.buffer.ColoredGeomBuffer;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.strategy.deprecated.LevelSetSurfaceStrategy;
import cz.caver.renderer.strategy.deprecated.TunnelDetailedStrategy;
import cz.caver.renderer.strategy.deprecated.TunnelSimpleMeshStrategy;
import java.awt.Color;
import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;
import javax.swing.DefaultComboBoxModel;
import org.openide.util.Lookup;
import org.openide.windows.TopComponent;

/**
 * Top component which displays something.
 */
//@ConvertAsProperties(
//    dtd = "-//cz.caver.raytracer.gui//Raytracer//EN",
//autostore = false)
//@TopComponent.Description(
//    preferredID = "RaytracerTopComponent",
////iconBase="SET/PATH/TO/ICON/HERE",
//persistenceType = TopComponent.PERSISTENCE_ALWAYS)
//@TopComponent.Registration(mode = "settings", openAtStartup = false)
//@ActionID(category = "Window", id = "cz.caver.raytracer.gui.RaytracerTopComponent")
//@ActionReference(path = "Menu/Window" /*, position = 333 */)
//@TopComponent.OpenActionRegistration(
//    displayName = "#CTL_RaytracerAction",
//preferredID = "RaytracerTopComponent")
//@Messages({
//    "CTL_RaytracerAction=Raytracer",
//    "CTL_RaytracerTopComponent=Raytracer Window",
//    "HINT_RaytracerTopComponent=This is a Raytracer window"
//})
public final class RaytracerTopComponent extends TopComponent implements StructureListener {

    StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    /**
     * Combo box model for first loaded structure.
     */
    private DefaultComboBoxModel<Structure> structureComboBoxModel;
    // private RayTracer rayTracer = new RayTracer();
    private int run;

    public RaytracerTopComponent() {
        initComponents();
        //setName(Bundle.CTL_RaytracerTopComponent());
        //setToolTipText(Bundle.HINT_RaytracerTopComponent());

        structureComboBoxModel = (DefaultComboBoxModel<Structure>) structureComboBox.getModel();
        // all currently loaded structure selection are added to the combo box
        for (Structure structure : structureController.getStructures()) {
            structureComboBoxModel.addElement(structure);
        }
        this.labelCamera.setText("Camera: " + RayTracer.settings.getCameraPosition().toString());

        this.textFiledCamX.setText(String.valueOf(RayTracer.settings.getCameraPosition().getX()));
        this.textFiledCamY.setText(String.valueOf(RayTracer.settings.getCameraPosition().getY()));
        this.textFiledCamZ.setText(String.valueOf(RayTracer.settings.getCameraPosition().getZ()));
        this.textFiledDir.setText(String.valueOf(RayTracer.settings.getCameraDirection()));

        this.labelCamera.setText("Camera: " + RayTracer.settings.getCameraPosition().toString() + " dir: " + RayTracer.settings.getCameraDirection());
        this.labelResult.setText("Result: " + RayCaster.scene.getPrimitives().size());

        DisplayManager dm;
        dm = Lookup.getDefault().lookup(DisplayManager.class);

        Camera camera = dm.getCamera(DisplayType.DEFAULT);

        System.out.println("Original Camera: " + camera.getPos().toString());
        System.out.println("My Cameraposition before change: " + RayTracer.settings.getCameraPosition().toString());

        RayTracer.settings.getCameraPosition().setX(camera.getPos().getX());
        RayTracer.settings.getCameraPosition().setY(camera.getPos().getY());
        RayTracer.settings.getCameraPosition().setZ(camera.getPos().getZ());



        //this.labelCamera.setText("Camera: " + RayTracer.settings.getCameraPosition().toString() + " dir: " + RayTracer.settings.getCameraDirection());

        this.textFiledCamX.setText(String.valueOf(RayTracer.settings.getCameraPosition().getX()));
        this.textFiledCamY.setText(String.valueOf(RayTracer.settings.getCameraPosition().getY()));
        this.textFiledCamZ.setText(String.valueOf(RayTracer.settings.getCameraPosition().getZ()));

        this.textFiledDir.setText(String.valueOf(RayTracer.settings.getCameraDirection()));

        this.run = 0;
        init();
    }

    private void init() {
        structureController.addStructureListener(this);
    }

    private Structure getStructure() {
        return (Structure) structureComboBoxModel.getSelectedItem();
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        structureComboBox = new javax.swing.JComboBox<Structure>();
        buttonCreate = new javax.swing.JButton();
        buttonRender = new javax.swing.JButton();
        labelResult = new javax.swing.JLabel();
        labelRender = new javax.swing.JLabel();
        buttonChange = new javax.swing.JButton();
        labelCamera = new javax.swing.JLabel();
        labelAtom = new javax.swing.JLabel();
        textFiledCamX = new javax.swing.JTextField();
        textFiledCamY = new javax.swing.JTextField();
        textFiledCamZ = new javax.swing.JTextField();
        labelResolution = new javax.swing.JLabel();
        textWidth = new javax.swing.JTextField();
        textHeight = new javax.swing.JTextField();
        jButton1 = new javax.swing.JButton();
        textFiledDir = new javax.swing.JTextField();

        structureComboBox.setToolTipText(org.openide.util.NbBundle.getMessage(RaytracerTopComponent.class, "RaytracerTopComponent.structureComboBox.toolTipText")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(buttonCreate, org.openide.util.NbBundle.getMessage(RaytracerTopComponent.class, "RaytracerTopComponent.buttonCreate.text")); // NOI18N
        buttonCreate.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                buttonCreateActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(buttonRender, org.openide.util.NbBundle.getMessage(RaytracerTopComponent.class, "RaytracerTopComponent.buttonRender.text")); // NOI18N
        buttonRender.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                buttonRenderActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(labelResult, org.openide.util.NbBundle.getMessage(RaytracerTopComponent.class, "RaytracerTopComponent.labelResult.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(labelRender, org.openide.util.NbBundle.getMessage(RaytracerTopComponent.class, "RaytracerTopComponent.labelRender.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(buttonChange, org.openide.util.NbBundle.getMessage(RaytracerTopComponent.class, "RaytracerTopComponent.buttonChange.text")); // NOI18N
        buttonChange.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                buttonChangeActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(labelCamera, org.openide.util.NbBundle.getMessage(RaytracerTopComponent.class, "RaytracerTopComponent.labelCamera.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(labelAtom, org.openide.util.NbBundle.getMessage(RaytracerTopComponent.class, "RaytracerTopComponent.labelAtom.text")); // NOI18N

        textFiledCamX.setText(org.openide.util.NbBundle.getMessage(RaytracerTopComponent.class, "RaytracerTopComponent.textFiledCamX.text")); // NOI18N

        textFiledCamY.setText(org.openide.util.NbBundle.getMessage(RaytracerTopComponent.class, "RaytracerTopComponent.textFiledCamY.text")); // NOI18N

        textFiledCamZ.setText(org.openide.util.NbBundle.getMessage(RaytracerTopComponent.class, "RaytracerTopComponent.textFiledCamZ.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(labelResolution, org.openide.util.NbBundle.getMessage(RaytracerTopComponent.class, "RaytracerTopComponent.labelResolution.text")); // NOI18N

        textWidth.setText(org.openide.util.NbBundle.getMessage(RaytracerTopComponent.class, "RaytracerTopComponent.textWidth.text")); // NOI18N

        textHeight.setText(org.openide.util.NbBundle.getMessage(RaytracerTopComponent.class, "RaytracerTopComponent.textHeight.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jButton1, org.openide.util.NbBundle.getMessage(RaytracerTopComponent.class, "RaytracerTopComponent.jButton1.text")); // NOI18N
        jButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });

        textFiledDir.setText(org.openide.util.NbBundle.getMessage(RaytracerTopComponent.class, "RaytracerTopComponent.textFiledDir.text")); // NOI18N

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(labelResult, javax.swing.GroupLayout.DEFAULT_SIZE, 221, Short.MAX_VALUE)
                            .addComponent(labelAtom, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addGap(113, 113, 113))
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(labelResolution, javax.swing.GroupLayout.PREFERRED_SIZE, 132, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(labelCamera, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addGroup(layout.createSequentialGroup()
                                .addGap(0, 0, Short.MAX_VALUE)
                                .addComponent(buttonRender))
                            .addGroup(layout.createSequentialGroup()
                                .addComponent(structureComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(buttonCreate))
                            .addGroup(layout.createSequentialGroup()
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                                    .addComponent(labelRender, javax.swing.GroupLayout.Alignment.LEADING)
                                    .addGroup(javax.swing.GroupLayout.Alignment.LEADING, layout.createSequentialGroup()
                                        .addComponent(textWidth, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(textHeight, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(jButton1))
                            .addGroup(layout.createSequentialGroup()
                                .addComponent(textFiledCamX, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(textFiledCamY, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(textFiledCamZ, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(textFiledDir, javax.swing.GroupLayout.PREFERRED_SIZE, 31, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(buttonChange)))
                        .addContainerGap())))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(structureComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(buttonCreate))
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addGap(31, 31, 31)
                        .addComponent(labelResult))
                    .addGroup(layout.createSequentialGroup()
                        .addGap(47, 47, 47)
                        .addComponent(labelAtom)))
                .addGap(18, 18, 18)
                .addComponent(labelResolution)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(textWidth, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(textHeight, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jButton1))
                .addGap(9, 9, 9)
                .addComponent(labelCamera)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(buttonChange)
                    .addComponent(textFiledCamX, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(textFiledCamY, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(textFiledCamZ, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(textFiledDir, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 65, Short.MAX_VALUE)
                .addComponent(buttonRender)
                .addGap(3, 3, 3)
                .addComponent(labelRender)
                .addGap(25, 25, 25))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void buttonCreateActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_buttonCreateActionPerformed


        Structure structure = (Structure) structureComboBoxModel.getSelectedItem();


        Vector3D col = new Vector3D(1, 1, 1);
        RayCaster.scene.addLight(new Light(new Vector3D(100, 0, 200), Color.WHITE.getRGB()));
        Atom a = new Atom();
        Vector3D max = new Vector3D(0, 0, 0);
        Vector3D min = new Vector3D(1000, 1000, 1000);

        for (Atom atom : structure.getAtoms()) {


            Vector3D position = new Vector3D(atom.getPosition().x, atom.getPosition().y, atom.getPosition().z);
            double radius = (double) Chemistry.getElementVDWRadius(atom);
            float[] colorf = null;//controller.getColorProfile(structure).getColor(atom);
            Color color = new Color(colorf[0], colorf[1], colorf[2]);
            Material material = new Material(color.getRGB(), new Vector3D(1, 1, 1), new Vector3D(1, 1, 1), new Vector3D(1, 1, 1));

            RayTracer.settings.setCameraPosition(position);
            RayCaster.scene.ResetScene();

            RayCaster.scene.addPrimitive(new Sphere(position, radius, material));

            max.setX(Math.max(max.getX(), position.getX()));
            max.setY(Math.max(max.getY(), position.getY()));
            max.setZ(Math.max(max.getZ(), position.getZ()));

            min.setX(Math.min(min.getX(), position.getX()));
            min.setY(Math.min(min.getY(), position.getY()));
            min.setZ(Math.min(min.getZ(), position.getZ()));


            a = atom;

        }

        // this.labelAtom.setText("max: " + max.toString() + ", min: " + min.toString() + ", radius: " + DataModel.getElementVDWRadius(a));
        System.out.println("min: " + min);
        System.out.println("max: " + max);

        // this.labelCamera.setText("Camera: " + RayTracer.settings.getCameraPosition().toString() + " dir: " + RayTracer.settings.getCameraDirection());
        System.out.println("My Cameraposition before change: " + RayTracer.settings.getCameraPosition().toString());




        this.labelResult.setText("Result:" + structure.toString() + " Atoms: " + RayCaster.scene.getPrimitives().size());
    }//GEN-LAST:event_buttonCreateActionPerformed

    private void buttonRenderActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_buttonRenderActionPerformed

        this.labelRender.setText("State: Start of RayTracer");

        RayTracer.run();
        this.run++;

        this.labelRender.setText("State: Run n. " + run + " finished");
    }//GEN-LAST:event_buttonRenderActionPerformed

    private void buttonChangeActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_buttonChangeActionPerformed
        // rayTracer.settings.getCameraPosition().setZ(rayTracer.settings.getCameraPosition().getZ() * (-1));

        RayTracer.settings.getCameraPosition().setX(Double.valueOf(this.textFiledCamX.getText()));
        RayTracer.settings.getCameraPosition().setY(Double.valueOf(this.textFiledCamX.getText()));
        RayTracer.settings.getCameraPosition().setZ(Double.valueOf(this.textFiledCamZ.getText()));
        RayTracer.settings.setCameraDirection(Double.valueOf(this.textFiledDir.getText()));


        this.labelCamera.setText("Camera: " + RayTracer.settings.getCameraPosition().toString() + " dir: " + RayTracer.settings.getCameraDirection());


    }//GEN-LAST:event_buttonChangeActionPerformed

    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed
        RayTracer.settings.setWidth(Integer.valueOf(this.textWidth.getText()));
        RayTracer.settings.setHeight(Integer.valueOf(this.textHeight.getText()));
        this.labelResolution.setText("w: " + RayTracer.settings.getWidth() + " h: " + RayTracer.settings.getHeight());
    }//GEN-LAST:event_jButton1ActionPerformed
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton buttonChange;
    private javax.swing.JButton buttonCreate;
    private javax.swing.JButton buttonRender;
    private javax.swing.JButton jButton1;
    private javax.swing.JLabel labelAtom;
    private javax.swing.JLabel labelCamera;
    private javax.swing.JLabel labelRender;
    private javax.swing.JLabel labelResolution;
    private javax.swing.JLabel labelResult;
    private javax.swing.JComboBox<Structure> structureComboBox;
    private javax.swing.JTextField textFiledCamX;
    private javax.swing.JTextField textFiledCamY;
    private javax.swing.JTextField textFiledCamZ;
    private javax.swing.JTextField textFiledDir;
    private javax.swing.JTextField textHeight;
    private javax.swing.JTextField textWidth;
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

    @Override
    public void structureAdded(StructureEvent e) {
        structureComboBoxModel.addElement(e.getStructure());
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        structureComboBoxModel.removeElement(e.getStructure());
    }

    @Override
    public void structureChanged(StructureEvent e) {
        //throw new UnsupportedOperationException("Not supported yet.");
    }

    public Mesh getMesh(Structure structure) {
        RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
        LevelSetSurfaceStrategy surfaceStrategy = (LevelSetSurfaceStrategy) renderManager.getStructureRenderingStrategy(StructureRenderingType.STRUCTURE_SURFACE);
        return surfaceStrategy.getMesh(structure);
    }

    public FloatBuffer getColors(Structure structure) {
        RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
        LevelSetSurfaceStrategy surfaceStrategy = (LevelSetSurfaceStrategy) renderManager.getStructureRenderingStrategy(StructureRenderingType.STRUCTURE_SURFACE);
        return surfaceStrategy.getColors(structure);
    }

    public Map<Tunnel, Mesh> getTunnelMesh(Structure structure) {
        Map<Tunnel, Mesh> resultingMesh = new HashMap<Tunnel, Mesh>();

        RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
        TunnelSimpleMeshStrategy tsms = (TunnelSimpleMeshStrategy) renderManager.getTunnelRenderingStrategy(TunnelRenderingType.TUNNEL_SURFACE);
        Map<Tunnel, GeomBuffer> tunnelGeomBuffers = tsms.getGeomBuffers();

        TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        for (TunnelResult tunnelResult : tunnelController.getTunnelResults(structure)) {
            for (Tunnel tunnel : tunnelResult.getTunnels()) {
                resultingMesh.put(tunnel, tunnelGeomBuffers.get(tunnel).getMesh());
            }
        }

        return resultingMesh;
    }

    public Map<Tunnel, Mesh> getTunnelDetailedMesh(Structure structure) {
        Map<Tunnel, Mesh> resultingMesh = new HashMap<Tunnel, Mesh>();

        RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
        TunnelDetailedStrategy tds = (TunnelDetailedStrategy) renderManager.getTunnelRenderingStrategy(TunnelRenderingType.TUNNEL_DETAILED_SURFACE);

        TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        for (TunnelResult tunnelResult : tunnelController.getTunnelResults(structure)) {
            for (Tunnel tunnel : tunnelResult.getTunnels()) {
                resultingMesh.put(tunnel, tds.getGeomBuffer(tunnel).getMesh());
            }
        }

        return resultingMesh;
    }

    public Map<Tunnel, FloatBuffer> getTunnelColors(Structure structure) {
        Map<Tunnel, FloatBuffer> resultingColors = new HashMap<Tunnel, FloatBuffer>();

        RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
        TunnelDetailedStrategy tds = (TunnelDetailedStrategy) renderManager.getTunnelRenderingStrategy(TunnelRenderingType.TUNNEL_DETAILED_SURFACE);

        TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        for (TunnelResult tunnelResult : tunnelController.getTunnelResults(structure)) {
            for (Tunnel tunnel : tunnelResult.getTunnels()) {
                resultingColors.put(tunnel, ((ColoredGeomBuffer) tds.getGeomBuffer(tunnel)).getColors());
            }
        }

        return resultingColors;
    }
}
