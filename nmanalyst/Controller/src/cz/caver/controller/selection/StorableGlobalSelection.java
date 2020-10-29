package cz.caver.controller.selection;

import com.caversoft.structure.controller.StorableStructure;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.HashMap;
import java.util.Map;

/**
 *
 * @author xbezdeka
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = StorableGlobalSelection.UUID,
        fieldOrder = { "name", "structureSelections", "wasActive" })
public class StorableGlobalSelection {
    
    public static final String UUID = "77456ebe-3c7a-437a-a6f6-5d4448729108";
    
    @XStreamAlias("name")
    public String name;
    
    @XStreamAlias("structureSelections")
    public Map<StorableStructure, StorableStructureSelection> structureSelections = new HashMap<>();
    
    @XStreamAlias("wasActive")
    public boolean wasActive;
    
}
