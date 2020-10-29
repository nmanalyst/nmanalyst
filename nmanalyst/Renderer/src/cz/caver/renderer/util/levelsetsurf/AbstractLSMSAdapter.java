package cz.caver.renderer.util.levelsetsurf;

import com.caversoft.structure.primary.Chain;
import cz.caver.renderer.buffer.ColoredVertexBuffer;
import java.util.List;
import javax.vecmath.Vector4f;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public abstract class AbstractLSMSAdapter<D, B extends ColoredVertexBuffer> implements LSMSAdapter<D, B> {

    @Override
    public Chain getChain(D data) {
        return null;
    }
    
    @Override
    public List<Vector4f> getMaskSphereList(D data) {
        return null;
    }

    @Override
    public Integer getSubdivision(D data) {
        return null;
    }
    
}
