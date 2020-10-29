package cz.caver.gui;

import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * This manager automatically opens Structure, Sequence and Dynamics windows for
 * a newly loaded structure if they were closed before.
 * 
 * @author Jan Byška
 */
@ServiceProvider(service = GUIManager.class)
public class GUIManager implements StructureListener {

    public GUIManager() {
        StructureController structureControler = Lookup.getDefault().lookup(StructureController.class);
        structureControler.addStructureListener(this);
    }

    @Override
    public void structureAdded(StructureEvent e) {
        // if structures overview panel is closed or hidden, it is opened
        TopComponent tc = WindowManager.getDefault().findTopComponent("StructureTopComponent");
        if (!tc.isOpened()) {
            tc.open();
        }
        tc.requestActive();
        // if sequence panel is closed or hidden, it is opened
        TopComponent stc = WindowManager.getDefault().findTopComponent("SequenceTopComponent");
        if (!stc.isOpened()) {
            stc.open();
        }
        //stc.requestActive();

        if (e.getStructure().isDynamic()) {
            TopComponent dtc = WindowManager.getDefault().findTopComponent("DynamicsTopComponent");
            if (!dtc.isOpened()) {
                dtc.open();
            }
            dtc.requestActive();
        }
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        // nothing
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // nothing
    }
    
}
