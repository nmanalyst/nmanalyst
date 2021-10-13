package cz.caver.nma.gui.fluctuation;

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
@TopComponent.Description(preferredID = FluctuationTopComponent.UNIQUE_NAME, iconBase = "resources/fluctuation.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 10)
@ActionID(category = "Window", id = "#PACKAGE_FluctuationTopComponent" + "." + FluctuationTopComponent.UNIQUE_NAME)
@ActionReferences({
    @ActionReference(path = "Menu/Structure", position = 5, separatorAfter = 6),
    @ActionReference(path = "Toolbars/Computation", position = 5)})
@TopComponent.OpenActionRegistration(displayName = "#CTL_FluctuationTopComponent", preferredID = FluctuationTopComponent.UNIQUE_NAME)
@NbBundle.Messages({
    "CTL_FluctuationTopComponent=Fluctuation Chart",
    "HINT_FluctuationTopComponent=Fluctuation Chart",
    "PACKAGE_FluctuationTopComponent=cz.caver.nma.gui.fluctuation"
})
public class FluctuationTopComponent extends TopComponent {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The unique name under which this top component is registered in the window manager.
     */
    public final static String UNIQUE_NAME = "FluctuationTopComponent";

    //==============================================================================
// Constructors
//==============================================================================

    /**
     * Constructs a new {@link FluctuationTopComponent} with default values.
     */
    public FluctuationTopComponent() {
        // Initialize all components.
        initComponents();

        setName(Bundle.CTL_FluctuationTopComponent());
        setToolTipText(Bundle.HINT_FluctuationTopComponent());
        putClientProperty(TopComponent.PROP_KEEP_PREFERRED_SIZE_WHEN_SLIDED_IN, Boolean.TRUE);
    }


    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        fluctuationPanel1 = new cz.caver.nma.gui.fluctuation.FluctuationPanel();

        setPreferredSize(new java.awt.Dimension(470, 400));

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(fluctuationPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 665, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(fluctuationPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 522, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents

  
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private cz.caver.nma.gui.fluctuation.FluctuationPanel fluctuationPanel1;
    // End of variables declaration//GEN-END:variables
}
