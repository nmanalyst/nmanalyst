package cz.caver.gui.visualization.tunnel;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionRegistration;
import org.openide.util.HelpCtx;
import org.openide.util.NbBundle.Messages;
import org.openide.util.actions.SystemAction;

@ActionID(category = "Visualization", id = "cz.caver.gui.visualization.tunnel.TunnelVisualizationTitle")
@ActionRegistration(displayName = "#CTL_TunnelVisualizationTitle", lazy = false)
@ActionReference(path = "Menu/Visualization", position = 130, separatorBefore = 120, separatorAfter = 140)
@Messages("CTL_TunnelVisualizationTitle=Tunnel Visualization Styles")
public final class TunnelVisualizationTitle extends SystemAction {

    @Override
    protected void initialize() {
        super.initialize();
        setEnabled(false);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        // TODO implement action body
    }

    @Override
    public String getName() {
        return "Tunnel Visualization Styles";
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }
}
