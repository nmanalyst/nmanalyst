package cz.visitlab.core.util;

import java.util.function.Supplier;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;

/**
 * This class consists of static utility methods with various purposes.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class CodeUtils {

//==============================================================================
// Variables
//==============================================================================
    /**
     * This variable will be always {@code true} in runtime and should be always {@code false} when the code is run from
     * the IDE. The variable is set in the installer of the module and the idea is to avoid throwing exceptions in UI
     * designer.
     */
    public static boolean runtime = false;

//==============================================================================
// Equals and hashCode
//==============================================================================
    /**
     * Tests if two objects are "equal to" each other using a custom test performed by {@link EqualsBuilder}. The main
     * purpose of this method is to help building a consistent equals methods.
     *
     * @param o1   the first object
     * @param o2   the second object
     * @param test the custom test
     *
     * TODO: investigate the overhead for this method
     *
     * @return {@code true} if the two objects are the same; {@code false} otherwise
     */
    public static boolean equalsBuilder(Object o1, Object o2, Supplier<EqualsBuilder> test) {
        // intance check (for performance)
        if (o1 == o2) {
            return true;
        }
        // null check
        if (o1 == null || o2 == null) {
            return false;
        }
        // type check
        if (o1.getClass() != o2.getClass()) {
            return false;
        }
        // custom test
        return test.get().isEquals();
    }
}
