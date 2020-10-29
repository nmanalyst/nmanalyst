package cz.caver.gui.visualization.structure;

import java.awt.event.ActionEvent;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionRegistration;
import org.openide.util.HelpCtx;
import org.openide.util.NbBundle.Messages;
import org.openide.util.actions.SystemAction;

@ActionID(category = "Visualization", id = "cz.caver.gui.visualization.structure.StructureVisualizationTitle")
@ActionRegistration(displayName = "#CTL_StructureVisualizationTitle", lazy = false)
@ActionReference(path = "Menu/Visualization", position = 1, separatorAfter = 2)
@Messages("CTL_StructureVisualizationTitle=Structure Visualization Styles")
public final class StructureVisualizationTitle extends SystemAction {

    @Override
    protected void initialize() {
        super.initialize();
        setEnabled(false);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        // no function
    }

    @Override
    public String getName() {
        return "Structure Visualization Styles";
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }
}
