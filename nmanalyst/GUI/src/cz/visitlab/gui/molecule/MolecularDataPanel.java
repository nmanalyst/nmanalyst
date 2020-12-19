package cz.visitlab.gui.molecule;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingType;
import cz.visitlab.core.assertion.Assert;
import cz.visitlab.core.controller.AbstractDataActivityController;
import cz.visitlab.gui.controls.VisibilityControlPanel;
import java.awt.event.ActionEvent;
import java.util.HashMap;
import java.util.Map;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JMenuItem;
import lombok.NonNull;
import org.openide.util.Lookup;

/**
 * An abstract panel representing and controlling molecular data types. This class provides common functionality for
 * multiple other panels controlling {@link Structure}s, {@link TunnelResult}s, or {@link Tunnel}s.
 *
 * @param <T> the type of the data item that can be controlled by this panel
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class MolecularDataPanel<T> extends VisibilityControlPanel<T> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The instance of the tunnel controller.
     */
    protected TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
    /**
     * The instance of the render manager. Note that the listener registration is left to the child classes.
     */
    protected RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
    /**
     * The map of available rendering types and related menu items.
     */
    protected final Map<RenderingType, JMenuItem> renderingMenuItems = new HashMap<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link MolecularDataPanel} with specified settings.
     *
     * @param item                the data item controlled by this panel
     * @param controller          the controller that will be used to control the data activity
     * @param icon                the resource for the icon in front of the name label
     * @param height              the requested height of the panel
     * @param showHierarchyBullet the flag determining if an optional label at the beginning of the panel depicting the
     *                            hierarchy bullet will be added
     */
    public MolecularDataPanel(T item, @NonNull AbstractDataActivityController controller, String icon, int height, boolean showHierarchyBullet) {
        super(item, controller, icon, height, showHierarchyBullet);
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Initialize a specified render menu item.
     *
     * @param menuItem the menu item to initialize
     * @param types    the array of rendering types to bind with the specified item
     *
     * @throws IllegalArgumentException if the {@code types} is empty
     */
    protected void setUpRenderMenuItem(@NonNull JCheckBoxMenuItem menuItem, @NonNull RenderingType... types) {
        Assert.nonEmpty(types, "types");

        for (RenderingType type : types) {
            menuItem.addActionListener((ActionEvent evt) -> {
                if (menuItem.isSelected()) {
                    runOnThisOrAllActive(item -> {
                        activateRenderingType(item, type);
                    });
                } else {
                    runOnThisOrAllActive(item -> {
                        deactivateRenderingType(item, type);
                    });
                }
            });
            renderingMenuItems.put(type, menuItem);
        }
    }

    /**
     * A helper function that determine what activate method in {@link RenderManager} will be executed based on the data
     * type controlled by this panel.
     *
     * @TODO: Make the render manger more generic.
     *
     * @param type the rendering type to activate
     */
    private void activateRenderingType(@NonNull T item, @NonNull RenderingType type) {
        if (item instanceof Structure) {
            renderManager.activateStructureRenderingType((Structure) item, type);
        } else if (item instanceof Tunnel) {
            renderManager.activateTunnelRenderingType((Tunnel) item, type);
        }
    }

    /**
     * A helper function that determine what activate method in {@link RenderManager} will be executed based on the data
     * type controlled by this panel.
     *
     * @TODO: Make the render manger more generic.
     *
     * @param type the rendering type to deactivate
     */
    private void deactivateRenderingType(@NonNull T item, @NonNull RenderingType type) {
        if (item instanceof Structure) {
            renderManager.deactivateStructureRenderingType((Structure) item, type);
        } else if (item instanceof Tunnel) {
            renderManager.deactivateTunnelRenderingType((Tunnel) item, type);
        }
    }
}
