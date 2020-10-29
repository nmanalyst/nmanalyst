package cz.caver.gui.visualization;

import cz.caver.renderer.RenderManager;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;

/**
 * Resets the scene - moves all loaded structures to the scene center.
 */
//@ActionID(category = "Visualization", id = "cz.caver.gui.visualization.ResetSceneAction")
//@ActionRegistration(displayName = "#CTL_ResetSceneAction")
//@ActionReferences({
//    @ActionReference(path = "Menu/View", position = 70, separatorAfter = 80)
//})
//@Messages("CTL_ResetSceneAction=Reset Camera")
public final class ResetSceneAction implements ActionListener {

    @Override
    public void actionPerformed(ActionEvent e) {
        RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
        renderManager.resetScene();
    }
}
