package cz.caver.nma.model;

import com.caversoft.tunnel.model.TunnelSnapshot;
import org.apache.commons.lang3.builder.HashCodeBuilder;

/**
 *
 * @author Guest
 */
public class ModeExploration extends ModeTrajectory implements Comparable<ModeTrajectory> {

    /**
     * Unique ID.
     */
    final private int internalId;
    /**
     * Counter for generating of unique ID's.
     */
    private static int idCounter = 0;
    private final boolean isCombined;
    private int modeRange;

    private TunnelSnapshot currentInitialTunnelSnapshot;

    public ModeExploration(boolean isCombined) {
        this.internalId = ++idCounter;
        this.isCombined = isCombined;
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof ModeExploration)) {
            return false;
        }
        ModeExploration other = (ModeExploration) obj;
//        if (internalId != other.getInternalId()) {
//            return false;
//        }
        if (!chains.equals(other.getChains())
                || structure != other.getStructure()
                || amplitude != other.getAmplitude()
                || modeRange != other.getModeRange()
                || tunnel != other.getTunnel()
                || isCombined != other.isIsCombined()) {
            return false;
        }

        return true;
    }

    @Override
    public int hashCode() {
//        int hash = 7;
//        hash = 79 * hash + internalId;
//        return hash;
        return new HashCodeBuilder(). // two randomly chosen prime numbers
                // if deriving: appendSuper(super.hashCode()).
                append(structure).
                append(chains).
                append(amplitude).
                append(modeRange).
                append(tunnel).
                append(isCombined).
                toHashCode();
    }

    public void setModeRange(int range) {
        this.modeRange = range;
    }

    public int getModeRange() {
        return this.modeRange;
    }

    public boolean isIsCombined() {
        return isCombined;
    }

    public TunnelSnapshot getCurrentInitialTunnelSnapshot() {
        return currentInitialTunnelSnapshot;
    }

    public void setCurrentInitialTunnelSnapshot(TunnelSnapshot currentInitialTunnelSnapshot) {
        this.currentInitialTunnelSnapshot = currentInitialTunnelSnapshot;
    }

}
