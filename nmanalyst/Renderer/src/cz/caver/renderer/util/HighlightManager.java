package cz.caver.renderer.util;

import com.caversoft.structure.primary.Atom;
import com.caversoft.tunnel.model.Tunnel;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GLAnimatorControl;
import com.jogamp.opengl.awt.GLJPanel;
import cz.caver.controller.settings.SettingsController;
import cz.caver.controller.settings.SettingsEvent;
import cz.caver.controller.settings.SettingsListener;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingPreProcessor;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.pick.PickManager;
import cz.caver.renderer.pick.PickMode;
import cz.caver.renderer.pick.PickResult;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * Implements highlighting of picked features, i.e., features on that the mouse cursor points.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = HighlightManager.class)
public class HighlightManager implements RenderingPreProcessor, SettingsListener {

    /**
     * Display manager.
     */
    private DisplayManager dm = Lookup.getDefault().lookup(DisplayManager.class);
    /**
     * Render manager.
     */
    private RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
    /**
     * Pick manager.
     */
    private PickManager pm = Lookup.getDefault().lookup(PickManager.class);
    /**
     * Settings controller.
     */
    private SettingsController sc = Lookup.getDefault().lookup(SettingsController.class);
    /**
     * Whether highlighting is enabled.
     */
    private boolean enabled;
    /**
     * Highlighted atom pick mode.
     */
    private PickMode mode;
    /**
     * Highlighted (picked) atom.
     */
    private Atom atom = null;
    /**
     * Highlighted tunnel.
     */
    private Tunnel tunnel = null;
    /**
     * Highlighted tunnel sphere index (defaults to {@code -1}, no sphere).
     */
    private int tunnelSphere = -1;

    /**
     * Used when single highlighted atom is retrieved using {@link #getHighlightedAtoms()}.
     */
    private List<Atom> singleAtom = new ArrayList<>();

    public HighlightManager() {
        enabled = sc.isSelectionHighlightingEnabled();
        mode = pm.getPickMode();
        singleAtom.add(null);

        sc.addSettingsListener(this);
    }

    /**
     * Returns whether highlighting is enabled.
     *
     * @return
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Gets highlighted (picked) atom.
     *
     * @return highlighted atom or {@code null} if there is none
     */
    public Atom getHighlightedAtom() {
        return atom;
    }

    /**
     * Retrieves highlighted atoms based on picked atom and current pick mode of {@link PickManager}.
     *
     * @return highlighted atoms or empty list if there are none
     */
    public List<Atom> getHighlightedAtoms() {
        if (atom == null) {
            return Collections.emptyList();
        }

        List<Atom> atoms;
        switch (pm.getPickMode()) {
            case NONE:
                atoms = Collections.emptyList();
                break;
            case RESIDUE:
                atoms = atom.getResidue().getAtoms();
                break;
            case CHAIN:
                atoms = atom.getChain().getAtoms();
                break;
            case SECONDARY_STRUCTURE:
                atoms = atom.getResidue().getAtoms();
                break;
            case ATOM:
            default:
                singleAtom.set(0, atom);
                atoms = singleAtom;
                break;
        }

        return atoms;
    }

    /**
     * Gets highlighted tunnel.
     *
     * @return highlighted tunnel
     */
    public Tunnel getHighlightedTunnel() {
        return tunnel;
    }

    /**
     * Gets index of highlighted tunnel sphere.
     *
     * @return highlighted tunnel sphere index
     */
    public int getHighlightedTunnelSphere() {
        return tunnelSphere;
    }

    /**
     * Highlights picked item.
     *
     * @param x x mouse position
     * @param y y mouse position
     *
     * @return {@code true} if refresh display, {@code false} otherwise
     */
    public boolean updateHighlight(int x, int y) {
        return updateHighlight(x, y, true);
    }

