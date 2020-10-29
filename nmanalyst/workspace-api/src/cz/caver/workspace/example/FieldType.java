package cz.caver.workspace.example;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import com.thoughtworks.xstream.converters.basic.FloatConverter;
import com.thoughtworks.xstream.converters.basic.IntConverter;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import cz.caver.workspace.annotation.WorkspaceMigration;
import cz.caver.workspace.annotation.WorkspaceType;
import cz.caver.workspace.migration.MigrationContext;
import cz.caver.workspace.migration.MigrationException;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = FieldType.UUID, fieldOrder = { "value" })
public class FieldType {
    
    public static final String UUID = "aa595b3e-b2a4-4009-b589-d735a181a187";
    
    /*
     * A Field type can be changed, but a TypeMigration which specifies the new
     * type has to be provided.
     */
    @XStreamAlias("value")
    //public int value;
    public float value;
    
    @WorkspaceMigration(timestamp="18.1.2016 21:50", typeUUID = "aa595b3e-b2a4-4009-b589-d735a181a187",
            typeMigrations = {
                @WorkspaceMigration.TypeMigration(typeUUID = "aa595b3e-b2a4-4009-b589-d735a181a187", kind = WorkspaceMigration.TypeMigrationKind.FIELD_TYPE_CHANGED,
                        fieldAlias = "value", fieldType = "float")
            })
    private static void convertValueToFloat(HierarchicalStreamReader source, HierarchicalStreamWriter destination,
            MigrationContext mc) throws MigrationException {
        // start a new node with same name and copy attributes
        destination.startNode(source.getNodeName());
        mc.copyAttributes(source, destination);
        
        source.moveDown();
        String valueStr = source.getValue();
        source.moveUp();
        
        // convert value from int to float
        IntConverter intConv = new IntConverter();
        FloatConverter floatConv = new FloatConverter();
        int value = (Integer) intConv.fromString(valueStr);
        valueStr = floatConv.toString((float) value);
        
        destination.startNode("value");
        destination.setValue(valueStr);
        destination.endNode();
        
        // end the migrated node
        destination.endNode();
    }
    
}
