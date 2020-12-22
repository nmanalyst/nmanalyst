package cz.visitlab.gui.tunnel.actions;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionRegistration;
import org.openide.util.HelpCtx;
import org.openide.util.NbBundle.Messages;
import org.openide.util.actions.SystemAction;

/**
 * The special system action for depicting the tunnel visualization styles label.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ActionID(category = "Visualization", id = "cz.caver.gui.visualization.tunnel.TunnelVisualizationTitle")
@ActionRegistration(displayName = "Tunnel Visualization Styles", lazy = false)
@ActionReference(path = "Menu/Visualization", position = 130, separatorBefore = 120, separatorAfter = 140)
public final class TunnelVisualizationTitle extends SystemAction {

    /**
     * {@inheritDoc}
     * <p>
     * Makes sure that the action is always disabled.
     */
    @Override
    protected void initialize() {
        super.initialize();
        setEnabled(false);
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void actionPerformed(ActionEvent e) {
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getName() {
        return "Tunnel Visualization Styles";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }
}
