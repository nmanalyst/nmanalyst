package cz.visitlab.gui.structure.actions;

import java.awt.event.ActionEvent;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionRegistration;
import org.openide.util.HelpCtx;
import org.openide.util.NbBundle.Messages;
import org.openide.util.actions.SystemAction;

/**
 * The special system action for depicting the structure visualization styles label.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ActionID(category = "Visualization", id = "cz.visitlab.gui.structure.actions.StructureVisualizationTitle")
@ActionRegistration(displayName = "#CTL_StructureVisualizationTitle", lazy = false)
@ActionReference(path = "Menu/Visualization", position = 1, separatorAfter = 2)
@Messages("CTL_StructureVisualizationTitle=Structure Visualization Styles")
public final class StructureVisualizationTitle extends SystemAction {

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
        return "Structure Visualization Styles";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }
}
