package cz.visitlab.gui.molecule.tunnel;

import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.renderer.RenderingType;
import cz.visitlab.core.events.IDisposableListenerTarget;
import cz.visitlab.gui.controls.ActivatableControlPanel;
import cz.visitlab.gui.molecule.AbstractRenderActionMenu;
import cz.visitlab.gui.molecule.structure.StructureRenderActionMenu;
import cz.visitlab.gui.utilities.GUIUtils;
import lombok.NonNull;

/**
 * Specialization of {@link AbstractRenderActionMenu} that provides functionality for activating and deactivating
 * {@link Tunnel} and {@link TunnelResult} rendering types.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class TunnelRenderActionMenu extends AbstractRenderActionMenu {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link StructureRenderActionMenu}.
     *
     * @param panel the parent control panel
     */
    public TunnelRenderActionMenu(ActivatableControlPanel<? extends IDisposableListenerTarget> panel) {
        super(GUIUtils.getIcon("/resources/channel_subdivision.png"), panel);
    }

//==============================================================================
// RenderActionMenu
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    protected boolean isActive(RenderingType type) {
        // Tunnel
        if (panel.getControlledDataItem() instanceof Tunnel) {
            return renderManager.getRenderableTunnel((Tunnel) panel.getControlledDataItem()).isRenderingStrategyActive(type);
        }
        // TunnelResult
        if (panel.getControlledDataItem() instanceof TunnelResult) {
            for (Tunnel tunnel : ((TunnelResult) panel.getControlledDataItem()).getTunnels()) {
                if (!renderManager.getRenderableTunnel(tunnel).isRenderingStrategyActive(type)) {
                    return false;
                }
            }
            return true;
        }

        // this should never happen
        throw new UnsupportedOperationException("The controlled item is not supported.");
    }

    /**
     * {@inheritDoc}
     */
    protected void activateRenderingType(@NonNull Object item, @NonNull RenderingType type) {
        if (item instanceof Tunnel) {
            renderManager.activateTunnelRenderingType((Tunnel) item, type);
        } else if (item instanceof TunnelResult) {
            renderManager.activateTunnelRenderingType(((TunnelResult) item).getTunnels(), type);
        }
    }

    /**
     * {@inheritDoc}
     */
    protected void deactivateRenderingType(@NonNull Object item, @NonNull RenderingType type) {
        if (item instanceof Tunnel) {
            renderManager.deactivateTunnelRenderingType((Tunnel) item, type);
        } else if (item instanceof TunnelResult) {
            renderManager.deactivateTunnelRenderingType(((TunnelResult) item).getTunnels(), type);
        }
    }
}
