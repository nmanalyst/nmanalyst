package cz.visitlab.gui.molecule.structure;

import com.caversoft.structure.Structure;
import cz.caver.renderer.RenderingType;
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
public class StructureRenderActionMenu extends AbstractRenderActionMenu {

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
    }

//==============================================================================
// RenderActionMenu
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    protected boolean isActive(RenderingType type) {
        return renderManager.getRenderableStructure((Structure) panel.getControlledDataItem()).isRenderingStrategyActive(type);
    }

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
}
