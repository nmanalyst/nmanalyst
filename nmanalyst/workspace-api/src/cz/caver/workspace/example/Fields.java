package cz.caver.workspace.example;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import cz.caver.workspace.annotation.WorkspaceMigration;
import cz.caver.workspace.annotation.WorkspaceMigration.TypeMigration;
import cz.caver.workspace.annotation.WorkspaceMigration.TypeMigrationKind;
import cz.caver.workspace.annotation.WorkspaceType;
import cz.caver.workspace.migration.MigrationContext;
import cz.caver.workspace.migration.MigrationException;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = Fields.UUID, fieldOrder = { /* first */ "last", "second", "third" })
public class Fields {
    
    public static final String UUID = "413be564-998e-4959-a0b0-8b3f2d2e8afc";
    
    /*
     * The field name (first) can be changed (last) without breaking old
     * workspaces. The name of the field also has to be changed in the field
     * order array within the WorkspaceType annotation.
     */
    @XStreamAlias("first")
    //public String first;
    public String last;
    
    /*
     * When the field alias is changed a migration has to be written because old
     * of breaking old workspaces. The change of the alias does not affect the
     * field order method of the WorkspaceType annotation.
     */
    //@XStreamAlias("second")
    @XStreamAlias("secondRENAMED")
    public String second;
    
    @WorkspaceMigration(timestamp="15.1.2016 19:20", typeUUID = Fields.UUID)
    private static void renameSecond(HierarchicalStreamReader source, HierarchicalStreamWriter destination,
            MigrationContext mc) throws MigrationException {
        // the source is in the node that is being migrated (<Settings>)
        // start a new node with same name and copy id
        destination.startNode(source.getNodeName());
        destination.addAttribute("id", source.getAttribute("id"));
        
        // copy the field first
        mc.copyChild(source, destination);
        
        // move to the node for the field second
        source.moveDown();
        // write the new secondRENAMED child node
        destination.startNode("secondRENAMED");
        // copy value of the node
        mc.copyValue(source, destination);
        // end the new node and return to the initial node
        destination.endNode();
        source.moveUp();
        
        // end the migrated node
        destination.endNode();
    }
    
    @XStreamAlias("third")
    public int third;
    
    @WorkspaceMigration(timestamp="15.1.2016 20:00", typeUUID = Fields.UUID,
            typeMigrations = {
                @TypeMigration(typeUUID = Fields.UUID, kind = TypeMigrationKind.FIELD_ADDED,
                        fieldAlias = "third", fieldType = "int")
            }
    )
    private static void addThird(HierarchicalStreamReader source, HierarchicalStreamWriter destination,
            MigrationContext mc) throws MigrationException {
        // the source is in the node that is being migrated (<Settings>)
        // start a new node with same name and copy id
        destination.startNode(source.getNodeName());
        destination.addAttribute("id", source.getAttribute("id"));
        
        // copy all "old" fields
        mc.copyChildren(source, destination);
        
        // write the new third field child node
        destination.startNode("third");
        // provide some default value
        destination.setValue("0");
        // end the new node
        destination.endNode();
        
        // end the migrated node
        destination.endNode();
    }
    
}
