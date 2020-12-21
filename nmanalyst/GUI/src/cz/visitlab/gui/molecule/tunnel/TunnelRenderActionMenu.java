package cz.visitlab.gui.molecule.tunnel;

import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.renderer.RenderingType;
import cz.caver.renderer.TunnelRenderingListener;
import cz.visitlab.gui.controls.ActivatableControlPanel;
import cz.visitlab.gui.molecule.AbstractRenderActionMenu;
import cz.visitlab.gui.molecule.structure.StructureRenderActionMenu;
import cz.visitlab.gui.utilities.GUIUtils;
import java.util.Collection;
import lombok.NonNull;

/**
 * Specialization of {@link AbstractRenderActionMenu} that provides functionality for activating and deactivating
 * {@link Tunnel} rendering types.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class TunnelRenderActionMenu extends AbstractRenderActionMenu implements TunnelRenderingListener {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link StructureRenderActionMenu}.
     *
     * @param panel the parent control panel
     */
    public TunnelRenderActionMenu(ActivatableControlPanel<Tunnel> panel) {
        super(GUIUtils.getIcon("/resources/channel_subdivision.png"), panel);
        renderManager.addTunnelRenderingListener(this);
    }

//==============================================================================
// RenderActionMenu
//==============================================================================
    /**
     * {@inheritDoc}
     */
    protected void activateRenderingType(@NonNull Object item, @NonNull RenderingType type) {
        if (item instanceof Tunnel) {
            renderManager.activateTunnelRenderingType((Tunnel) item, type);
        }
    }

    /**
     * {@inheritDoc}
     */
    protected void deactivateRenderingType(@NonNull Object item, @NonNull RenderingType type) {
        if (item instanceof Tunnel) {
            renderManager.deactivateTunnelRenderingType((Tunnel) item, type);
        }
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Deactivates all tunnel rendering menu items.
     */
    protected void deactivateAll() {
        for (RenderingType renderingType : renderingMenuItems.keySet()) {
            renderingMenuItems.get(renderingType).setSelected(false);
        }
    }

//==============================================================================
// TunnelRenderingListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI will be updated based on the rendering types that were activated.
     */
    @Override
    public void tunnelRenderingTypeActivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (renderingMenuItems.containsKey(type) && tunnels.contains(panel.getControlledDataItem())) {
            renderingMenuItems.get(type).setSelected(true);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI will be updated based on the rendering types that were deactivated.
     */
    @Override
    public void tunnelRenderingTypeDeactivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (renderingMenuItems.containsKey(type) && tunnels.contains((Tunnel) panel.getControlledDataItem())) {
            renderingMenuItems.get(type).setSelected(false);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI will be updated based on the rendering types that were set.
     */
    @Override
    public void tunnelRenderingTypeSet(Collection<Tunnel> tunnels, RenderingType type) {
        if (renderingMenuItems.containsKey(type) && tunnels.contains((Tunnel) panel.getControlledDataItem())) {
            deactivateAll();
            renderingMenuItems.get(type).setSelected(true);
        }
    }
   

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void tunnelRenderingTypesChanged() {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void tunnelRenderingStarted() {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void tunnelRenderingFinished() {
    }
}
