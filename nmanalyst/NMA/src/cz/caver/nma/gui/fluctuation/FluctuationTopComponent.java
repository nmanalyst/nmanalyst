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
        newSelectionButton = new javax.swing.JButton();

        setPreferredSize(new java.awt.Dimension(470, 400));

        org.openide.awt.Mnemonics.setLocalizedText(newSelectionButton, org.openide.util.NbBundle.getMessage(FluctuationTopComponent.class, "FluctuationTopComponent.newSelectionButton.text")); // NOI18N
        newSelectionButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                newSelectionButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(fluctuationPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 470, Short.MAX_VALUE)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(newSelectionButton)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(newSelectionButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(fluctuationPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 366, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void newSelectionButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_newSelectionButtonActionPerformed
        fluctuationPanel1.createSelection();
    }//GEN-LAST:event_newSelectionButtonActionPerformed

  
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private cz.caver.nma.gui.fluctuation.FluctuationPanel fluctuationPanel1;
    private javax.swing.JButton newSelectionButton;
    // End of variables declaration//GEN-END:variables
}
