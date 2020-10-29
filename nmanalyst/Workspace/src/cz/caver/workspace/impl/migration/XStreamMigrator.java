package cz.caver.workspace.impl.migration;

import com.caversoft.core.utilities.DebugUtils;
import com.caversoft.log.Log;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import com.thoughtworks.xstream.io.binary.BinaryStreamDriver;
import com.thoughtworks.xstream.io.xml.DomDriver;
import com.thoughtworks.xstream.mapper.Mapper;
import cz.caver.workspace.impl.ObsoleteWorkspaceException;
import cz.caver.workspace.impl.meta.WorkspaceMeta;
import cz.caver.workspace.impl.MigrationInfo;
import cz.caver.workspace.impl.TypeInfo;
import cz.caver.workspace.impl.meta.TypeMeta;
import cz.caver.workspace.impl.migration.TypeAwarePathTracker.NodeKind;
import cz.caver.workspace.migration.ExtendedMigrationContext;
import cz.caver.workspace.migration.NodeReader;
import cz.caver.workspace.migration.MigrationException;
import cz.caver.workspace.migration.NodeInfo;
import cz.caver.workspace.migration.Type;
import cz.caver.workspace.migration.WorkspaceType;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.xml.bind.DataBindingException;
import javax.xml.bind.JAXBContext;
import javax.xml.bind.JAXBException;
import javax.xml.transform.stream.StreamSource;
import org.apache.commons.io.IOUtils;

