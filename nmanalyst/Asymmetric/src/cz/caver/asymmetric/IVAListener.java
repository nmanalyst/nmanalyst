package cz.caver.asymmetric;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import java.util.EventListener;

/**
 *
 * @author Jan Byška <author01@nmanalyst.invalid>
 */
public interface IVAListener extends EventListener {

    public void IVAStructureChanged(Structure structure);

    public void IVATunnelChanged(Tunnel tunnel);
    
    public void IVAKeyframesChanged();
    
    public void IVASphereIndexChanged(Integer sphereIndex);
}
