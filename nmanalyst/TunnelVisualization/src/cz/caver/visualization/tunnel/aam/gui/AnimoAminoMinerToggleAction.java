package cz.caver.visualization.tunnel.aam.gui;

import cz.visitlab.gui.AbstractToggleAction;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.util.NbBundle;

/**
 * The toggle action controlling the {@link cz.caver.visualization.tunnel.aam.gui.AnimoAminoMinerTopComponent}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @see AnimoAminoMinerTopComponent
 * @see AbstractToggleAction
 */
//@ActionID(category = "Window", id = "cz.caver.visualization.tunnel.aam.gui.AnimoAminoMinerToggleAction")
//@ActionRegistration(displayName = "#CTL_AnimoAminoMinerToggleAction", lazy = false)
//@ActionReferences({
//    @ActionReference(path = "Menu/Tunnel", position = 21),
//    @ActionReference(path = "Toolbars/Computation", position = 13)
//})
@NbBundle.Messages("CTL_AnimoAminoMinerToggleAction=Residue Graph")
public final class AnimoAminoMinerToggleAction extends AbstractToggleAction {

    /**
     * Constructs a new toggle action with required settings.
     */
    public AnimoAminoMinerToggleAction() {
        super(AnimoAminoMinerTopComponent.UNIQUE_NAME, Bundle.CTL_AnimoAminoMinerToggleAction(), "resources/residue_graph.png");
    }

}
