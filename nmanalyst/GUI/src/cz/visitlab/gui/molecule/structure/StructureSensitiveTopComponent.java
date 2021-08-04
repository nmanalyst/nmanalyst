package cz.visitlab.gui.molecule.structure;

import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import cz.visitlab.core.controller.AbstractController;
import cz.visitlab.gui.AbstractTopComponent;
import java.util.List;
import org.openide.windows.WindowManager;
import cz.visitlab.structure.controller.IStructureActivityListener;

/**
 * The abstract top component that defines a common behavior for all top components that are sensitive to the currently
 * active structure.
 * <p>
 * Note that proper annotations have to be still defined in the extending class.
 *
 * @param <T> the type of the controller that can automatically receive input from this component
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class StructureSensitiveTopComponent<T extends AbstractController> extends AbstractTopComponent<T> implements StructureListener, IStructureActivityListener, StructureModificationListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The structure that is currently active and should be used to define the UI and functionality of this top
     * component.
     */
    protected Structure structure;
    /**
     * The base for the auto generated name of this top component.
     */
    protected String nameBase = "";

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link StructureSensitiveTopComponent} with a specified name, tool tip, and controller. The
     * controller is identified by its class and it is automatically initialized. The top component can be also
     * optionally registered as a listener to this controller.
     * <p>
     * Note that the controller has to support the Lookup API.
     * <p>
     * The constructor also registers this top components as
     * {@link StructureListener}, {@link IStructureActivityListener}, and {@link StructureModificationListener}.
     *
     * @param controllerClass  the class of a controller that will be linked to this top component
     * @param name             the name of this top component
     * @param toolTipText      the tool tip for this top component
     * @param registerListener if {@code true} this component will be registered as listener to the controller
     */
    public StructureSensitiveTopComponent(Class<? extends T> controllerClass, String name, String toolTipText, boolean registerListener) {
        super(controllerClass, name, toolTipText, registerListener);
        nameBase = name;
        
        setWindowTitle(); // enforces the auto generated title

        StructureController.getDefault().addStructureListener(this);
        StructureController.getDefault().addStructureActivityListener(this);
        StructureController.getDefault().addStructureModificationListener(this);
    }

    /**
     * Refreshes the window using the active structure. The UI is activated only if there is exactly one active
     * structure; otherwise it is disabled.
     */
    protected void refresh() {
        // if single structure is selected
        if (StructureController.getDefault().getActiveDataItems().size() == 1) {
            // currently active structure is set
            setStructure(StructureController.getDefault().getFirstActiveDataItem());
        } else {
            setStructure(null);
        }
    }

    /**
     * Sets the window title based on the currently set structure.
     */
    private void setWindowTitle() {
        // we use windows manager to ensure thread safety
        WindowManager.getDefault().invokeWhenUIReady(new Runnable() {
            @Override
            public void run() {
                if (structure == null) {
                    setName(nameBase);
                } else {
                    setName(nameBase + " (" + structure.toString() + ")");
                }
            }
        });
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Sets a new currently active structure.
     *
     * @param structure the structure to be set
     */
    public void setStructure(Structure structure) {
        this.structure = structure;
        setWindowTitle();
        onStructureChanged();
    }

//==============================================================================
// Abstract Methods
//==============================================================================
    /**
     * This method is invoked when the currently active structure changes. The implementation is left for the child
     * classes as the proper reaction is undefined at this moment.
     */
    protected abstract void onStructureChanged();

//==============================================================================
// StructureListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void structureAdded(StructureEvent e) {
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
     * When invoked the UI will be refreshed using the currently active structure.
     */
    @Override
    public void structureChanged(StructureEvent e) {
        refresh();
    }

//==============================================================================
// StructureActivityListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI will be refreshed using the currently active structure.
     */
    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        refresh();
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI will be refreshed using the currently active structure.
     */
    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        refresh();
    }

//==============================================================================
// StructureModificationListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI will be refreshed using the currently active structure.
     */
    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        refresh();
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI will be refreshed using the currently active structure.
     */
    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        refresh();
    }

}
