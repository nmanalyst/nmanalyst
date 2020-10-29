package com.caversoft.clipplane;

import com.caversoft.color.Color;
import com.caversoft.structure.controller.StorableStructure;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.HashMap;
import java.util.Map;
import javax.vecmath.Matrix4f;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = StorableClipPlane.UUID, fieldOrder = { "slice", "id", "distance",
    "color", "enabled", "inverted", "locked", "visible", "clipSelections", "clipTunnels",
    "clippingEnabled", "structureTransformation", "lockedRotation", "invStructureViewRotation",
    "structure"
})
public class StorableClipPlane {
    
    public static final String UUID = "0f73cd3e-3223-4dd4-8d38-9447ab386b54";
    
    @XStreamAlias("slice")
    public StorableClipPlane slice;
    
    @XStreamAlias("id")
    public int id;
    
    @XStreamAlias("distance")
    public float distance;
    
    @XStreamAlias("color")
    public Color color;
    
    @XStreamAlias("enabled")
    public boolean enabled;
    
    @XStreamAlias("inverted")
    public boolean inverted;
    
    @XStreamAlias("locked")
    public boolean locked;
    
    @XStreamAlias("visible")
    public boolean visible;
    
    @XStreamAlias("clipSelections")
    public boolean clipSelections;
    
    @XStreamAlias("clipTunnels")
    public boolean clipTunnels;
    
    @XStreamAlias("clippingEnabled")
    public Map<ClippingType, Boolean> clippingEnabled = new HashMap<>();
    
    @XStreamAlias("structureTransformation")
    public Matrix4f structureTransformation;
    
    @XStreamAlias("lockedRotation")
    public Matrix4f lockedRotation;
    
    @XStreamAlias("invStructureViewRotation")
    public Matrix4f invStructureViewRotation;
    
    @XStreamAlias("structure")
    public StorableStructure structure;
    
}
