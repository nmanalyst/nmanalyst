package cz.caver.renderer;

import com.caversoft.structure.controller.StorableStructure;
import com.caversoft.tunnel.model.StorableTunnel;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.controller.selection.StorableGlobalSelection;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.Map;

/**
 *
 * @author xbezdeka
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
//@XStreamAlias("renderings")
@WorkspaceType(uuid = StorableRenderings.UUID,
        fieldOrder = { "structureRenderings", "tunnelRenderings", "selectionRenderings" })
public class StorableRenderings {
    
    public static final String UUID = "034c462d-6905-40d8-a58d-569411ba373e";
    
    @XStreamAlias("structureRenderings")
    public Map<StorableStructure, StorableStructureRendering> structureRenderings;
    
    @XStreamAlias("tunnelRenderings")
    public Map<StorableTunnel, StorableTunnelRendering> tunnelRenderings;
    
    @XStreamAlias("selectionRenderings")
    public Map<StorableGlobalSelection, StorableSelectionRendering> selectionRenderings;
    
}
