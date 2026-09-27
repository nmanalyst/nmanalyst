package cz.caver.nma.gui;

import java.util.Collection;

/**
 * Which structures the Normal Mode Analysis window is updated for when their fluctuations have been computed.
 *
 * <p>A computation covers every structure that was active when it started. When the fluctuations of one of them
 * arrive, the window is updated for it if it is still among the active structures; a structure deactivated in the
 * meantime is a background one: the window is left alone for it. It is coloured by fluctuation all the same, by the
 * caller, since the colouring is the sign that its fluctuations are there. The test used to be "it is THE active
 * structure", which no structure passes when several are active, so after a computation on two structures neither
 * was coloured.</p>
 *
 * <p>Pure: the active structures and one structure in, a boolean out.</p>
 *
 * @author pierreb
 */
final class FluctuationColouringScope {

    private FluctuationColouringScope() {
    }

    /**
     * @param <S>              the structure type
     * @param activeStructures the structures active now; may be null
     * @param structure        the structure whose fluctuations have just been computed
     * @return whether the window is updated for the structure: it is one of the active structures
     */
    static <S> boolean covers(Collection<S> activeStructures, S structure) {
        return structure != null && activeStructures != null && activeStructures.contains(structure);
    }
}
