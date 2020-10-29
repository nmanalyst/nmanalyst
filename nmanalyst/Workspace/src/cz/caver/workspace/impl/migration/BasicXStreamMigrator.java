package cz.caver.workspace.impl.migration;

import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import com.thoughtworks.xstream.io.binary.BinaryStreamDriver;
import com.thoughtworks.xstream.io.path.Path;
import com.thoughtworks.xstream.mapper.Mapper;
import cz.caver.workspace.impl.TypeInfo;
import cz.caver.workspace.impl.meta.MemberMeta;
import cz.caver.workspace.impl.meta.MembersMeta;
import cz.caver.workspace.impl.meta.TypeMeta;
import cz.caver.workspace.impl.meta.WorkspaceMeta;
import cz.caver.workspace.impl.migration.TypeAwarePathTracker.NodeKind;
import cz.caver.workspace.migration.MigrationException;
import cz.caver.workspace.migration.SystemType;
import cz.caver.workspace.migration.Type;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import javax.xml.bind.JAXBContext;
import javax.xml.bind.JAXBException;
import javax.xml.transform.stream.StreamSource;
import org.apache.commons.io.IOUtils;

/**
 * The migrator could be used (currently it is not) to migrate workspaces from
 * version 1.0 to version 2.0 of CAVER Analyst.
 * WARNING: It may not work, because of not setting serializedTypes field.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class BasicXStreamMigrator extends AbstractXStreamMigrator {
    
    public static class Result {
        
        private InputStream metadata;
        private InputStream migrated;

        public Result(InputStream metadata, InputStream migrated) {
            this.metadata = metadata;
            this.migrated = migrated;
        }
        
        public InputStream getMetadata() {
            return metadata;
        }

        public InputStream getMigrated() {
            return migrated;
        }
    
    }
    
    private static final String RESOURCE_TYPES = "/resources/types.xml";
    private static final String RESOURCE_MEMBERS = "/resources/members.xml";
    
    private final String ID_ATTRIBUTE;
    
    // Support for keys migration
    private Map<String, String> memberUUIDs = new HashMap<>();
    // Support for references conversion
    private Map<Path, Integer> identifiersByPath = new HashMap<>();
    private int nextObjectId;
    
    public BasicXStreamMigrator(Set<TypeInfo> requiredTypes, Mapper mapper) throws MigrationException {
        super(requiredTypes, readTypesMeta(), mapper);
        // Init constants
        ID_ATTRIBUTE = mapper.aliasForSystemAttribute(XStreamConstants.ID_ATTRIBUTE);
        // Init member identifiers
        Set<MemberMeta> members = readMembersMeta();
        for (MemberMeta member : members) {
            memberUUIDs.put(member.getType(), member.getUUID());
        }
    }
    
    public Result migrate(InputStream source) throws MigrationException {
        BinaryStreamDriver driver = new BinaryStreamDriver();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        //WorkspaceController controller = Lookup.getDefault().lookup(WorkspaceController.class);
        try {
            // Debug - migrate to human readable XML
            /*try {
                HierarchicalStreamWriter writer = new DomDriver().createWriter(new FileWriter(
                        new File(controller.getCaverHomeFolder(), "versioned.xml")));
                migrateWorkspace(reader, writer);
                writer.close();
            } catch (IOException ex) {
                Exceptions.printStackTrace(ex);
                throw new RuntimeException(ex);
            }*/
            // Do the migration
            long start = System.currentTimeMillis();
            migrate(driver.createReader(source), driver.createWriter(baos));
            long stop = System.currentTimeMillis();
            // TODO use Log class
            System.out.println("Migration took " + (stop - start) + " millis");
            // Return metadata and migrated data
            InputStream metadata = getClass().getResourceAsStream(RESOURCE_TYPES);
            InputStream migrated = new ByteArrayInputStream(baos.toByteArray());
            return new Result(metadata, migrated);
        } catch (Exception e) {
            System.out.println("Failure path: " + pathTracker.getPath());
            throw new MigrationException(e);
        } finally {
            IOUtils.closeQuietly(source);
        }
    }

    @Override
    protected String migrateReference(String reference) throws MigrationException {
        // Convert reference from XPath to ID
        Path referencePath = pathTracker.getPath().apply(new Path(reference));
        return Integer.toString(identifiersByPath.get(referencePath));
    }
    
    @Override
    protected void migrateAttributes(HierarchicalStreamReader source, HierarchicalStreamWriter destination)
            throws MigrationException {
        // Determine type and generate new identifier
        Type currentType = pathTracker.getNodeType();
        if (currentType.isWorkspace()) {
            generateAndWriteId(destination);
        } else {
            Class<?> systemType = ((SystemType) currentType).getType();
            if (!systemType.isPrimitive() && !mapper.isImmutableValueType(systemType)) {
                generateAndWriteId(destination);
            }
        }
        // Copy other attributes
        copyAttributes(source, destination);
    }

    @Override
    protected String migrateValue(String value) throws MigrationException {
        // Detect top level map and migrate its keys (member type -> UUID)
        if (pathTracker.depth() == 3 && pathTracker.getNodeKind() == NodeKind.MAP_KEY) {
            // Path is /map/entry/key, key = "class cz.caver. ..."
            String className = value.replace("class", "").trim();
            return memberUUIDs.get(className);
        } else {
            return value;
        }
    }
    
    private void generateAndWriteId(HierarchicalStreamWriter writer) {
        nextObjectId++;
        identifiersByPath.put(pathTracker.getPath(), nextObjectId);
        writer.addAttribute(ID_ATTRIBUTE, Integer.toString(nextObjectId));
    }
    
    private static Set<TypeMeta> readTypesMeta() throws MigrationException {
        try {
            try (InputStream is = BasicXStreamMigrator.class.getResourceAsStream(RESOURCE_TYPES)) {
                if (is == null) {
                    throw new MigrationException("Resource " + RESOURCE_TYPES + " not found");
                }
                
                // use module class loader, sees jaxb.properties
                JAXBContext jaxb = JAXBContext.newInstance(
                        WorkspaceMeta.class.getPackage().getName(),
                        BasicXStreamMigrator.class.getClassLoader());
                
                return jaxb.createUnmarshaller()
                        .unmarshal(new StreamSource(is), WorkspaceMeta.class).getValue()
                        .getTypes();
            }
        } catch (JAXBException | IOException ex) {
            throw new MigrationException(ex);
        }
    }
    
    private static Set<MemberMeta> readMembersMeta() throws MigrationException {
        try {
            try (InputStream is = BasicXStreamMigrator.class.getResourceAsStream(RESOURCE_MEMBERS)) {
                if (is == null) {
                    throw new MigrationException("Resource " + RESOURCE_MEMBERS + " not found");
                }
                
                // use module class loader, sees jaxb.properties
                JAXBContext jaxb = JAXBContext.newInstance(
                        MembersMeta.class.getPackage().getName(),
                        BasicXStreamMigrator.class.getClassLoader());
                
                return jaxb.createUnmarshaller()
                        .unmarshal(new StreamSource(is), MembersMeta.class).getValue()
                        .getMembers();
            }
        } catch (JAXBException | IOException ex) {
            throw new MigrationException(ex);
        }
    }
    
}
