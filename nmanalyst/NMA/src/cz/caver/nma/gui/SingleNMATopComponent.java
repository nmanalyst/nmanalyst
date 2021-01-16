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
@TopComponent.Description(preferredID = SingleNMATopComponent.UNIQUE_NAME, iconBase = "resources/residue_graph.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "controller", openAtStartup = false, position = 10)
@ActionID(category = "Window", id = "#PACKAGE_SingleNMATopComponent" + "." + SingleNMATopComponent.UNIQUE_NAME)
@ActionReferences({
    @ActionReference(path = "Menu/Structure", position = 5, separatorAfter = 6)
    , 
    @ActionReference(path = "Toolbars/Computation", position = 5)})
@TopComponent.OpenActionRegistration(displayName = "#CTL_SingleNMATopComponent", preferredID = SingleNMATopComponent.UNIQUE_NAME)
@NbBundle.Messages({
    "CTL_SingleNMATopComponent=Single Normal Mode Analysis",
    "HINT_SingleNMATopComponent=Single Normal Mode Analysis",
    "PACKAGE_SingleNMATopComponent=cz.caver.nma.gui"
})
public final class SingleNMATopComponent extends AbstractTopComponent<NMAController> {

    /**
     * The unique name under which this top component is registered in the
     * window manager.
     */
    public final static String UNIQUE_NAME = "SingleNMATopComponent";

    public SingleNMATopComponent() {
        // The super constructors registers automatically this as a listener.
        super(NMAController.class, Bundle.CTL_SingleNMATopComponent(), "", false);

        // Initialize all components.
        initComponents();
    }

    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        singleNMAPanel2 = new cz.caver.nma.gui.SingleNMAPanel();

        setBackground(new java.awt.Color(0, 255, 0));
        setMaximumSize(new java.awt.Dimension(360, 2147483647));

        singleNMAPanel2.setBackground(new java.awt.Color(255, 102, 102));

        javax.swing.GroupLayout singleNMAPanel2Layout = new javax.swing.GroupLayout(singleNMAPanel2);
        singleNMAPanel2.setLayout(singleNMAPanel2Layout);
        singleNMAPanel2Layout.setHorizontalGroup(
            singleNMAPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 950, Short.MAX_VALUE)
        );
        singleNMAPanel2Layout.setVerticalGroup(
            singleNMAPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 337, Short.MAX_VALUE)
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(singleNMAPanel2, javax.swing.GroupLayout.DEFAULT_SIZE, 950, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addGap(0, 48, Short.MAX_VALUE)
                .addComponent(singleNMAPanel2, javax.swing.GroupLayout.PREFERRED_SIZE, 337, javax.swing.GroupLayout.PREFERRED_SIZE))
        );
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private cz.caver.nma.gui.SingleNMAPanel singleNMAPanel2;
    // End of variables declaration//GEN-END:variables

    public SingleNMAPanel getSingleNMAPanel2() {
        return singleNMAPanel2;
    }

}
