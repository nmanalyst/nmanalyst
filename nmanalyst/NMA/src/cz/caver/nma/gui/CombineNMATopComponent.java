package cz.caver.nma.gui;

import cz.caver.gui.undertesting.AbstractTopComponent;
import cz.caver.nma.NMAController;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.util.NbBundle;
import org.openide.windows.TopComponent;

/**
 * The normal mode analysis example top component.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@TopComponent.Description(preferredID = CombineNMATopComponent.UNIQUE_NAME, iconBase = "resources/residue_graph.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 10)
@ActionID(category = "Window", id = "#PACKAGE_CombineNMATopComponent" + "." + CombineNMATopComponent.UNIQUE_NAME)
@ActionReferences({
    @ActionReference(path = "Menu/Structure", position = 5, separatorAfter = 6)
    , 
    @ActionReference(path = "Toolbars/Computation", position = 5)})
@TopComponent.OpenActionRegistration(displayName = "#CTL_CombineNMATopComponent", preferredID = CombineNMATopComponent.UNIQUE_NAME)
@NbBundle.Messages({
    "CTL_CombineNMATopComponent=Combine Normal Mode Analysis",
    "HINT_CombineNMATopComponent=Combine Normal Mode Analysis",
    "PACKAGE_CombineNMATopComponent=cz.caver.nma.gui"
})
public final class CombineNMATopComponent extends AbstractTopComponent<NMAController> {

    /**
     * The unique name under which this top component is registered in the
     * window manager.
     */
    public final static String UNIQUE_NAME = "CombineNMATopComponent";

    public CombineNMATopComponent() {
        // The super constructors registers automatically this as a listener.
        super(NMAController.class, Bundle.CTL_CombineNMATopComponent(), "", false);

        // Initialize all components.
        initComponents();
    }


    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        combineNMAPanel1 = new cz.caver.nma.gui.CombineNMAPanel();

        setMaximumSize(new java.awt.Dimension(360, 2147483647));

        combineNMAPanel1.setBackground(new java.awt.Color(1, 240, 240));

        javax.swing.GroupLayout combineNMAPanel1Layout = new javax.swing.GroupLayout(combineNMAPanel1);
        combineNMAPanel1.setLayout(combineNMAPanel1Layout);
        combineNMAPanel1Layout.setHorizontalGroup(
            combineNMAPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 739, Short.MAX_VALUE)
        );
        combineNMAPanel1Layout.setVerticalGroup(
            combineNMAPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 359, Short.MAX_VALUE)
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(combineNMAPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 739, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(combineNMAPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 359, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private cz.caver.nma.gui.CombineNMAPanel combineNMAPanel1;
    // End of variables declaration//GEN-END:variables

    public CombineNMAPanel getCombineNMAPanel1() {
        return combineNMAPanel1;
    }

}
