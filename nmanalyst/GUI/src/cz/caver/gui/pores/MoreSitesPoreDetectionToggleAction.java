package cz.caver.gui.pores;

import java.awt.event.ActionEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import org.openide.util.HelpCtx;
import org.openide.util.actions.BooleanStateAction;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

//@ActionID(category = "Window", id = "cz.caver.gui.pores.MoreSitesPoreDetectionToggleAction")
//@ActionRegistration(displayName = "#CTL_MoreSitesPoreDetectionToggleAction", lazy = false)
//@ActionReferences({
//    @ActionReference(path = "Menu/Development", position = 104, separatorBefore = 102),
//    @ActionReference(path = "Toolbars/Computation", position = 21)
//})
//@Messages("CTL_MoreSitesPoreDetectionToggleAction=Pore Computation")
public final class MoreSitesPoreDetectionToggleAction extends BooleanStateAction implements PropertyChangeListener {

    @Override
    protected void initialize() {
        super.initialize();
        TopComponent tc = WindowManager.getDefault().findTopComponent("MoreSitesPoreDetectionTopComponent");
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
        return "Pore Computation";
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
                TopComponent tc = WindowManager.getDefault().findTopComponent("MoreSitesPoreDetectionTopComponent");
                tc.open();
                tc.requestActive();
            } else {
                // action button has been released
                TopComponent tc = WindowManager.getDefault().findTopComponent("MoreSitesPoreDetectionTopComponent");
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
