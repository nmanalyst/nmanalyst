package cz.caver.nma.verification;

/**
 * The plan a verification session runs, selected by the system property {@value #PROPERTY} (round BZ apply 15).
 * Without the property the full plan runs; an unknown name runs nothing.
 */
enum SessionPlan {

    /** The copy of _6 alone: the CNMV at 7 then 6, saved. */
    G1("G1"),
    /** The copy of _4 alone: the CNMV at 7 then 6, as on 27 September, saved. */
    G2("G2"),
    /** As G1, with the displayed frame first set to the reference snapshot through the Dynamics window. */
    G1B("G1b"),
    /** The copy of _noSNMV alone: the study's tunnel, the SNMV at mode range 106 and amplitude 5.0, saved, Suggest. */
    S1("S1"),
    /** The full plan of round BZ apply 12, steps 1 to 8. */
    F("F");

    static final String PROPERTY = "nma.verification.plan";

    private final String label;

    SessionPlan(String label) {
        this.label = label;
    }

    String label() {
        return label;
    }

    /**
     * @return the plan the property value names (in any case), the full plan when it is absent or blank, and null when
     *         it names no plan
     */
    static SessionPlan from(String value) {
        if (value == null || value.trim().isEmpty()) {
            return F;
        }
        for (SessionPlan plan : values()) {
            if (plan.label.equalsIgnoreCase(value.trim())) {
                return plan;
            }
        }
        return null;
    }
}
