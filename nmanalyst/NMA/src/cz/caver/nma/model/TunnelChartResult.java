package cz.caver.nma.model;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.tunnel.model.Tunnel;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 *
 * @author pierreb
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
        return Double.compare(that.amplitude, amplitude) == 0
                && isCombined == that.isCombined
                && modeRange == that.modeRange
                && Objects.equals(structure, that.structure)
                && Objects.equals(tunnel, that.tunnel)
                && Objects.equals(chainIds, that.chainIds);
    }

    @Override
    public int hashCode() {
        return Objects.hash(structure, tunnel, amplitude, isCombined, modeRange, chainIds);
    }

    public Tunnel getTunnel() {
        return tunnel;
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

}
