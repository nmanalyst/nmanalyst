package cz.visitlab.gui;

import java.util.HashSet;
import java.util.Set;
import org.openide.util.*;
import org.openide.windows.TopComponent;
import cz.visitlab.core.controller.AbstractController;
import cz.visitlab.core.events.IGenericEventListener;
import cz.visitlab.core.assertion.Assert;
import lombok.NonNull;

/**
 * The abstract top component that defines a common behavior for all top components that can send an input to a
 * controller.
 * <p>
 * Note that proper annotations have to be still defined in the extending class.
 *
 * @param <T> the type of the controller that can automatically receive input from this component
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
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
     * The collection of toggle actions that controls this component and can receive a feedback from it.
     */
    private final Set<AbstractToggleAction> toggleActions = new HashSet<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AbstractTopComponent} with a specified name and controller. The controller is identified
     * by its class and it is automatically initialized. However, the top component will not be registered as a listener
     * to the controller.
     * <p>
     * Note that the controller has to support the Lookup API.
     * <p>
     * The constructor internally calls {@link #AbstractTopComponent(Class, String,String, boolean)} method with an
     * empty tool tip text and false for registration flag.
     *
     * @param controllerClass the class of a controller that will be linked to this top component
     * @param name            the name of this top component
     *
     * @throws IllegalArgumentException if the {@code name} is an empty string
     * @throws IllegalStateException    if the method fails to initialize the controller
     */
    public AbstractTopComponent(@NonNull Class<? extends T> controllerClass, @NonNull String name) throws IllegalArgumentException, IllegalStateException {
        this(controllerClass, Assert.nonEmpty(name, "name"), "", false);
    }

    /**
     * Constructs a new {@link AbstractTopComponent} with a specified name, tool tip, and controller. The controller is
     * identified by its class and it is automatically initialized. The top component can be also optionally registered
     * as a listener to this controller.
     * <p>
     * Note that the controller has to support the Lookup API.
     *
     * @param controllerClass  the class of a controller that will be linked to this top component
     * @param name             the name of this top component
     * @param toolTipText      the tool tip for this top component
     * @param registerListener if {@code true} this component will be registered as listener to the controller
     *
     * @throws IllegalArgumentException if the {@code name} is an empty string
     * @throws IllegalStateException    if the method fails to initialize the controller
     */
    public AbstractTopComponent(@NonNull Class<? extends T> controllerClass, @NonNull String name, String toolTipText, boolean registerListener) {
        setName(Assert.nonEmpty(name, "name"));
        //setDisplayName(Assert.nonEmpty(name, "name")); // JB: this messes up other components where we use only setName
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
     * @param action the new toggle action to be registered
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
}
