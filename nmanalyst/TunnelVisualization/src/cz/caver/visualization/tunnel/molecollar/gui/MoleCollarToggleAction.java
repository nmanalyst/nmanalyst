package cz.caver.visualization.tunnel.molecollar.gui;

import cz.visitlab.gui.AbstractToggleAction;
import java.beans.PropertyChangeListener;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.util.NbBundle;

/**
 * The toggle action controlling the
 * {@link cz.caver.visualization.tunnel.aam.gui.AnimoAminoMinerTopComponent}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @see ResidueGraphTopComponent
 * @see AbstractToggleAction
 */
//@ActionID(category = "Window", id = "cz.caver.visualization.tunnel.contours.gui.MoleCollarToggleAction")
//@ActionRegistration(displayName = "#CTL_ContourToggleAction", lazy = false)
//@ActionReferences({
//    @ActionReference(path = "Menu/Tunnel", position = 22, separatorAfter = 23),
//    @ActionReference(path = "Toolbars/Computation", position = 14)
//})
@NbBundle.Messages("CTL_ContourToggleAction=Contours")
public final class MoleCollarToggleAction extends AbstractToggleAction implements PropertyChangeListener {

    public MoleCollarToggleAction() {
        super(MoleCollarTopComponent.UNIQUE_NAME, Bundle.CTL_ContourToggleAction(), "resources/contours.png");
    }
}
