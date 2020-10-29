package com.caversoft.clipplane.gui;

import com.caversoft.core.gui.util.SelectableGroup;
import com.caversoft.clipplane.ClipPlaneManager;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import java.util.HashMap;
import java.util.Map;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.util.Lookup;
import org.openide.windows.TopComponent;
import org.openide.util.NbBundle.Messages;

/**
 * Clip plane window.
 * 
 * @author <a href="mailto:author20@nmanalyst.invalid">Jiří Novotný</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ConvertAsProperties(
        dtd = "-//com.caversoft.clipplane.gui//CP//EN",
        autostore = false)
@TopComponent.Description(
        preferredID = "CPTopComponent",
        iconBase = "com/caversoft/clipplane/resources/clipplane.png",
        persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "settings", openAtStartup = false)
@ActionID(category = "Window", id = "com.caversoft.clipplane.gui.CPTopComponent")
@ActionReference(path = "Menu/Structure", position = 40)
@TopComponent.OpenActionRegistration(
        displayName = "#CTL_CPAction",
        preferredID = "CPTopComponent")
@Messages({
    "CTL_CPAction=Clip Planes",
    "CTL_CPTopComponent=Structure Clip Planes",
    "HINT_CPTopComponent=Structure Clip Planes Window"
})
public final class ClipPlaneTopComponent extends TopComponent implements StructureListener {

    private Map<Structure, StructurePanel> structurePanels = new HashMap<>();
    private SelectableGroup group = new SelectableGroup();
    
    private StructureController structureController = Lookup.getDefault().lookup(StructureController.class);

    public ClipPlaneTopComponent() {
        initComponents();
        setName(Bundle.CTL_CPTopComponent());
        setToolTipText(Bundle.HINT_CPTopComponent());
        putClientProperty(TopComponent.PROP_MAXIMIZATION_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_KEEP_PREFERRED_SIZE_WHEN_SLIDED_IN, Boolean.TRUE);

        structureController.addStructureListener(this);

        for (Structure s : structureController.getStructures()) {
            addStructure(s);
        }
    }

    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jScrollPane1 = new javax.swing.JScrollPane();
        containerPanel = new javax.swing.JPanel();

        jScrollPane1.setBorder(null);

        containerPanel.setBackground(new java.awt.Color(255, 255, 255));
        containerPanel.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                containerPanelMousePressed(evt);
            }
        });
        containerPanel.setLayout(new javax.swing.BoxLayout(containerPanel, javax.swing.BoxLayout.Y_AXIS));
        jScrollPane1.setViewportView(containerPanel);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane1, javax.swing.GroupLayout.DEFAULT_SIZE, 23, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane1, javax.swing.GroupLayout.DEFAULT_SIZE, 23, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents

    private void containerPanelMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_containerPanelMousePressed
        ClipPlaneManager cpm = Lookup.getDefault().lookup(ClipPlaneManager.class);
        cpm.clearSelection();
        group.clearSelection();
    }//GEN-LAST:event_containerPanelMousePressed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JPanel containerPanel;
    private javax.swing.JScrollPane jScrollPane1;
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

    private void addStructure(Structure structure) {
        StructurePanel sp = new StructurePanel(structure, group);
        structurePanels.put(structure, sp);
        containerPanel.add(sp);
        containerPanel.revalidate();
        containerPanel.repaint();
    }
    
    @Override
    public void structureAdded(StructureEvent e) {
        addStructure(e.getStructure());
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        StructurePanel sp = structurePanels.remove(e.getStructure());
        containerPanel.remove(sp);
        containerPanel.revalidate();
        containerPanel.repaint();
    }

    @Override
    public void structureChanged(StructureEvent e) {
        structurePanels.get(e.getStructure()).update();
    }
    
}
