package cz.visitlab.core.function;

/**
 * A functional interface that represents an action that can throw an exception during the execution.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@FunctionalInterface
public interface Action {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The default empty action.
     */
    public static Action EMPTY_ACTION = () -> {
    };

//==============================================================================
// Interface Methods
//==============================================================================
    /**
     * Performs the action, or throws an exception if unable to do so.
     */
    public void run() throws Exception;
}
