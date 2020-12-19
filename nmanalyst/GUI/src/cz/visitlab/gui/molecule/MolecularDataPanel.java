package cz.visitlab.gui.molecule;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.StructureRenderingType;
import cz.visitlab.core.assertion.Assert;
import cz.visitlab.gui.controls.VisibilityControlPanel;
import java.awt.event.ActionEvent;
import java.util.Collection;
import java.util.Collections;
import java.util.function.Consumer;
import javax.swing.Icon;
import javax.swing.JCheckBoxMenuItem;
import lombok.NonNull;
import org.openide.util.Lookup;

/**
 * An abstract panel representing and controlling molecular data types. This class provides common functionality for
 * multiple other panels controlling {@link Structure}s, {@link TunnelResult}s, or {@link Tunnel}s.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class MolecularDataPanel extends VisibilityControlPanel {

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

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link MolecularDataPanel} with specified settings.
     *
     * @param icon                the resource for the icon in front of the name label
     * @param height              the requested height of the panel
     * @param showHierarchyBullet the flag determining if an optional label at the beginning of the panel depicting the
     *                            hierarchy bullet will be added
     */
    public MolecularDataPanel(String icon, int height, boolean showHierarchyBullet) {
        super(false, icon, height, showHierarchyBullet);
    }

//==============================================================================
// Methods
//==============================================================================
    
}
