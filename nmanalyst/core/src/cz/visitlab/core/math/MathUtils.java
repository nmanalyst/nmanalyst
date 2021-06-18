package cz.visitlab.core.math;

/**
 * The utility class {@code MathUtils} contains methods for performing basic numeric operations that are missing in the
 * standard java {@link Math} class.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class MathUtils {

    /**
     * The double value that is as close as possible to a half of PI.
     */
    public static final double TWO_PI = Math.PI * 2.0;

    /**
     * The double value that is as close as possible to a half of PI.
     */
    public static final double HALF_PI = Math.PI / 2.0;

    /**
     * The double value that is as close as possible to a quarter of PI.
     */
    public static final double QUARTER_PI = Math.PI / 2.0;

    /**
     * Normalizes a specified angle into the range of (0, 2*PI).
     *
     * @param angle the angle to normalize (in radians)
     *
     * @return the normalized angle
     */
    public static final double normalizeAngle(double angle) {
        double result = angle % (TWO_PI);
        if (result < 0) {
            result += TWO_PI;
        }
        return result;
    }
}
