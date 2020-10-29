package cz.caver.renderer.util.levelsetsurf;

import com.caversoft.structure.color.WeightedAtomList;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.structure.Structure;
import java.util.List;

/**
 *
 * @author Matúš
 */
public class LSMSurfaceEvent<IDType> {

    private LSMSurfaceGenerator<IDType> parent;
    private Mesh surfaceMesh;
    private Structure structure;
    private List<WeightedAtomList> coloringInfo;
    private IDType identifier;
    private int frame;
    private boolean canceled;

    public LSMSurfaceEvent(LSMSurfaceGenerator<IDType> parent, Mesh surfaceMesh,
            Structure structure, List<WeightedAtomList> coloringInfo, IDType identifier, int frame, boolean canceled) {
        this.parent = parent;
        this.surfaceMesh = surfaceMesh;
        this.structure = structure;
        this.coloringInfo = coloringInfo;
        this.identifier = identifier;
        this.frame = frame;
        this.canceled = canceled;
    }

    public LSMSurfaceGenerator<IDType> getParent() {
        return parent;
    }

    public Structure getStructure() {
        return structure;
    }

    public Mesh getSurfaceMesh() {
        return surfaceMesh;
    }

    public List<WeightedAtomList> getColoringInfo() {
        return coloringInfo;
    }

    public IDType getIdentifier() {
        return identifier;
    }

    public int getFrame() {
        return frame;
    }

    public boolean isCanceled() {
        return canceled;
    }
}
