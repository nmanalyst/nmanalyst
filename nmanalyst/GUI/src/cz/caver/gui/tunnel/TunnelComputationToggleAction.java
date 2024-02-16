package cz.caver.gui.tunnel;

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

/**
 * This action implements a tunnel computation toggle button on the main
 * toolbar.
 */
//@ActionID(category = "Window", id = "cz.caver.gui.tunnel.TunnelComputationToggleAction")
//@ActionRegistration(displayName = "#CTL_TunnelComputationToggleAction", lazy = false)
//@ActionReferences({
//    @ActionReference(path = "Menu/Tunnel", position = 10),
//    @ActionReference(path = "Toolbars/Computation", position = 10)
//})
@Messages("CTL_TunnelComputationToggleAction=Computation")
public final class TunnelComputationToggleAction extends BooleanStateAction implements PropertyChangeListener {

    @Override
    protected void initialize() {
        super.initialize();
        
        putValue(Action.SHORT_DESCRIPTION, "Tunnel Computation");
        
        TopComponent tc = WindowManager.getDefault().findTopComponent(TunnelTopComponent.ID);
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
        return "resources/tunnel_computation.png";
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
                TopComponent tc = WindowManager.getDefault().findTopComponent(TunnelTopComponent.ID);
                tc.open();
                tc.requestActive();
            } else {
                // action button has been released
                TopComponent tc = WindowManager.getDefault().findTopComponent(TunnelTopComponent.ID);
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
