package cz.caver.workspace.migration;

import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import java.util.Calendar;
import java.util.UUID;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class MigrationConstants {
    
    public static final String GENERATED_WORKSPACE = "META-INF/workspace.xml";
    
    public static final UUID WORKSPACE_ROOT_UUID = UUID.fromString("ce3fdc7e-1f53-4267-bcd3-393d1fb07031");
    
    public static final String UUID_ATTRIBUTE = "uuid";
    
    public static final Class<?>[] MIGRATION_PARAM_TYPES = {
        HierarchicalStreamReader.class,
        HierarchicalStreamWriter.class,
        MigrationContext.class
    };
    
    public static Calendar getDefaultWorkspaceTimestamp() {
        Calendar timestamp = Calendar.getInstance();
        timestamp.set(2014, 0, 0);
        return timestamp;
    }
    
}
