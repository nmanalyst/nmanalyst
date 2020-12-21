package cz.visitlab.gui;

import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import cz.visitlab.core.controller.AbstractController;
import cz.visitlab.gui.molecule.structure.StructureTopComponent;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * A manager that automatically opens Structure, Sequence and Dynamics windows for a newly loaded structure if they were
 * closed before.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ServiceProvider(service = GUIManager.class)
public class GUIManager extends AbstractController implements StructureListener {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link GUIManager}
     */
    public GUIManager() {
        StructureController structureControler = Lookup.getDefault().lookup(StructureController.class);
        structureControler.addStructureListener(this);
    }

    /**
     * Returns a default instance of this controller using the lookup API.
     *
     * @return the instance of this controller
     */
    public final static GUIManager getDefault() {
        return Lookup.getDefault().lookup(GUIManager.class);
    }

//==============================================================================
// StructureListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked it opens Structure, Sequence and Dynamics windows.
     */
    @Override
    public void structureAdded(StructureEvent e) {
        // if structures overview panel is closed or hidden, it is opened
        TopComponent tc = WindowManager.getDefault().findTopComponent(StructureTopComponent.UNIQUE_ID);
        if (tc != null) {
            if (!tc.isOpened()) {
                tc.open();
            }
            tc.requestActive();
        }

        // if sequence panel is closed or hidden, it is opened
        TopComponent stc = WindowManager.getDefault().findTopComponent("SequenceTopComponent");
        if (stc != null && !stc.isOpened()) {
            stc.open();
        }
        // if dynamics windows is cloase or hidden, it is opened
        if (e.getStructure().isDynamic()) {
            TopComponent dtc = WindowManager.getDefault().findTopComponent("DynamicsTopComponent");
            if (dtc != null) {
                if (!dtc.isOpened()) {
                    dtc.open();
                }
                dtc.requestActive();
            }
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void structureRemoved(StructureEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void structureChanged(StructureEvent e) {
    }

}
