package cz.caver.nma.computation;

import com.caversoft.structure.Structure;
import java.util.Objects;

/**
 * Composite key for structure + tunnel combination. Used for memoizing
 * suggestion results per tunnel.
 */
public final class StructureTunnelKey {

    private final Structure structure;
    private final int tunnelInternalId;

    public StructureTunnelKey(Structure structure, int tunnelInternalId) {
        this.structure = Objects.requireNonNull(structure, "structure");
        this.tunnelInternalId = tunnelInternalId;
    }

    public Structure getStructure() {
        return structure;
    }

    public int getTunnelInternalId() {
        return tunnelInternalId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        StructureTunnelKey that = (StructureTunnelKey) o;
        return tunnelInternalId == that.tunnelInternalId
                && Objects.equals(structure, that.structure);
    }

    @Override
    public int hashCode() {
        return Objects.hash(structure, tunnelInternalId);
    }

    @Override
    public String toString() {
        return structure.getName() + ":" + tunnelInternalId;
    }
}
