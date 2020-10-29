package cz.caver.renderer.util.levelsetsurf;

import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import cz.caver.controller.settings.SurfaceSettings;
import cz.caver.renderer.buffer.ColoredVertexBuffer;
import java.util.List;
import javax.vecmath.Vector4f;

/**
 * An implementation of this interface adapts data, e.g., a structure,
 * a selection, or a tunnel, for the surface computation performed using
 * {@link LSMSurfaceManager}.
 * 
 * @author xkotry
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface LSMSAdapter<D, B extends ColoredVertexBuffer> {

    /*
     * Input data and parameters
     */
    
    Structure getStructure(D data);
    
    Chain getChain(D data);

    List<Vector4f> getSphereList(D data);

    List<Vector4f> getMaskSphereList(D data);

    /**
     * <b>Warning:</b> This method is not used by {@link LSMSurfaceManager}
     * which uses {@link SurfaceSettings} directly instead.
     * 
     * @param data
     * @return 
     */
    float getProbeSize(D data);
    
    Integer getSubdivision(D data);
    
    /*
     * Surface output
     */
    
    B newBuffer(Mesh mesh);
    
    void setColors(B buffer, D data);
    
}
