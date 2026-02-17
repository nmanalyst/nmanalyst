package cz.caver.nma.computation;

import com.caversoft.structure.Structure;
import java.util.Objects;

/**
 * Composite key for enhancement result memoization.
 * Represents (Structure, TunnelId, SelectedModeNumber) tuple.
 */
public final class EnhancementContextKey {
    
    private final Structure structure;
    private final int tunnelInternalId;
    private final int selectedModeNumber;
    
    public EnhancementContextKey(Structure structure, int tunnelInternalId, int selectedModeNumber) {
        this.structure = Objects.requireNonNull(structure, "structure");
        this.tunnelInternalId = tunnelInternalId;
        this.selectedModeNumber = selectedModeNumber;
    }
    
    public Structure getStructure() {
        return structure;
    }
    
    public int getTunnelInternalId() {
        return tunnelInternalId;
    }
    
    public int getSelectedModeNumber() {
        return selectedModeNumber;
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        EnhancementContextKey that = (EnhancementContextKey) o;
        return tunnelInternalId == that.tunnelInternalId 
                && selectedModeNumber == that.selectedModeNumber
                && Objects.equals(structure, that.structure);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(structure, tunnelInternalId, selectedModeNumber);
    }
    
    @Override
    public String toString() {
        return structure.getName() + ":tunnel" + tunnelInternalId + ":mode" + selectedModeNumber;
    }
}