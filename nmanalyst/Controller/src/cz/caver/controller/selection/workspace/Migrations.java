package cz.caver.controller.selection.workspace;

import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import cz.caver.controller.selection.StorableGlobalSelection;
import cz.caver.workspace.annotation.WorkspaceMigration;
import cz.caver.workspace.migration.MigrationContext;
import cz.caver.workspace.migration.MigrationException;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class Migrations {
    
    /**
     * This migration removes the <visible> node from <StorableGlobalSelection>
     * since it was moved to <StorableSelectionRendering>.
     * 
     * @param source
     * @param destination
     * @param mc
     * @throws MigrationException 
     */
    @WorkspaceMigration(timestamp = "28.8.2014 20:00", typeUUID = StorableGlobalSelection.UUID)
    private static void removeVisibleFromStorableGlobalSelection(HierarchicalStreamReader source, HierarchicalStreamWriter destination,
            MigrationContext mc) throws MigrationException {
        // Start <StorableGlobalSelection> node
        destination.startNode(source.getNodeName());
        destination.addAttribute("id", source.getAttribute("id"));
        
        // Copy <name> node
        mc.copyChild(source, destination);
        
        // Skip <visible> node
        source.moveDown();
        source.moveUp();
        
        // Copy <structureSelections>, <wasActive> nodes
        mc.copyChild(source, destination);
        mc.copyChild(source, destination);
        
        // End <StorableGlobalSelection>
        destination.endNode();
    }
    
}
