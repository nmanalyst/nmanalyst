package cz.caver.video.gui;

import java.awt.event.ActionEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionRegistration;
import org.openide.util.HelpCtx;
import org.openide.util.NbBundle.Messages;
import org.openide.util.actions.BooleanStateAction;
import static org.openide.util.actions.BooleanStateAction.PROP_BOOLEAN_STATE;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

//@ActionID(category = "Tools", id = "cz.caver.video.gui.VideoCaptureToggleAction")
//@ActionRegistration(displayName = "#CTL_VideoCaptureToggleAction", lazy = false)
//@ActionReference(path = "Toolbars/Tools", position = 25)
@Messages("CTL_VideoCaptureToggleAction=Video Capture")
public final class VideoCaptureToggleAction extends BooleanStateAction implements PropertyChangeListener {

    @Override
    protected void initialize() {
        super.initialize();
        TopComponent tc = WindowManager.getDefault().findTopComponent("VideoCaptureTopComponent");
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
        return "Video Capture";
    }
    
    @Override
    protected String iconResource() {
        return "cz/caver/video/gui/dynamics.png";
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
                TopComponent tc = WindowManager.getDefault().findTopComponent("VideoCaptureTopComponent");
                tc.open();
                tc.requestActive();
            } else {
                // action button has been released
                TopComponent tc = WindowManager.getDefault().findTopComponent("VideoCaptureTopComponent");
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
