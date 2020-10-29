package cz.caver.gui.visualization;

import com.caversoft.structure.controller.StructureController;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.util.CenteringUtils;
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
@ActionID(category = "Visualization", id = "cz.caver.gui.visualization.ResetCameraAction")
@ActionRegistration(displayName = "#CTL_ResetSceneAction")
@ActionReferences({
    @ActionReference(path = "Menu/View", position = 70)
})
@Messages("CTL_ResetSceneAction=Reset Camera")
public final class ResetCameraAction implements ActionListener {

    @Override
    public void actionPerformed(ActionEvent e) {
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        if (sc.getStructureCount() > 0) {
            CenteringUtils.centerStructures(sc.getStructures());
        }
    }
    
}
