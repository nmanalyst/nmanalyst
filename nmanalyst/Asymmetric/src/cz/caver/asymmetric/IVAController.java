package cz.caver.asymmetric;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import java.util.ArrayList;
import java.util.List;
import org.openide.util.lookup.ServiceProvider;

/**
 * Interactive Visualization Analysis controller used to interconnect MoleCollar and AminiAnimoMiner.
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ServiceProvider(service = IVAController.class)
public class IVAController {

    private Tunnel tunnel;
    private Structure structure;
    // list of active keyframes
    private List<Integer> keyframes = new ArrayList<>();
    // sphere index with focus in MC
    private Integer sphereIndex;

    private final List<IVAListener> IVAListeners = new ArrayList<>();

    public Tunnel getTunnel() {
        return tunnel;
    }

    public void setTunnel(Tunnel tunnel) {
        this.tunnel = tunnel;
        fireIVATunnelChangedEvent(tunnel);
    }

    public void setStructure(Structure structure) {
        this.structure = structure;
        fireIVAStructureChangedEvent(structure);
    }

    public void addIVAListener(IVAListener listener) {
        IVAListeners.add(listener);
    }

    public void fireIVAStructureChangedEvent(Structure structure) {
        for (IVAListener listener : IVAListeners) {
            listener.IVAStructureChanged(structure);
        }
    }

    public void fireIVATunnelChangedEvent(Tunnel tunnel) {
        for (IVAListener listener : IVAListeners) {
            listener.IVATunnelChanged(tunnel);
        }
    }

    public void fireIVAKeyframesChanedEvent() {
        for (IVAListener listener : IVAListeners) {
            listener.IVAKeyframesChanged();
        }
    }

    public void fireSphereIndexChangedExchangeEvent(Integer sphereIndex) {
        for (IVAListener listener : IVAListeners) {
            listener.IVASphereIndexChanged(sphereIndex);
        }
    }

    public void setActiveKeyframes(List<Integer> keyframes) {
        this.keyframes = keyframes;
        fireIVAKeyframesChanedEvent();
    }

    public void setActiveKeyframe(int keyframe) {
        keyframes.clear();
        if (tunnel.getTunnelSnapshotByIndex(keyframe) != null) {
            keyframes.add(keyframe);
        }
        fireIVAKeyframesChanedEvent();
    }

    public List<Integer> getActiveKeyframes() {
        return keyframes;
    }

    public int getKeyframeCount() {
        return keyframes.size();
    }
    
    public void resetActiveKeyframes() {
        keyframes.clear();
        for (int i = 0; i < getMaxKeyframeCount(); i++) {
            if (tunnel.getTunnelSnapshotByIndex(i) != null) {
                keyframes.add(i);
            }
        }
        fireIVAKeyframesChanedEvent();
    }

    public int getMaxKeyframeCount() {
        return tunnel.getStructure().getKeyframeCount();
    }

    public void setSphereIndex(Integer sphereIndex) {
        this.sphereIndex = sphereIndex;
        fireSphereIndexChangedExchangeEvent(sphereIndex);
    }

    public Integer getSphereIndex() {
        return sphereIndex;
    }
}
