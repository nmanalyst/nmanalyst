package cz.caver.asymmetric.macrogrid;

import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;

/**
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class MacroGridEvent {

    private MacroGrid grid;
    private Tunnel tunnel;
    private Mesh mesh;
    private Integer keyframe;

    public MacroGridEvent(Tunnel tunnel, Integer key) {
        this.tunnel = tunnel;
        this.keyframe = key;
    }

    public MacroGridEvent(Tunnel tunnel, MacroGrid grid, Mesh mesh, Integer key) {
        this.tunnel = tunnel;
        this.grid = grid;
        this.mesh = mesh;
        this.keyframe = key;
    }

    public Tunnel getTunnel() {
        return tunnel;
    }

    public MacroGrid getGrid() {
        return grid;
    }

    public Mesh getMesh() {
        return mesh;
    }

    public Structure getStructure() {
        if (tunnel != null) {
            return tunnel.getStructure();
        }
        return null;
    }

    public Integer getKeyFrame() {
        return keyframe;
    }
}
