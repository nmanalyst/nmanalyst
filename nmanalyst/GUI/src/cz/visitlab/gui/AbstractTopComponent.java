package cz.visitlab.gui;

import com.caversoft.core.utilities.CodeUtils;
import java.util.HashSet;
import java.util.Set;
import org.openide.util.*;
import org.openide.windows.TopComponent;
import cz.caver.core.controller.AbstractController;
import cz.caver.core.events.IGenericEventListener;
import cz.visitlab.core.assertion.Assert;
import lombok.NonNull;

/**
 * The abstract top component that defines a common behavior for all top components that can send an input to a
 * controller.
 * <p>
 * Note that proper annotations have to be still defined in the extending class.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of corresponding controller that can receive input from this component
 */
public abstract class AbstractTopComponent<T extends AbstractController> extends TopComponent implements IGenericEventListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The controller which can receive input from this component.
     */
    protected final T controller;
    /**
     * The collection of toggle actions that controls this component and can receive a feedback from this top component.
     */
    private final Set<AbstractToggleAction> toggleActions = new HashSet<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AbstractTopComponent} with a given name. The corresponding controller is also
     * initialized. Note that using this constructor the top component will not be automatically registered as listener
     * to the controller.
     * <p>
     * Note that the controller has to support the Lookup API.
     * <p>
     * The constructor internally calls
     * {@link #AbstractTopComponent(java.lang.Class, java.lang.String, java.lang.String, boolean)} method with an empty
     * tool tip text and false for registration flag.
     *
     * @param controllerClass the class of a controller that is supposed to receive input from this top component
     * @param name            the name of this top component
     *
     * @throws IllegalArgumentException if the {@code name} is an empty string
     * @throws IllegalStateException    if the method fails to initialize the controller
     */
    public AbstractTopComponent(@NonNull Class<? extends T> controllerClass, @NonNull String name) throws IllegalArgumentException, IllegalStateException {
        this(controllerClass, Assert.nonEmpty(name, "name"), "", false);
    }

    /**
     * Constructs a new {@link AbstractTopComponent} with a given name and tool tip. The corresponding controller is
     * also initialized.
     * <p>
     * Note that the controller has to support the Lookup API.
     *
     * @param controllerClass  the class of a controller that is supposed to receive input from this top component
     * @param name             the name of this top component
     * @param toolTipText      the toolTip for this top component
     * @param registerListener if {@code true} this component will be registered as listener to the controller
     *
     * @throws IllegalArgumentException if the {@code name} is an empty string
     * @throws IllegalStateException    if the method fails to initialize the controller
     */
    public AbstractTopComponent(@NonNull Class<? extends T> controllerClass, @NonNull String name, String toolTipText, boolean registerListener) {
        setName(Assert.nonEmpty(name, "name"));
        setDisplayName(Assert.nonEmpty(name, "name")); // JB: not sure why this is now needed - maybe it has something to do with me using NetBeans 11.0
        if (toolTipText == null || toolTipText.isEmpty()) {
            setToolTipText(name);
        } else {
            setToolTipText(toolTipText);
        }
        controller = (T) Lookup.getDefault().lookup(Assert.nonNull(controllerClass, "controllerClass"));
        if (controller == null) {
            throw new IllegalStateException("The controller initialization failed. "
                    + "Check whether the controller supporsts Lookup API and there is no problem in the default "
                    + "constuctor of this controller!");
        }
        if (registerListener) {
            controller.registerListener(this);
        }
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Registers a new toggle action to receive a feedback from this top component.
     *
     * @param action The new toggle action to be registered.
     */
    public void registerToggleAction(@NonNull AbstractToggleAction action) {
        toggleActions.add(action);
    }

//==============================================================================
// TopComponent
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the registered toggle actions will be switch off.
     */
    @Override
    protected void componentClosed() {
        super.componentClosed();
        toggleActions.stream().forEach((action) -> {
            action.setBooleanState(false);
        });
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the registered toggle actions will be switch on.
     */
    @Override
    protected void componentOpened() {
        super.componentOpened();
        toggleActions.stream().forEach((action) -> {
            action.setBooleanState(true);
        });
    }

    /**
     * Collects data that are supposed to be persisted in {@link java.util.Properties Properties}.
     *
     * @param properties the {@link java.util.Properties Properties} class that represents a persistent set of
     *                   properties
     */
    //public void writeProperties(java.util.Properties properties) {
    //    properties.setProperty("version", "1.0");
    //}
    /**
     * Retrieves data that were previously persisted from {@link java.util.Properties Properties}.
     *
     * @param properties the {@link java.util.Properties Properties} class that represents a persistent set of
     *                   properties
     */
    //public void readProperties(java.util.Properties properties) {
    //   String version = properties.getProperty("version");
    //}
    /**
     * This method is called from within the constructor to initialize the form. WARNING: Do NOT modify this code. The
     * content of this method is always regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        setMaximumSize(new java.awt.Dimension(360, 2147483647));

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 559, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 359, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    // End of variables declaration//GEN-END:variables
}
