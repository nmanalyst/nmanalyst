package cz.visitlab.gui.molecule.structure;

import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import cz.caver.renderer.RenderingType;
import cz.caver.renderer.StructureRenderingEvent;
import cz.caver.renderer.StructureRenderingListener;
import cz.visitlab.core.events.IDisposableListener;
import cz.visitlab.core.events.IDisposableListenerTarget;
import cz.visitlab.gui.controls.ActivatableControlPanel;
import cz.visitlab.gui.molecule.AbstractRenderActionMenu;
import cz.visitlab.gui.utilities.GUIUtils;
import lombok.NonNull;

/**
 * Specialization of {@link AbstractRenderActionMenu} that provides functionality for activating and deactivating
 * {@link Structure} rendering types.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class StructureRenderActionMenu extends AbstractRenderActionMenu implements StructureRenderingListener {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link StructureRenderActionMenu}.
     *
     * @param panel the parent control panel
     */
    public StructureRenderActionMenu(ActivatableControlPanel<? extends IDisposableListenerTarget> panel) {
        super(GUIUtils.getIcon("/resources/visualization.png"), panel);
        renderManager.addStructureRenderingListener(this);
    }

    /**
     * Updates the GUI based on the specified values.
     *
     * @param structure     the structure for which this update was invoked
     * @param renderingType the rendering type for which this update was invoked
     * @param selected      the new state for the button corresponding to the specified rendering type
     */
    protected void updateUI(Structure structure, RenderingType renderingType, boolean selected) {
        if (structure == null) {
            if (((ActivatableControlPanel) panel).isActive()) {
                if (renderingMenuItems.containsKey(renderingType)) {
                    renderingMenuItems.get(renderingType).setSelected(selected);
                }
            }
        } else if (structure == panel.getControlledDataItem()) {
            if (renderingMenuItems.containsKey(renderingType)) {
                renderingMenuItems.get(renderingType).setSelected(selected);
            }
        }
    }

//==============================================================================
// RenderActionMenu
//==============================================================================
    /**
     * {@inheritDoc}
     */
    protected void activateRenderingType(@NonNull Object item, @NonNull RenderingType type) {
        if (item instanceof Structure) {
            renderManager.activateStructureRenderingType((Structure) item, type);
        }
    }

    /**
     * {@inheritDoc}
     */
    protected void deactivateRenderingType(@NonNull Object item, @NonNull RenderingType type) {
        if (item instanceof Structure) {
            renderManager.deactivateStructureRenderingType((Structure) item, type);
        }
    }

//==============================================================================
// StructureRenderingListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the GUI will be updated based on the rendering types that were activated.
     */
    @Override
    public void structureRenderingTypeActivated(StructureRenderingEvent e) {
        updateUI(e.getStructure(), e.getRenderingType(), true);
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the GUI will be updated based on the rendering types that were deactivated.
     */
    @Override
    public void structureRenderingTypeDeactivated(StructureRenderingEvent e) {
        updateUI(e.getStructure(), e.getRenderingType(), false);
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void structureRenderingTypesChanged() {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void structureRenderingStarted() {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void structureRenderingFinished() {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void structureVisibilityChanged(StructureRenderingEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void structureStateChanged(StructureRenderingEvent e) {

    }
}
