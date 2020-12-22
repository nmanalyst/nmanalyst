package cz.visitlab.gui;

import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.renderer.RenderManager;
import cz.visitlab.core.assertion.Assert;
import java.awt.event.ActionEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.Objects;
import javax.swing.Action;
import lombok.NonNull;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.actions.BooleanStateAction;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * The abstract class that can be used to create a user-defined toggle action that can turn on and off any top component
 * extending {@link AbstractTopComponent}.
 * <p>
 * Note that a proper annotations have to be still defined in the extending class.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractToggleAction extends BooleanStateAction implements PropertyChangeListener {

//==============================================================================
// Variables
//==============================================================================    
    /**
     * The name of a TopComponent that is controlled by this action.
     */
    private final String componentName;
    /**
     * The name of this toggle action.
     */
    private final String name;
    /**
     * The full resource name (including full path) for the action's icon.
     */
    private final String icon;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AbstractToggleAction} that will control a specified top component.
     *
     * @param componentName the name of a top component that should be controlled by this toggle action
     * @param name          the name that will be visible in GUI
     * @param icon          the full resource path for this action's icon
     *
     * @throws IllegalArgumentException if any of the parameters is an empty string
     */
    public AbstractToggleAction(@NonNull String componentName, @NonNull String name, @NonNull String icon) {
        this.componentName = Assert.nonEmpty(componentName, "controllerComponentName");
        this.name = Assert.nonEmpty(name, "name");
        this.icon = Assert.nonEmpty(icon, "icon");
    }
    
//==============================================================================
// BooleanStateAction
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * Initialize a short description and boolean state of this toggle action. The proper state is set based on whether
     * the controlled top component is opened or not.
     */
    @Override
    protected void initialize() throws IllegalStateException {
        super.initialize();

        putValue(Action.SHORT_DESCRIPTION, this.name);

        TopComponent tc = WindowManager.getDefault().findTopComponent(componentName);
        Objects.requireNonNull(tc, "The top component " + componentName + " was not found. Perhaps there is a problem in a constuctor of this top component?");

        if (tc != null) {
            if (tc instanceof AbstractTopComponent) {
                ((AbstractTopComponent) tc).registerToggleAction(this);
            }
            if (tc.isOpened()) {
                setBooleanState(true);
            } else {
                setBooleanState(false);
            }
        }
        addPropertyChangeListener(this);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Invoked when a user clicks on this toggle action.
     */
    @Override
    public void actionPerformed(@NonNull ActionEvent e) {
        setBooleanState(!getBooleanState());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getName() {
        return name;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected String iconResource() {
        return icon;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the state of the controller component will be changed - i.e., the top component will be open or
     * closed.
     *
     * @param pce {@inheritDoc}
     */
    @Override
    public void propertyChange(@NonNull PropertyChangeEvent pce) throws IllegalStateException {
        // Checks if the action boolean state has changed.
        if (BooleanStateAction.PROP_BOOLEAN_STATE.equals(pce.getPropertyName())) {
            Boolean state = (Boolean) pce.getNewValue();
            if (state.equals(Boolean.TRUE)) {
                // Action button has been pressed.
                TopComponent tc = WindowManager.getDefault().findTopComponent(componentName);
                Objects.requireNonNull(tc, "The top component " + componentName + " was not found. Perhaps there is a problem in constuctor of this top component?");
                tc.open();
                tc.requestActive();
            } else {
                // Action button has been released.
                TopComponent tc = WindowManager.getDefault().findTopComponent(componentName);
                Objects.requireNonNull(tc, "The top component " + componentName + " was not found. Perhaps there is a problem in constuctor of this top component?");
                tc.close();
            }
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the boolean state of this action is set and the property changed event is fired.
     */
    @Override
    public void setBooleanState(boolean value) {
        Boolean newValue = value ? Boolean.TRUE : Boolean.FALSE;
        Boolean oldValue = (Boolean) putProperty(PROP_BOOLEAN_STATE, newValue);
        firePropertyChange(PROP_BOOLEAN_STATE, oldValue, newValue);
    }
}
