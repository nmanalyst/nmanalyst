package cz.caver.nma.batch;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;

/**
 * Whether Rank by Gate Opening may run, and on which structure.
 *
 * <p>The ranking sweeps one structure: the one whose modes are combined for the chart. The components behind it are
 * built for one active structure; with several active they take whichever the structure controller hands out
 * first. So the ranking runs only when exactly one structure is active and, where a combination records the
 * structure it belongs to, that structure is the active one. Otherwise it stops before any computation, and the
 * message says what to do.</p>
 *
 * <p>Pure: the structures and a way to name them in, a decision out.</p>
 *
 * @author pierreb
 */
public final class GateRankingGuard {

    /**
     * The outcome: the structure to sweep, or a message for the user.
     *
     * @param <S> the structure type
     */
    public static final class Decision<S> {

        private final S structure;
        private final String message;

        private Decision(S structure, String message) {
            this.structure = structure;
            this.message = message;
        }

        /** @return whether the ranking may run */
        public boolean runs() {
            return message == null;
        }

        /** @return the structure the ranking sweeps; null when it does not run */
        public S getStructure() {
            return structure;
        }

        /** @return what to tell the user when the ranking does not run; null when it runs */
        public String getMessage() {
            return message;
        }
    }

    private GateRankingGuard() {
    }

    /**
     * Before the ranking starts.
     *
     * @param <S>              the structure type
     * @param activeStructures the active structures; may be null or empty
     * @param chartStructures  the structures that hold a combination of modes, the ones a combined chart can show;
     *                         may be null or empty when none does
     * @param name             how a structure is named to the user
     * @return the ranking runs on the one active structure when it holds a combination, or when no structure does;
     *         otherwise the message says which structure to activate
     */
    public static <S> Decision<S> beforeStart(Collection<S> activeStructures, Collection<S> chartStructures,
            Function<S, String> name) {
        List<S> active = activeStructures == null ? new ArrayList<S>() : new ArrayList<>(activeStructures);
        List<S> charted = chartStructures == null ? new ArrayList<S>() : new ArrayList<>(chartStructures);
        String wanted;
        if (charted.isEmpty()) {
            wanted = "the structure whose modes the combined chart shows";
        } else if (charted.size() == 1) {
            wanted = name.apply(charted.get(0));
        } else {
            wanted = "one of " + names(charted, name);
        }
        if (active.isEmpty()) {
            return new Decision<>(null, "Rank by Gate Opening needs one active structure, and none is active.\n"
                    + "Activate " + wanted + " alone, then press Rank by Gate Opening again.");
        }
        if (active.size() > 1) {
            return new Decision<>(null, "Rank by Gate Opening runs on one structure, and " + active.size()
                    + " are active: " + names(active, name) + ".\n"
                    + "Activate " + wanted + " alone, then press Rank by Gate Opening again.");
        }
        S only = active.get(0);
        if (!charted.isEmpty() && !charted.contains(only)) {
            return new Decision<>(null, "The modes combined for the chart belong to " + names(charted, name)
                    + ", and the active structure is " + name.apply(only) + ".\n"
                    + "Activate " + wanted + " alone, or compute the combined chart for " + name.apply(only)
                    + ", then press Rank by Gate Opening again.");
        }
        return new Decision<>(only, null);
    }

    /**
     * On the worker, once the trajectory to sweep is known and before anything is computed.
     *
     * @param <S>                 the structure type
     * @param requested           the structure the ranking was started for
     * @param trajectoryStructure the structure of the trajectory the sweep would run on
     * @param name                how a structure is named to the user
     * @return the ranking goes on only when the trajectory belongs to the structure it was started for
     */
    public static <S> Decision<S> beforeSweep(S requested, S trajectoryStructure, Function<S, String> name) {
        if (requested != null && requested.equals(trajectoryStructure)) {
            return new Decision<>(requested, null);
        }
        return new Decision<>(null, "Rank by Gate Opening was started for " + nameOrNone(requested, name)
                + ", and the structure it would sweep is now " + nameOrNone(trajectoryStructure, name) + ".\n"
                + "Nothing was ranked. Activate " + nameOrNone(requested, name)
                + " alone, then press Rank by Gate Opening again.");
    }

    private static <S> String nameOrNone(S structure, Function<S, String> name) {
        return structure == null ? "no structure" : name.apply(structure);
    }

    private static <S> String names(List<S> structures, Function<S, String> name) {
        StringBuilder sb = new StringBuilder();
        for (S structure : structures) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(name.apply(structure));
        }
        return sb.toString();
    }
}
