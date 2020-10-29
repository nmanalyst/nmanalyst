package cz.caver.workspace.example;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = FieldOrder.UUID, fieldOrder = { "first", "second" })
public class FieldOrder {
    
    public static final String UUID = "1a4c7d18-ec2d-4a87-a482-3528e769ce18";
    
    /*
     * Order of fields in the class can be changed while old workspaces will
     * not be broken.
     * A field order change in the WorkspaceType will not break old workspaces,
     * but it is not recommended.
     */
    //@XStreamAlias("first")
    //public int first = 1;
    
    @XStreamAlias("second")
    public String second = "second";
    
    @XStreamAlias("first")
    public int first = 1;
    
}
