package cz.caver.nma.gui.correlation;

import cz.caver.nma.gui.fluctuation.*;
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
@TopComponent.Description(preferredID = CorrelationTopComponent.UNIQUE_NAME, iconBase = "resources/correlation.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 10)
@ActionID(category = "Window", id = "#PACKAGE_CorrelationTopComponent" + "." + CorrelationTopComponent.UNIQUE_NAME)
@ActionReferences({
    @ActionReference(path = "Menu/Structure", position = 5, separatorAfter = 6),
    @ActionReference(path = "Toolbars/Computation", position = 5)})
@TopComponent.OpenActionRegistration(displayName = "#CTL_CorrelationTopComponent", preferredID = CorrelationTopComponent.UNIQUE_NAME)
@NbBundle.Messages({
    "CTL_CorrelationTopComponent=Correlation Chart",
    "HINT_CorrelationTopComponent=Correlation Chart",
    "PACKAGE_CorrelationTopComponent=cz.caver.nma.gui.correlation"
})
public class CorrelationTopComponent extends TopComponent {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The unique name under which this top component is registered in the window manager.
     */
    public final static String UNIQUE_NAME = "CorrelationTopComponent";

    //==============================================================================
// Constructors
//==============================================================================

    /**
     * Constructs a new {@link CorrelationTopComponent} with default values.
     */
    public CorrelationTopComponent() {
        // Initialize all components.
        initComponents();

        setName(Bundle.CTL_CorrelationTopComponent());
        setToolTipText(Bundle.HINT_CorrelationTopComponent());
        putClientProperty(TopComponent.PROP_KEEP_PREFERRED_SIZE_WHEN_SLIDED_IN, Boolean.TRUE);
    }


    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        correlationPanel1 = new cz.caver.nma.gui.correlation.CorrelationPanel();

        setPreferredSize(new java.awt.Dimension(470, 400));

        javax.swing.GroupLayout correlationPanel1Layout = new javax.swing.GroupLayout(correlationPanel1);
        correlationPanel1.setLayout(correlationPanel1Layout);
        correlationPanel1Layout.setHorizontalGroup(
            correlationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 691, Short.MAX_VALUE)
        );
        correlationPanel1Layout.setVerticalGroup(
            correlationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 604, Short.MAX_VALUE)
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(correlationPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 691, Short.MAX_VALUE)
                .addGap(0, 0, 0))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(correlationPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 604, Short.MAX_VALUE)
                .addGap(0, 0, 0))
        );
    }// </editor-fold>//GEN-END:initComponents

  
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private cz.caver.nma.gui.correlation.CorrelationPanel correlationPanel1;
    // End of variables declaration//GEN-END:variables
}
