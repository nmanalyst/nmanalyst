package cz.caver.nma.gui;

import javax.swing.JCheckBoxMenuItem;
import javax.swing.JMenuItem;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionRegistration;
import org.openide.util.HelpCtx;
import org.openide.util.actions.BooleanStateAction;
import org.openide.util.actions.Presenter;

/**
 * Menu toggle for the CNMV gate-layer annotations — the window-edge cap, the
 * out-of-lining dot and the no-clean-peak hatch.
 *
 * <p><b>WHAT IT DOES NOT TOUCH.</b> The rank spectrum, the gate-row box and the
 * rank legend draw whatever this is set to. Those three carry the ranking
 * itself; the annotations only qualify it. A reader who turns the marks off to
 * photograph a clean chart must not thereby lose the measurement, and a reader
 * who leaves them on must not be able to mistake a caveat for a datum.</p>
 *
 * <p><b>WHY A MENU ENTRY AND NOT A CHECKBOX ON THE TOPCOMPONENT.</b> The CNMV
 * control strip is already three groups deep and vertical space there is the
 * scarce resource. This is a presentation preference set once and rarely
 * revisited, not part of the compute loop, so it belongs off the panel.</p>
 *
 * <p>Registered the same way as every other {@code Menu/NMA} item — by
 * annotation, because {@code GUI/src/cz/caver/gui/layer.xml} declares that menu
 * as an empty folder and must not be edited. Sits at position 800, behind its
 * own separator, so it lands between the window openers and the batch tool.
 * {@code lazy = false} is required: a lazy registration wraps the action in a
 * plain {@code JMenuItem} and the {@link Presenter.Menu} contract is ignored,
 * which would silently cost the checkmark.</p>
 *
 * @author pierreb
 */
@ActionID(category = "NMA", id = "cz.caver.nma.gui.GateAnnotationsToggleAction")
@ActionRegistration(displayName = "#CTL_GateAnnotationsToggleAction", lazy = false)
@ActionReference(path = "Menu/NMA", position = 800, separatorBefore = 790)
public final class GateAnnotationsToggleAction extends BooleanStateAction implements Presenter.Menu {

    @Override
    protected void initialize() {
        super.initialize();
        setBooleanState(CombineNMAPlot.isGateAnnotationsVisible());
    }

    @Override
    public String getName() {
        return org.openide.util.NbBundle.getMessage(
                GateAnnotationsToggleAction.class, "CTL_GateAnnotationsToggleAction");
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    @Override
    public JMenuItem getMenuPresenter() {
        final JCheckBoxMenuItem item = new JCheckBoxMenuItem(getName(), null);
        item.setSelected(getBooleanState());
        item.addActionListener(e -> {
            setBooleanState(item.isSelected());
            // The setter is a no-op beyond storing the flag when no CNMV chart
            // is open, so an unopened plot needs no guard here.
            CombineNMAPlot.setGateAnnotationsVisible(item.isSelected());
        });
        return item;
    }
}
