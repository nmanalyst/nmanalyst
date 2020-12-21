package cz.visitlab.gui.controls.actions;

import java.util.function.BooleanSupplier;

/**
 * Represents a supplier of a {@code boolean} value that determines whether a GUI component should be active or not.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@FunctionalInterface
public interface Activator extends BooleanSupplier {

//==============================================================================
// Static Variables
//==============================================================================
    /**
     * The default activator that always returns {@code true}.
     */
    public static Activator ALWAYS_ACTIVE = () -> {
        return true;
    };
    /**
     * The default activator that always returns {@code false}.
     */
    public static Activator NEVER_ACTIVE = () -> {
        return true;
    };
}
