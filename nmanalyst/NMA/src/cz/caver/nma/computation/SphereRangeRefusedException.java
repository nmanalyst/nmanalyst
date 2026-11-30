package cz.caver.nma.computation;

/**
 * A Suggest over a sphere range refused before anything is stored: the range does not fit the tunnel, or its spheres
 * give nothing to rank. Its message is the one the user reads.
 */
public class SphereRangeRefusedException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    public SphereRangeRefusedException(String message) {
        super(message);
    }

    /**
     * @param failure a failure, or the exceptions that carry one
     * @return the refusal it is or carries, or null
     */
    public static SphereRangeRefusedException in(Throwable failure) {
        for (Throwable t = failure; t != null; t = t.getCause() == t ? null : t.getCause()) {
            if (t instanceof SphereRangeRefusedException) {
                return (SphereRangeRefusedException) t;
            }
        }
        return null;
    }
}
