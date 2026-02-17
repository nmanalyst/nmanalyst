package cz.caver.nma;

import com.caversoft.structure.Structure;
import cz.caver.nma.model.NMA;

import java.util.LinkedHashMap;
import java.util.Objects;

/**
 * Immutable container for mode enhancement suggestion results.
 *
 * <p>Stores modes ranked by similarity to a selected reference mode,
 * along with computation metadata for reproducibility and debugging.</p>
 */
public class EnhancementResult {

    // ==================== Core Fields ====================
    
    /** The structure this result belongs to. */
    private final Structure structure;
    
    /** Internal ID of the tunnel analyzed. */
    private final int tunnelInternalId;
    
    /** Name of the tunnel analyzed. */
    private final String tunnelName;
    
    /** The reference mode that was selected for enhancement. */
    private final int selectedModeNumber;
    
    /** Name of the selected mode. */
    private final String selectedModeName;
    
    /** Modes ranked by overlap with selected mode (ascending: least similar first). */
    private final LinkedHashMap<NMA, Double> rankedModes;
    
    /** Total number of modes scanned. */
    private final int totalModesScanned;
    
    /** Timestamp when computation completed. */
    private final long computationTimestamp;
    
    /** Duration of computation in milliseconds. */
    private final long computationDurationMs;
    
    /** Whether mass weighting was used. */
    private final boolean massWeighted;

    // ==================== Constructor ====================
    
    private EnhancementResult(Builder builder) {
        this.structure = Objects.requireNonNull(builder.structure, "structure");
        this.tunnelInternalId = builder.tunnelInternalId;
        this.tunnelName = builder.tunnelName;
        this.selectedModeNumber = builder.selectedModeNumber;
        this.selectedModeName = builder.selectedModeName;
        this.rankedModes = builder.rankedModes != null ? builder.rankedModes : new LinkedHashMap<>();
        this.totalModesScanned = builder.totalModesScanned;
        this.computationTimestamp = builder.computationTimestamp;
        this.computationDurationMs = builder.computationDurationMs;
        this.massWeighted = builder.massWeighted;
    }

    // ==================== Accessors ====================
    
    public Structure getStructure() {
        return structure;
    }

    public int getTunnelInternalId() {
        return tunnelInternalId;
    }

    public String getTunnelName() {
        return tunnelName;
    }

    public int getSelectedModeNumber() {
        return selectedModeNumber;
    }

    public String getSelectedModeName() {
        return selectedModeName;
    }

    public LinkedHashMap<NMA, Double> getRankedModes() {
        return rankedModes;
    }
    
    /**
     * Returns the ranked modes as a LinkedHashMap for backward compatibility.
     */
    public LinkedHashMap<NMA, Double> getRankedModesAsLinkedHashMap() {
        if (rankedModes.isEmpty()) {
            return null;
        }
        return new LinkedHashMap<>(rankedModes);
    }

    public int getTotalModesScanned() {
        return totalModesScanned;
    }

    public long getComputationTimestamp() {
        return computationTimestamp;
    }

    public long getComputationDurationMs() {
        return computationDurationMs;
    }

    public boolean isMassWeighted() {
        return massWeighted;
    }

    // ==================== Validation ====================
    
    /**
     * Validates that the result is for the expected context.
     */
    public boolean isValidForContext(int expectedTunnelId, int expectedModeNumber) {
        return tunnelInternalId == expectedTunnelId 
                && selectedModeNumber == expectedModeNumber;
    }

    /**
     * Checks if results are stale (older than specified age).
     */
    public boolean isOlderThan(long maxAgeMs) {
        return (System.currentTimeMillis() - computationTimestamp) > maxAgeMs;
    }

    // ==================== Logging Support ====================
    
    /**
     * Returns a structured summary for logging.
     */
    public String getLogSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("\n═══ Mode Enhancement Suggestion Complete ═══\n");
        sb.append(String.format("Structure: %s | Tunnel: %s\n", 
                structure.getName(), tunnelName));
        sb.append(String.format("Reference mode: %d (%s)\n", 
                selectedModeNumber, selectedModeName != null ? selectedModeName : "unnamed"));
        sb.append(String.format("Modes scanned: %d | Mass-weighted: %s\n", 
                totalModesScanned, massWeighted ? "YES" : "NO"));
        sb.append(String.format("Duration: %dms\n", computationDurationMs));
        
        // Top 5 most similar modes
        if (!rankedModes.isEmpty()) {
            sb.append("─── Top Similar Modes ───\n");
            int count = 0;
            Object[] entries = rankedModes.entrySet().toArray();
            // Iterate from end (highest overlap)
            for (int i = entries.length - 1; i >= 0 && count < 5; i--, count++) {
                @SuppressWarnings("unchecked")
                java.util.Map.Entry<NMA, Double> entry = 
                        (java.util.Map.Entry<NMA, Double>) entries[i];
                sb.append(String.format("  Mode %d: overlap = %.4f\n", 
                        entry.getKey().getNumber(), entry.getValue()));
            }
        }
        
        sb.append("════════════════════════════════════════════\n");
        return sb.toString();
    }

    // ==================== Builder ====================
    
    public static class Builder {
        private Structure structure;
        private int tunnelInternalId;
        private String tunnelName;
        private int selectedModeNumber;
        private String selectedModeName;
        private LinkedHashMap<NMA, Double> rankedModes = new LinkedHashMap<>();
        private int totalModesScanned;
        private long computationTimestamp = System.currentTimeMillis();
        private long computationDurationMs;
        private boolean massWeighted = false;

        public Builder structure(Structure structure) {
            this.structure = structure;
            return this;
        }

        public Builder tunnelInternalId(int id) {
            this.tunnelInternalId = id;
            return this;
        }

        public Builder tunnelName(String name) {
            this.tunnelName = name;
            return this;
        }

        public Builder selectedModeNumber(int number) {
            this.selectedModeNumber = number;
            return this;
        }

        public Builder selectedModeName(String name) {
            this.selectedModeName = name;
            return this;
        }

        public Builder rankedModes(LinkedHashMap<NMA, Double> modes) {
            this.rankedModes = modes != null ? modes : new LinkedHashMap<>();
            return this;
        }

        public Builder totalModesScanned(int count) {
            this.totalModesScanned = count;
            return this;
        }

        public Builder computationTimestamp(long timestamp) {
            this.computationTimestamp = timestamp;
            return this;
        }

        public Builder computationDurationMs(long duration) {
            this.computationDurationMs = duration;
            return this;
        }

        public Builder massWeighted(boolean weighted) {
            this.massWeighted = weighted;
            return this;
        }

        public EnhancementResult build() {
            return new EnhancementResult(this);
        }
    }
}