package com.caversoft.color.gui;

import java.awt.event.ActionEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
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
 * Action for toggling the coloring window open and closed.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
@ActionID(category = "Tools", id = "cz.caver.color.gui.ColorToggleAction")
@ActionRegistration(displayName = "#CTL_ColorToggleAction", lazy = false)
@ActionReferences({
    @ActionReference(path = "Toolbars/Tools", position = 10)
})
@Messages("CTL_ColorToggleAction=Coloring")
public final class ColorToggleAction extends BooleanStateAction implements PropertyChangeListener {

    @Override
    protected void initialize() {
        super.initialize();
        TopComponent tc = WindowManager.getDefault().findTopComponent("ColorTopComponent");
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
        return "Coloring";
    }

    @Override
    protected String iconResource() {
        return "resources/icons/colors.png";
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
                TopComponent tc = WindowManager.getDefault().findTopComponent("ColorTopComponent");
                tc.open();
                tc.requestActive();
            } else {
                // action button has been released
                TopComponent tc = WindowManager.getDefault().findTopComponent("ColorTopComponent");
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
