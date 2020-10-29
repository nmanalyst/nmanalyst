package cz.caver.renderer.workspace;

import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import cz.caver.controller.selection.StorableGlobalSelection;
import cz.caver.renderer.SelectionRenderingType;
import cz.caver.renderer.StorableRenderings;
import cz.caver.renderer.StorableSelectionRendering;
import cz.caver.workspace.annotation.WorkspaceMigration;
import cz.caver.workspace.annotation.WorkspaceMigration.SchemaMigration;
import cz.caver.workspace.annotation.WorkspaceMigration.SchemaMigrationKind;
import cz.caver.workspace.annotation.WorkspaceMigration.TypeMigration;
import cz.caver.workspace.annotation.WorkspaceMigration.TypeMigrationKind;
import cz.caver.workspace.migration.ExtendedMigrationContext;
import cz.caver.workspace.migration.MigrationContext;
import cz.caver.workspace.migration.MigrationException;
import cz.caver.workspace.migration.NodeInfo;
import cz.caver.workspace.migration.NodeReader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class Migrations {
    
//    @WorkspaceMigration(timestamp = "27.8.2014 12:00", typeUUID = StorableStructureRendering.UUID,
//            typeMigrations =
//                @TypeMigration(kind = TypeMigrationKind.FIELD_ADDED, typeUUID = StorableStructureRendering.UUID,
//                    fieldName = "surfaceOpacity", fieldType = "float"))
    private static void addSurfaceOpacityToStorableStructureRendering(HierarchicalStreamReader source,
            HierarchicalStreamWriter destination, MigrationContext mc) throws MigrationException {
        // Start <StorableStructureRendering> node
        destination.startNode(source.getNodeName());
        
        // Copy <translation>, <centeringTranslation>, <rotation>, <structureRenderingTypes>,
        // <selectionRenderingTypes>, <visible>
        mc.copyChild(source, destination);
        mc.copyChild(source, destination);
        mc.copyChild(source, destination);
        mc.copyChild(source, destination);
        mc.copyChild(source, destination);
        mc.copyChild(source, destination);
        
        // Add node <surfaceOpacity>
        destination.startNode("surfaceOpacity");
        destination.setValue(Float.toString(1f));
        destination.endNode();
        
        // End <StorableStructureRendering> node
        destination.endNode();
    }
    
    @WorkspaceMigration(timestamp = "28.8.2014 10:00", typeUUID = StorableRenderings.UUID,
            schemaMigrations =
                @SchemaMigration(kind = SchemaMigrationKind.TYPE_ADDED, typeUUID = StorableSelectionRendering.UUID,
                    fieldAliases = { "renderingTypes", "visible", "surfaceOpacity" },
                    fieldTypes = { "cz.caver.renderer.RenderingType", "boolean", "float" }
                ),
            typeMigrations =
                @TypeMigration(kind = TypeMigrationKind.FIELD_ADDED, typeUUID = StorableRenderings.UUID,
                    fieldAlias = "selectionRenderings", fieldType = "java.util.Map"))
    private static void addSelectionRenderingsToStorableRenderings(HierarchicalStreamReader source, HierarchicalStreamWriter destination,
            MigrationContext mc) throws MigrationException {
        ExtendedMigrationContext emc = (ExtendedMigrationContext) mc;
        // Find <StorableGlobalSelection> nodes and read <visible> node        
        List<NodeInfo> selectionNodes = emc.getNodes(UUID.fromString(StorableGlobalSelection.UUID));
        Map<Long, Boolean> selectionVisibles = new HashMap<>();
        for (NodeInfo node : selectionNodes) {
            NodeReader reader = emc.getNodeAsReader(node);
            if (!reader.skipToChild("visible")) {
                throw new MigrationException("Cannot find field <visible> in type StorableGlobalSelection");
            }
            String visible = reader.getValue();
            selectionVisibles.put(node.getId(), Boolean.parseBoolean(visible));
        }
        
        // Start <StorableRenderings> node
        destination.startNode(source.getNodeName());
        destination.addAttribute("id", source.getAttribute("id"));
        
        // Read selection rendering types and remove them
        Map<Long, Set<String>> selectionRenderingTypes = new HashMap<>();
        
        // Move to <structureRenderings>
        source.moveDown();
        destination.startNode(source.getNodeName());
        destination.addAttribute("id", source.getAttribute("id"));
        
        while (source.hasMoreChildren()) {
            // Move to <entry>
            source.moveDown();
            destination.startNode("entry");
            
            // Copy <StorableStructure>
            mc.copyChild(source, destination);
            
            // Move to <StorableStructureRendering>
            source.moveDown();
            destination.startNode(source.getNodeName());
            destination.addAttribute("id", source.getAttribute("id"));
            
            // Copy <translation>, <centeringTranslation>, <rotation>, <structureRenderingTypes>
            mc.copyChild(source, destination);
            mc.copyChild(source, destination);
            mc.copyChild(source, destination);
            mc.copyChild(source, destination);
            
            // Read and remove the map <selectionRenderingTypes>
            int index = 0;
            source.moveDown();
            while (source.hasMoreChildren()) {
                // Move to <entry>
                source.moveDown();
                // Skip global selection id
                source.moveDown();
                source.moveUp();
                // Read the set of rendering types
                source.moveDown();
                Set<String> renderingTypes = new HashSet<>();
                while (source.hasMoreChildren()) {
                    source.moveDown();
                    renderingTypes.add(source.getValue());
                    source.moveUp();
                }
                source.moveUp();
                // Store rendering types
                long globalSelectionId = selectionNodes.get(index).getId();
                selectionRenderingTypes.put(globalSelectionId, renderingTypes);
                source.moveUp();
                index++;
            }
            source.moveUp();
            
            // Copy <visible>, <surfaceOpacity>
            mc.copyChild(source, destination);
            mc.copyChild(source, destination);
            
            // End <StorableStructureRendering>
            destination.endNode();
            source.moveUp();
            
            // Move from <entry>
            destination.endNode();
            source.moveUp();
        }
        
        // End structure renderings
        destination.endNode();
        source.moveUp();
        
        // Copy tunnel renderings
        mc.copyChild(source, destination);
        
        // Add selection renderings
        destination.startNode("selectionRenderings");
        for (Map.Entry<Long, Set<String>> srt : selectionRenderingTypes.entrySet()) {
            destination.startNode("entry");
            
            // Add reference to global selection
            destination.startNode("cz.caver.controller.selection.StorableGlobalSelection");
            destination.addAttribute("reference", Long.toString(srt.getKey()));
            destination.endNode();
            
            // Add <StorableSelectionRendering> node
            destination.startNode("cz.caver.renderer.StorableSelectionRendering");
            destination.addAttribute("uuid", StorableSelectionRendering.UUID);
            
            // Add <renderingTypes> node
            destination.startNode("renderingTypes");
            for (String renderingType : srt.getValue()) {
                destination.startNode("cz.caver.renderer.SelectionRenderingType");
                destination.addAttribute("uuid", SelectionRenderingType.UUID);
                destination.setValue(renderingType);
                destination.endNode();
            }
            destination.endNode();
            
            // Add <visible> node
            boolean visible = selectionVisibles.get(srt.getKey());
            destination.startNode("visible");
            destination.setValue(Boolean.toString(visible));
            destination.endNode();
            
            // Add <surfaceOpacity> node
            destination.startNode("surfaceOpacity");
            destination.setValue(Float.toString(1f));
            destination.endNode();
            
            // End <StorableSelectionRendering> node
            destination.endNode();
            
            // End map <entry>
            destination.endNode();
        }
        
        // End selection renderings
        destination.endNode();
        
        // End renderings
        destination.endNode();
    }
    
}
