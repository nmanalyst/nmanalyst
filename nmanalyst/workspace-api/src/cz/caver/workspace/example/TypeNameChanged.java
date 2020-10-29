package cz.caver.workspace.example;

import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import cz.caver.workspace.annotation.WorkspaceMigration;
import cz.caver.workspace.annotation.WorkspaceMigration.SchemaMigration;
import cz.caver.workspace.annotation.WorkspaceMigration.SchemaMigrationKind;
import cz.caver.workspace.annotation.WorkspaceType;
import cz.caver.workspace.migration.MigrationContext;
import cz.caver.workspace.migration.MigrationException;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = TypeNameChanged.UUID)
//public class TypeName {
public class TypeNameChanged {
    
    public static final String UUID = "0c9f6a9a-6bc3-4dd9-a127-b477d12350a3";
    
    private static final String TYPE_NAME_CLASS = "cz.caver.workspace.example.TypeName";
    private static final String TYPE_NAME_CHANGED_CLASS = "cz.caver.workspace.example.TypeNameChanged";
    
    /*
     * Type name can be changed by providing SchemaMigration annotation with the
     * new name and writing a migration which will rename the nodes in the
     * workspace stream.
     */
    @WorkspaceMigration(timestamp="20.1.2016 13:00", typeUUID = UUID,
            schemaMigrations = {
                @SchemaMigration(typeUUID = UUID, kind = SchemaMigrationKind.TYPE_NAME_CHANGED,
                        type = TYPE_NAME_CHANGED_CLASS)
            })
    private static void renameToTypeName(HierarchicalStreamReader source, HierarchicalStreamWriter destination,
            MigrationContext mc) throws MigrationException {
        if (TYPE_NAME_CLASS.equals(source.getNodeName())) {
            // rename the node
            destination.startNode(TYPE_NAME_CHANGED_CLASS);
            mc.copyAttributes(source, destination);
            mc.copyChildren(source, destination);
            destination.endNode();
        } else {
            // the node is named using a field (within its parent) name, do not
            // overwrite
            mc.copyNode(source, destination);
        }
    }
    
}