/**
 * Migrator for data that were serialized using XStream in binary XML form.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class XStreamMigrator extends AbstractXStreamMigrator implements ExtendedMigrationContext {
    
    /**
     * Log.
     */
    private Log log = new Log(XStreamMigrator.class);
    
    private Date timestamp;
    private Map<UUID, TypeInfo> types = new HashMap<>();
    private Set<UUID> deadTypes;
    private List<MigrationInfo> migrations;
    
    private WorkspaceMeta metadata;
    private byte[] sourceBytes;
    
    private List<NodeInfo> nodes;
    private Map<Long, String> strings;
    private Map<UUID, List<NodeInfo>> nodesByUUID = new HashMap<>();
    
    private MigrationInfo currentMigration;
    private Map<String, String> changedAliases = new HashMap<>();

    public XStreamMigrator(WorkspaceMeta metadata, Date timestamp, Set<TypeInfo> types, Set<UUID> deadTypes,
            List<MigrationInfo> migrations, Mapper mapper) {
        super(types, metadata.getTypes(), mapper);
        this.metadata = metadata;
        this.timestamp = timestamp;
        for (TypeInfo type : types) {
            this.types.put(type.getUUID(), type);
        }
        this.deadTypes = deadTypes;
        this.migrations = migrations;
    }
    
    @Override
    public List<NodeInfo> getNodes(UUID uuid) {
        List<NodeInfo> result = nodesByUUID.get(uuid);
        if (result == null) {
            result = Collections.emptyList();
        }
        return result;
    }
    
    @Override
    public NodeReader getNodeAsReader(NodeInfo node) {
        return new BinaryStreamPartReader(sourceBytes, node.getOffset(), node.getLength(), strings);
    }
    
    public InputStream migrate(InputStream source) throws ObsoleteWorkspaceException,
            MigrationException, IOException {
        
        // Compute differencies
        List<MigrationInfo> diffMigrations = doDiff();
        if (diffMigrations.isEmpty()) {
            // Nothing to migrate
            log.debug("Workspace is up to date");
            return source;
        }
        
        // Copy stream
        sourceBytes = IOUtils.toByteArray(source);
        IOUtils.closeQuietly(source);
        //DynamicBuffer buffer = new DynamicBuffer(sourceBytes);
        BinaryStreamDriver driver = new BinaryStreamDriver();
        
        // Add newly added workspace types for BinaryStreamPreProcessor to recognize
        /*Set<UUID> serializedUUIDs = new HashSet<>();
        for (TypeMeta type : serializedTypes) {
            serializedUUIDs.add(type.getUUID());
        }
        Set<TypeMeta> serializedAddedTypes = new HashSet<>(serializedTypes);
        for (TypeInfo type : types.values()) {
            if (!serializedUUIDs.contains(type.getUUID())) {
                List<FieldMeta> fields = new ArrayList<>();
                Class<?> typeClass = type.getType();
                for (String fieldName : type.getFieldOrder()) {
                    try {
                        Field field = typeClass.getDeclaredField(fieldName);
                        fields.add(new FieldMeta(fieldName, field.getType()));
                    } catch (NoSuchFieldException | SecurityException ex) {
                        // Should not happen
                    }
                }
                TypeMeta addedType = new TypeMeta(type.getUUID(), type.getAlias(), type.getType(), fields);
                serializedAddedTypes.add(addedType);
            }
        }*/
        
        // debugging support, caver_analyst.debug does not exist when not set
        boolean debug = DebugUtils.isDebugEnabled();
        int debugRound = 0;
        DomDriver debugDriver = debug ? new DomDriver() : null;
        
        log.debug("Applying " + diffMigrations.size() + " migrations");
        diffMigrations.forEach(m -> log.debug(m.getMethod().getName()));
        
        // Migrate each migration separately
        for (MigrationInfo migration : diffMigrations) {
            log.debug("Applying " + migration.getMethod().getName());
            // TODO init migrator or create new
            currentMigration = migration;
            log.info("Source length = " + sourceBytes.length + ", hashCode = " + Arrays.hashCode(sourceBytes));
            // Mark positions of nodes
            BinaryStreamPreProcessor processor = new BinaryStreamPreProcessor(serializedTypes, mapper);
            processor.process(sourceBytes);
            nodes = processor.getNodes();
            nodesByUUID = sortNodes(nodes);
            strings = processor.getStrings();
            // Migrate hierarchicaly
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            Set<TypeMeta> migratedTypes = initMigration(migration, serializedTypes, mapper);            
            migrate(driver.createReader(new ByteArrayInputStream(sourceBytes)), driver.createWriter(baos));
//            for (MigrationInfo.Migration schemaMigration : migration.getMigrations()) {
//                serializedTypes = schemaMigration.migrateTypes(serializedTypes);
//            }
            serializedTypes = migratedTypes;
            sourceBytes = baos.toByteArray();
            
            // debugging support
            if (debug) {
                String filename = debugRound + "."
                        + migration.getMethod().getDeclaringClass().getName() + "."
                        + migration.getMethod().getName() + ".xml";
                // write migration output as XML to file, e.g., 0.migrateMe.xml
                try (FileWriter fw = new FileWriter(filename)) {
                    debugCopyNode(
                            driver.createReader(new ByteArrayInputStream(sourceBytes)),
                            debugDriver.createWriter(fw));     
                    debugRound++;
                }
            }
        }
        return new ByteArrayInputStream(sourceBytes);
    }
    
    @Override
    protected void migrateReferenceNode(HierarchicalStreamReader source, HierarchicalStreamWriter destination) {
        String nodeName = source.getNodeName();
        // Migrate name if needed
        Type type = pathTracker.getNodeType();
        NodeKind kind = pathTracker.getNodeKind();
        if (type.isWorkspace() && kind != NodeKind.FIELD) {
            String alias = changedAliases.get(nodeName);
            if (alias != null) {    
                nodeName = alias;
            }
        }
        destination.startNode(nodeName);
        // References are IDs - no need to migrate
        String reference = source.getAttribute(REFERENCE_ATTRIBUTE);
        destination.addAttribute(REFERENCE_ATTRIBUTE, reference);
        // End node
        destination.endNode();
    }
    
    @Override
    protected void migrateObjectNode(HierarchicalStreamReader source, HierarchicalStreamWriter destination)
            throws MigrationException {
        // Marshalled object
        Type type = pathTracker.getNodeType();
        if (type.isWorkspace()) {
            UUID uuid = ((WorkspaceType) type).getUUID();
            if (currentMigration.getTypeUUID().equals(uuid)) {
                // Object's type evolved
                migrateObject(source, destination);
            } else {
                // Object's type is same
                super.migrateObjectNode(source, destination);
            }
        } else {
            // Not versioned object, e.g., standard Java object
            super.migrateObjectNode(source, destination);
        }
    }
    
    private void migrateObject(HierarchicalStreamReader source, HierarchicalStreamWriter destination)
            throws MigrationException {
        try {
            currentMigration.getMethod().invoke(null, source, destination, this);
        } catch (IllegalAccessException | IllegalArgumentException e) {
            throw new MigrationException(e);
        } catch (InvocationTargetException e) {
            throw new MigrationException(e.getTargetException());
        }
    }
    
    private Map<UUID, List<NodeInfo>> sortNodes(List<NodeInfo> nodes) {
        Map<UUID, List<NodeInfo>> result = new HashMap<>();
        for (NodeInfo node : nodes) {
            Type type = node.getType();
            if (node.isObject() && type.isWorkspace()) {
                UUID uuid = ((WorkspaceType) type).getUUID();
                List<NodeInfo> nodesOfType = result.get(uuid);
                if (nodesOfType == null) {
                    nodesOfType = new ArrayList<>();
                    result.put(uuid, nodesOfType);
                }
                nodesOfType.add(node);
            }
        }
        return result;
    }

    private List<MigrationInfo> doDiff() throws ObsoleteWorkspaceException {
        Date serialized = metadata.getTimestamp().getTime();
        if (serialized.compareTo(timestamp) > 0) {
            // Current software is obsolete, can't open newer workspace
            throw new ObsoleteWorkspaceException(serialized, timestamp);
        }
        // Select migrations that will be run
        List<MigrationInfo> result = new ArrayList<>();
        for (MigrationInfo migration : migrations) {
            if (migration.getTimestamp().compareTo(serialized) > 0) {
                result.add(migration);
            }
        }
        return result;
    }
    
    public static WorkspaceMeta readMetadata(InputStream in) {
        try {
            // use module class loader, sees jaxb.properties
            JAXBContext jaxb = JAXBContext.newInstance(
                    WorkspaceMeta.class.getPackage().getName(),
                    XStreamMigrator.class.getClassLoader());
            
            return jaxb.createUnmarshaller()
                    .unmarshal(new StreamSource(in), WorkspaceMeta.class)
                    .getValue();
        } catch (JAXBException ex) {
            throw new DataBindingException(ex);
        }
    }
    
    public static void writeMetadata(WorkspaceMeta metadata, OutputStream out) {
        try {
            // use module class loader, sees jaxb.properties
            JAXBContext jaxb = JAXBContext.newInstance(
                    WorkspaceMeta.class.getPackage().getName(),
                    XStreamMigrator.class.getClassLoader());
            
            jaxb.createMarshaller().marshal(metadata, out);
        } catch (JAXBException ex) {
            throw new DataBindingException(ex);
        }
    }
    
    private void debugCopyNode(HierarchicalStreamReader source, HierarchicalStreamWriter destination) {
        destination.startNode(source.getNodeName());
        
        // copy attributes
        for (int i = 0; i < source.getAttributeCount(); i++) {
            destination.addAttribute(source.getAttributeName(i), source.getAttribute(i));
        }
        
        // copy either value or children
        if (source.getValue() != null && !source.getValue().isEmpty()) {
            destination.setValue(source.getValue());
        } else {
            while (source.hasMoreChildren()) {
                source.moveDown();
                debugCopyNode(source, destination);
                source.moveUp();
            }
        }
        
        destination.endNode();
    }
    
}
