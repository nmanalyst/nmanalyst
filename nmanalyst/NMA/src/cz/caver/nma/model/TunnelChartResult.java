package cz.caver.nma.model;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.tunnel.model.Tunnel;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Improved TunnelChartResult with better tunnel differentiation. This enhances
 * the equals and hashCode methods to properly distinguish between different
 * tunnels.
 */
public class TunnelChartResult {

    private final Structure structure;
    private final Tunnel tunnel;
    private final double amplitude;
    private final boolean isCombined;
    private final int modeRange;
    private final List<String> chainIds;

    public TunnelChartResult(ModeExploration modeExpl) {
        this.structure = modeExpl.getStructure();
        this.tunnel = modeExpl.getTunnel();
        this.amplitude = modeExpl.getAmplitude();
        this.isCombined = modeExpl.isIsCombined();
        this.modeRange = modeExpl.getModeRange();
        this.chainIds = modeExpl.getChains().stream()
                .map(Chain::getIdentifier)
                .collect(Collectors.toList());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof TunnelChartResult)) {
            return false;
        }

        TunnelChartResult that = (TunnelChartResult) o;

        // First compare tunnel IDs precisely - this is crucial
        if (tunnel != null && that.tunnel != null) {
            if (tunnel.getInternalId() != that.tunnel.getInternalId()) {
                return false; // Different tunnels, must be different results
            }
        } else if (tunnel != null || that.tunnel != null) {
            return false; // One tunnel is null, the other isn't
        }

        // Now compare the other fields
        return Double.compare(that.amplitude, amplitude) == 0
                && isCombined == that.isCombined
                && modeRange == that.modeRange
                && Objects.equals(structure, that.structure)
                && Objects.equals(chainIds, that.chainIds);
    }

    @Override
    public int hashCode() {
        // Include tunnel ID in hash code calculation
        int tunnelId = tunnel != null ? tunnel.getInternalId() : 0;
        return Objects.hash(structure, tunnelId, amplitude, isCombined, modeRange, chainIds);
    }

    @Override
    public String toString() {
        return "TunnelChartResult{"
                + "structure=" + (structure != null ? structure.getName() : "null")
                + ", tunnel=" + (tunnel != null ? tunnel.getName() + "(ID:" + tunnel.getInternalId() + ")" : "null")
                + ", amplitude=" + amplitude
                + ", isCombined=" + isCombined
                + ", modeRange=" + modeRange
                + "}";
    }

    public boolean isModeExplorationEqual(ModeExploration modeTraj) {
        return Double.compare(modeTraj.getAmplitude(), amplitude) == 0
                && Objects.equals(structure, modeTraj.getStructure())
                && Objects.equals(tunnel, modeTraj.getTunnel())
                && Objects.equals(chainIds, modeTraj.getChains().stream().map(Chain::getIdentifier).collect(Collectors.toList()))
                && Integer.compare(modeTraj.getModeRange(), modeRange) == 0;
    }

    public Structure getStructure() {
        return structure;
    }

    public double getAmplitude() {
        return amplitude;
    }

    public List<String> getChainIds() {
        return chainIds;
    }

    public Tunnel getTunnel() {
        return tunnel;
    }

    public boolean getIsCombined() {
        return isCombined;
    }

    public int getModeRange() {
        return modeRange;
    }
}
