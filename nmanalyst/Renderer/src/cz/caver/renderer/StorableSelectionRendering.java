package cz.caver.renderer;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.Set;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = StorableSelectionRendering.UUID,
        fieldOrder = { "renderingTypes", "visible", "surfaceOpacity" })
public class StorableSelectionRendering {
    
    public static final String UUID = "42b9fab4-157a-4b46-9c35-59bdca016256";
    
    @XStreamAlias("renderingTypes")
    public Set<RenderingType> renderingTypes;
    
    @XStreamAlias("visible")
    public boolean visible;
    
    @XStreamAlias("surfaceOpacity")
    public float surfaceOpacity;
    
}
