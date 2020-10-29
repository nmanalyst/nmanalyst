package cz.caver.renderer;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.Set;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;

/**
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = StorableStructureRendering.UUID,
        fieldOrder = { "translation", "centeringTranslation", "rotation",
            "structureRenderingTypes", /*"selectionRenderingTypes",*/ "visible", "surfaceOpacity" })
public class StorableStructureRendering {

    public static final String UUID = "91c56969-f37d-4404-86c4-a1979d01d98f";
    
    @XStreamAlias("translation")
    public Vector3f translation;
    
    @XStreamAlias("centeringTranslation")
    public Vector3f centeringTranslation;
    
    @XStreamAlias("rotation")
    public Matrix4f rotation;
    
    @XStreamAlias("structureRenderingTypes")
    public Set<RenderingType> structureRenderingTypes;
    
    /*@Deprecated
    @XStreamAlias("selectionRenderingTypes")
    public Map<Integer, Set<RenderingType>> selectionRenderingTypes;*/
    
    @XStreamAlias("visible")
    public boolean visible;
    
    @XStreamAlias("surfaceOpacity")
    public float surfaceOpacity;
    
}
