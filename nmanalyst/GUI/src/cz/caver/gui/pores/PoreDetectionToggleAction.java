package cz.caver.gui.pores;

import java.awt.event.ActionEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import javax.swing.Action;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.util.HelpCtx;
import org.openide.util.NbBundle.Messages;
import org.openide.util.actions.BooleanStateAction;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

//@ActionID(category = "Window", id = "cz.caver.gui.pores.PoreDetectionToggleAction")
//@ActionRegistration(displayName = "#CTL_PoreDetectionToggleAction", lazy = false)
//@ActionReferences({
//    @ActionReference(path = "Menu/Pore", position = 10),
//    @ActionReference(path = "Toolbars/Computation", position = 30)
//})
//@Messages("CTL_PoreDetectionToggleAction=Pore Computation")
public final class PoreDetectionToggleAction extends BooleanStateAction implements PropertyChangeListener {

    @Override
    protected void initialize() {
        super.initialize();
        putValue(Action.SHORT_DESCRIPTION, "Pore Computation");
        TopComponent tc = WindowManager.getDefault().findTopComponent("PoreDetectionTopComponent");
        if (tc.isOpened()) {
            setBooleanState(true);
        } else {
            setBooleanState(false);
        }
        addPropertyChangeListener(this);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        setBooleanState(!getBooleanState());
    }

    @Override
    public String getName() {
        return "Computation";
    }

    @Override
    protected String iconResource() {
        return "resources/pores.png";
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    @Override
    public void propertyChange(PropertyChangeEvent pce) {
        // check if the action boolean state has changed
        if (BooleanStateAction.PROP_BOOLEAN_STATE.equals(pce.getPropertyName())) {
            Boolean state = (Boolean) pce.getNewValue();
            if (state.equals(Boolean.TRUE)) {
                // action button has been pressed
                TopComponent tc = WindowManager.getDefault().findTopComponent("PoreDetectionTopComponent");
                tc.open();
                tc.requestActive();
            } else {
                // action button has been released
                TopComponent tc = WindowManager.getDefault().findTopComponent("PoreDetectionTopComponent");
                tc.close();
            }
        }
    }

    @Override
    public void setBooleanState(boolean value) {
        Boolean newValue = value ? Boolean.TRUE : Boolean.FALSE;
        Boolean oldValue = (Boolean) putProperty(PROP_BOOLEAN_STATE, newValue);
        firePropertyChange(PROP_BOOLEAN_STATE, oldValue, newValue);
    }
}
