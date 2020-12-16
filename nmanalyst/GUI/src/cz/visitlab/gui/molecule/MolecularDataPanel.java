package cz.visitlab.gui.molecule;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.renderer.RenderManager;
import cz.visitlab.gui.controls.VisibilityControlPanel;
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
     * @param height the requested height of the panel
     */
    public MolecularDataPanel(int height) {
        super(false, height);
    }

}
