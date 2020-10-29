package cz.caver.gui.visualization;

import com.caversoft.structure.controller.StructureController;
import cz.caver.renderer.util.CenteringUtils;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;

/**
 * Resets the scene. Moves all loaded structures to the scene center.
 */
@ActionID(category = "Visualization", id = "cz.caver.gui.visualization.ResetStructuresTranslationAction")
@ActionRegistration(displayName = "#CTL_ResetStructuresTranslationAction")
@ActionReferences({
    @ActionReference(path = "Menu/View", position = 75, separatorAfter = 80)
})
@Messages("CTL_ResetStructuresTranslationAction=Reset Structures")
public final class ResetStructuresTranslationAction implements ActionListener {

    @Override
    public void actionPerformed(ActionEvent e) {
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        rm.resetScene();
        
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        if (sc.getStructureCount() > 0) {
            CenteringUtils.centerStructures(sc.getStructures());
        } else {
            RenderingRefresher.requestRefresh();
        }
    }
    
}