    private boolean updateHighlight(int x, int y, boolean toolTip) {
        if (!enabled) {
            return false;
        }

        GLJPanel panel = dm.getGLPanel(DisplayType.DEFAULT);

        PickMode mode = pm.getPickMode();
        PickResult pickResult = pm.doScreenPick(x, y, panel.getWidth(), panel.getHeight(),
                rm.getRenderableStructures(), false);

        Atom pickedAtom = pickResult.getType() == PickResult.ATOM
                ? (Atom) pickResult.getItem() : null;

        boolean refresh = pickedAtom != atom || mode != this.mode;
        String toolTipText = null;

        // clear previous highlight
        this.mode = mode;
        atom = null;
        tunnel = null;
        tunnelSphere = -1;

        if (pickResult.getType() == PickResult.TUNNEL) {
            tunnel = (Tunnel) pickResult.getItem();
            tunnelSphere = pickResult.getIndex();
            toolTipText = ((Tunnel) pickResult.getItem()).getTooltipText(pickResult.getIndex());
            refresh = true;
        } else if (pickResult.getType() == PickResult.ATOM) {
            atom = pickedAtom;
            // TODO move to renderable structure and strategies
            // check element visibility
//            RenderableStructure rs = renderableStructures.get(atom.getStructure());
//            Set<RenderingType> types = rs.getRenderingTypes();
//            if (types.contains(StructureRenderingType.STRUCTURE_POINTS)
//                    || types.contains(StructureRenderingType.STRUCTURE_DOTS)
//                    || types.contains(StructureRenderingType.STRUCTURE_LINES)
//                    || types.contains(StructureRenderingType.STRUCTURE_ATRACE)
//                    || types.contains(StructureRenderingType.STRUCTURE_STICKS_AO)
//                    || types.contains(StructureRenderingType.STRUCTURE_BSTICKS_AO)
//                    || types.contains(StructureRenderingType.STRUCTURE_VDW_AO)
//                    || types.contains(StructureRenderingType.STRUCTURE_CARTOON)) {
            if (mode == PickMode.ATOM) {
                toolTipText = atom.getToolTipText();
            } else if (mode == PickMode.RESIDUE) {
                toolTipText = atom.getResidue().getToolTipText();
            } else if (mode == PickMode.CHAIN) {
                toolTipText = atom.getChain().getToolTipText();
            } else if (mode == PickMode.SECONDARY_STRUCTURE) {
                toolTipText = atom.getResidue().getToolTipText();
            }
//            } else {
//                toolTipText = null;
//            }
        }

        // NOTE mixing functionality but ok as it is small scale
        if (toolTip && toolTipText != null) {
            updateToolTip(panel, x, y, toolTipText);
        } else if (panel.getToolTipText() != null) {
            panel.setToolTipText(null);
        }

        return refresh;
    }

    /**
     * Updates highlight when the display is animated.
     */
    @Override
    public void preProcess(GL2GL3 gl) {
        GLAnimatorControl animator = dm.getAnimator(DisplayType.DEFAULT);
        if (!enabled || !animator.isAnimating()) {
            return;
        }

        Point c = MouseInfo.getPointerInfo().getLocation();
        GLJPanel panel = dm.getGLPanel(DisplayType.DEFAULT);

        SwingUtilities.convertPointFromScreen(c, panel);

        if (0 <= c.x && c.x < panel.getWidth()
                && 0 <= c.y && c.y < panel.getHeight()) {
            // disable tool tip when animating
            updateHighlight(c.x, c.y, false);
        }
    }

    /**
     * Listens to the change of the {@code selectionHighlightEnabled} setting.
     */
    @Override
    public void settingsChanged(SettingsEvent e) {
        if (enabled != sc.isSelectionHighlightingEnabled()) {
            enabled = sc.isSelectionHighlightingEnabled();
            RenderingRefresher.requestRefresh();
        }
    }

    /**
     * Updates component's tool tip text while hiding the tool tip and resetting the intial delay (before the tool tip
     * is shown) timer. There was no good way to do it, e.g., any alternative tool tip manager was found nor the Swing's
     * could be extended (customized).
     */
    private void updateToolTip(JComponent c, int x, int y, String text) {
        // set tool tip text
        c.setToolTipText(text);

        // force hide tool tip using mouse pressed event, also resets the
        // initial delay timer so that the user can highlight an element without
        // being occluded by the tool tip
        MouseEvent fakePress
                = new MouseEvent(c, 0, System.nanoTime(), 0, x, y, 0, false);

        // mouseReleased is not needed since ToolTipManager does not react to it
        ToolTipManager.sharedInstance().mousePressed(fakePress);
    }

//==============================================================================
// NMA - TODO comments
//==============================================================================
    private List<Integer> tunnelSphereList = new ArrayList<>();

    public void setHighlightedTunnelSphere(int tunnelSphere) {
        this.tunnelSphere = tunnelSphere;
    }

    public void addHighlightedSphere(int tunnelSphere) {
        this.tunnelSphereList.add(Integer.valueOf(tunnelSphere));
    }

    public void removeHighlightedSphere(int tunnelSphere) {
        this.tunnelSphereList.remove(Integer.valueOf(tunnelSphere));
    }

    public void setTunnel(Tunnel tunnel) {
        this.tunnel = tunnel;
    }

    public List<Integer> getHighlightedSphereList() {
        return tunnelSphereList;
    }
}
