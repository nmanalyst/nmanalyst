package com.caversoft.clipplane;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.List;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = "3278e5b6-5980-41f7-b17e-25019ac36ac7",
        fieldOrder = { "allClipPlanes", "selected" })
public class StorableClipPlanes {
    
    @XStreamAlias("allClipPlanes")
    public List<StorableClipPlane> allClipPlanes;
    
    @XStreamAlias("selected")
    public StorableClipPlane selected;
    
}
