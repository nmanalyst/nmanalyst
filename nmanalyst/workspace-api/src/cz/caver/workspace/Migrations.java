package cz.caver.workspace;

import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import cz.caver.workspace.migration.MigrationContext;
import cz.caver.workspace.migration.MigrationException;

/**
 * Common migration methods.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class Migrations {
    
    public static void copyInner(
            HierarchicalStreamReader source,
            HierarchicalStreamWriter destination,
            MigrationContext mc) throws MigrationException {
        
        // Code taken from com.thoughtworks.xstream.io.copy.HieararchicalStreamCopier
        int attributeCount = source.getAttributeCount();
        for (int i = 0; i < attributeCount; i++) {
           destination.addAttribute(source.getAttributeName(i), source.getAttribute(i));
        }
        String value = source.getValue();
        if (value != null && value.length() > 0) {
           destination.setValue(value);
        }
        while (source.hasMoreChildren()) {
           source.moveDown();
           mc.copyNode(source, destination);
           source.moveUp();
        }
    }
    
    /**
     * Migrates keys of a map. The method expects that {@code source} is not
     * descended in the {@code <map>} node yet.
     * 
     * @param source
     * @param destination
     * @param mc
     * @param keyMigration
     * 
     * @throws MigrationException 
     */
    public static void migrateMapKeys(
            HierarchicalStreamReader source,
            HierarchicalStreamWriter destination,
            MigrationContext mc,
            Migration migration) throws MigrationException {
        
        migrateMapKeys(source, destination, mc, null, migration);
    }
    
    public static void migrateMapKeys(
            HierarchicalStreamReader source,
            HierarchicalStreamWriter destination,
            MigrationContext mc,
            String nodeName,
            Migration migration) throws MigrationException {
        
        migrateMap(source, destination, mc, nodeName, migration, Migrations::copyMigration);
    }
    
    public static void migrateMapValues(
            HierarchicalStreamReader source,
            HierarchicalStreamWriter destination,
            MigrationContext mc,
            Migration migration) throws MigrationException {
        
        migrateMapValues(source, destination, mc, null, migration);
    }
    
    public static void migrateMapValues(
            HierarchicalStreamReader source,
            HierarchicalStreamWriter destination,
            MigrationContext mc,
            String nodeName,
            Migration migration) throws MigrationException {
        
        migrateMap(source, destination, mc, nodeName, Migrations::copyMigration, migration);
    }
    
    private static void migrateMap(
            HierarchicalStreamReader source,
            HierarchicalStreamWriter destination,
            MigrationContext mc,
            String nodeName,
            Migration keyMigration,
            Migration valueMigration) throws MigrationException {
        
        // start <map> node
        source.moveDown();
        if (nodeName != null) {
            destination.startNode(nodeName);
        } else {
            destination.startNode(source.getNodeName());
        }
        
        // copy attributes, e.g., id
        mc.copyAttributes(source, destination);
        
        while (source.hasMoreChildren()) {
            // start <entry> node
            source.moveDown();
            destination.startNode(source.getNodeName());
            // migrate <key> node
            source.moveDown();
            // migrate key using specified migration if provided
            keyMigration.migrate(source, destination, mc);
            source.moveUp();
           // migrate <value> node
            source.moveDown();
            // migrate key using specified migration if provided
            valueMigration.migrate(source, destination, mc);
            source.moveUp();
            // end <entry> node
            destination.endNode();
            source.moveUp();
        }
        
        // end <map> node
        destination.endNode();
        source.moveUp();
    }
    
    private static void copyMigration(
            HierarchicalStreamReader source,
            HierarchicalStreamWriter destination,
            MigrationContext mc) throws MigrationException {
        
        mc.copyNode(source, destination);
    }
        
}
