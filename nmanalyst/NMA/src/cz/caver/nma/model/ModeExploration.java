package cz.caver.nma.model;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.gui.functions.Functions;
import java.util.Objects;

public class ModeExploration extends ModeTrajectory {

    private static final Log LOG = new Log(Functions.class);

    private boolean isCombined;
    private int modeRange;
    private TunnelSnapshot currentInitialTunnelSnapshot;

    private ModeExploration(Builder builder) {
        super(builder);
        this.isCombined = builder.isCombined;
        this.modeRange = builder.modeRange;
        this.currentInitialTunnelSnapshot = builder.currentInitialTunnelSnapshot;
        LOG.debug(String.format("Created new ModeExploration: id=%d, isCombined=%b, structure=%s, tunnel=%s",
                this.getInternalId(), this.isCombined, this.getStructure().getName(), this.getTunnel().getName()));
    }

    public static class Builder extends ModeTrajectory.Builder<Builder> {

        private boolean isCombined;
        private int modeRange;
        private TunnelSnapshot currentInitialTunnelSnapshot;

        public Builder(Structure structure, Tunnel tunnel) {
            super(structure, tunnel);
        }

        public Builder isCombined(boolean isCombined) {
            this.isCombined = isCombined;
            return this;
        }

        public Builder modeRange(int modeRange) {
            this.modeRange = modeRange;
            return this;
        }

        public Builder currentInitialTunnelSnapshot(TunnelSnapshot snapshot) {
            this.currentInitialTunnelSnapshot = snapshot;
            return this;
        }

        @Override
        public ModeExploration build() {
            return new ModeExploration(this);
        }

        @Override
        protected Builder self() {
            return this;
        }
    }

    public boolean isIsCombined() {
        return isCombined;
    }

    public void setIsCombined(boolean isCombined) {
        this.isCombined = isCombined;
    }

    public int getModeRange() {
        return modeRange;
    }

    public void setModeRange(int modeRange) {
        this.modeRange = modeRange;
    }

    public TunnelSnapshot getCurrentInitialTunnelSnapshot() {
        return currentInitialTunnelSnapshot;
    }

    public void setCurrentInitialTunnelSnapshot(TunnelSnapshot snapshot) {
        this.currentInitialTunnelSnapshot = snapshot;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ModeExploration)) {
            return false;
        }
        if (!super.equals(o)) {
            return false;
        }
        ModeExploration that = (ModeExploration) o;
        return isCombined == that.isCombined
                && modeRange == that.modeRange
                && Objects.equals(currentInitialTunnelSnapshot, that.currentInitialTunnelSnapshot);
    }

    @Override
    public int hashCode() {        
        return Objects.hash(super.hashCode(), isCombined, modeRange, currentInitialTunnelSnapshot);
    }

    @Override
    public String toString() {
        return "ModeExploration{"
                + "id=" + getInternalId()
                + ", isCombined=" + isCombined
                + ", modeRange=" + modeRange
                + ", structure=" + getStructure().getName()
                + ", tunnel=" + getTunnel().getName()
                + '}';
    }
}
