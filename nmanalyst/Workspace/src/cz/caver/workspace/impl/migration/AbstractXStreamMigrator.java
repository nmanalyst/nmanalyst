package cz.caver.workspace.impl.migration;

import cz.caver.workspace.migration.Type;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import com.thoughtworks.xstream.mapper.Mapper;
import cz.caver.workspace.impl.MigrationInfo;
import cz.caver.workspace.migration.MigrationContext;
import cz.caver.workspace.impl.meta.TypeMeta;
import cz.caver.workspace.impl.TypeInfo;
import cz.caver.workspace.migration.MigrationException;
import cz.caver.workspace.migration.WorkspaceType;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * TODO JavaDoc
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class AbstractXStreamMigrator implements MigrationContext {
    
    protected final String CLASS_ATTRIBUTE;
    protected final String REFERENCE_ATTRIBUTE;
    
    protected Set<TypeMeta> serializedTypes;
    protected Map<UUID, TypeMeta> requiredTypes = new HashMap<>();
    protected Map<String, TypeInfo> workspaceTypes = new HashMap<>();
    // Path tracker which is able to track types
    protected TypeAwarePathTracker pathTracker;
    // Support for immutable type checking
    protected Mapper mapper;
    
    public AbstractXStreamMigrator(Set<TypeInfo> requiredTypes, Set<TypeMeta> serializedTypes, Mapper mapper) {
        this.serializedTypes = serializedTypes;
        this.mapper = mapper;
        // Set constants
        CLASS_ATTRIBUTE = mapper.aliasForSystemAttribute(XStreamConstants.CLASS_ATTRIBUTE);
        REFERENCE_ATTRIBUTE = mapper.aliasForSystemAttribute(XStreamConstants.REFERENCE_ATTRIBUTE);
        // Map required types by UUID
        for (TypeInfo type : requiredTypes) {
            this.workspaceTypes.put(type.getUUID().toString(), type);
        }
    }
    
    @Override
    public Type getSerializedType() {
        return pathTracker.getNodeType();
    }
    
    @Override
    public Type getRequiredType() throws MigrationException {
        Type serialized = getSerializedType();
        if (serialized.isWorkspace()) {
            UUID uuid = ((WorkspaceType) serialized).getUUID();
            return new WorkspaceTypeAdapter(requiredTypes.get(uuid));
        } else {
            return serialized;
        }
    }
    
    @Override
    public final void copyNode(HierarchicalStreamReader source, HierarchicalStreamWriter destination)
            throws MigrationException {
        // Copy node name
        String nodeName = source.getNodeName();
        destination.startNode(nodeName);
        // Migrate attributes
        copyAttributes(source, destination);
        // Migrate value if necessary
        copyValue(source, destination);
        // Track indicies of children
        copyChildren(source, destination);
        destination.endNode();
    }
    
    @Override
    public final void copyAttributes(HierarchicalStreamReader source, HierarchicalStreamWriter destination)
            throws MigrationException {
        // Copy attributes
        int attributeCount = source.getAttributeCount();
        for (int i = 0; i < attributeCount; i++) {
            String name = source.getAttributeName(i);
            String value = source.getAttribute(i);
            destination.addAttribute(name, value);
        }
    }
    
    @Override
    public final void copyValue(HierarchicalStreamReader source, HierarchicalStreamWriter destination)
            throws MigrationException {
        String value = source.getValue();
        if (value != null && value.length() > 0) {
            value = migrateValue(value);
            destination.setValue(value);
        }
    }
    
    @Override
    public final void copyChildren(HierarchicalStreamReader source, HierarchicalStreamWriter destination)
            throws MigrationException {
        while (source.hasMoreChildren()) {
            copyChild(source, destination);
        }
    }
    
    @Override
    public final void copyChild(HierarchicalStreamReader source, HierarchicalStreamWriter destination)
            throws MigrationException {
        source.moveDown();
        migrateNode(source, destination);
        source.moveUp();
    }
    
    protected Set<TypeMeta> initMigration(MigrationInfo migration, Set<TypeMeta> types, Mapper mapper) {
        // TODO mapper
        this.mapper = mapper;
        serializedTypes = types;
        Set<TypeMeta> migratedTypes = migration.migrateTypes(serializedTypes);
        // map required types by their UUID
        requiredTypes.clear();
        for (TypeMeta type : migratedTypes) {
            requiredTypes.put(type.getUUID(), type);
        }
        return migratedTypes;
    }
    
    /**
     * Entry point to migration. Must be called by implementing class.
     * 
     * @param source
     * @param destination
     * @throws MigrationException 
     */
    protected void migrate(HierarchicalStreamReader source, HierarchicalStreamWriter destination)
            throws MigrationException {
        // Wrap source reader to track paths, root node is <map>
        TypeAwarePathTrackingReader wrapped = new TypeAwarePathTrackingReader(source, serializedTypes, mapper);
        pathTracker = wrapped.getPathTracker();
        // Migrate hierarchicaly
        migrateNode(wrapped, destination);
    }
    
    protected void migrateNode(HierarchicalStreamReader source, HierarchicalStreamWriter destination)
            throws MigrationException {       
        // Migrate object node or reference node
        String reference = source.getAttribute(REFERENCE_ATTRIBUTE);
        if (reference != null) {
            migrateReferenceNode(source, destination);
        } else {
            migrateObjectNode(source, destination);
        }
    }
    
    protected void migrateReferenceNode(HierarchicalStreamReader source, HierarchicalStreamWriter destination)
            throws MigrationException {
        // Copy node name
        String nodeName = source.getNodeName();
        destination.startNode(nodeName);
        // Copy reference attribute
        String reference = source.getAttribute(REFERENCE_ATTRIBUTE);
        reference = migrateReference(reference);
        destination.addAttribute(REFERENCE_ATTRIBUTE, reference);
        // End node
        destination.endNode();
    }
    
    protected void migrateObjectNode(HierarchicalStreamReader source, HierarchicalStreamWriter destination)
            throws MigrationException {
        // Copy node name
        String nodeName = source.getNodeName();
        destination.startNode(nodeName);
        // Migrate attributes
        migrateAttributes(source, destination);
        // Migrate value if necessary
        copyValue(source, destination);
        // Track indicies of children
        copyChildren(source, destination);
        // End node
        destination.endNode();
    }
    
    /**
     * Default implementation which copies reference.
     * 
     * @param reference
     * @return 
     */
    protected String migrateReference(String reference) throws MigrationException {
        return reference;
    }
    
    /**
     * Default implementation which copies attributes and migrates reference attribute.
     * Reference is migrated separately using <c>migrateReference</c> method.
     * 
     * @param source
     * @param destination 
     */
    protected void migrateAttributes(HierarchicalStreamReader source, HierarchicalStreamWriter destination)
            throws MigrationException {
        copyAttributes(source, destination);
    }
    
    /**
     * Default implementation which does not modify value.
     * 
     * @param value
     * @return 
     */
    protected String migrateValue(String value) throws MigrationException {
        return value;
    }
    
    /**
     * Default implementation which copies value.
     * 
     * @param source
     * @param destination
     * @throws MigrationException 
     */
    protected void migrateValue(HierarchicalStreamReader source, HierarchicalStreamWriter destination)
            throws MigrationException {
        copyValue(source, destination);
    }
    
    /*
    protected void migrateChildren(HierarchicalStreamReader source, HierarchicalStreamWriter destination)
            throws MigrationException {
        copyChildren(source, destination);
    }
    */
    
    /*
    protected void migrateChild(HierarchicalStreamReader source, HierarchicalStreamWriter destination)
            throws MigrationException {
        copyChild(source, destination);
    }
    */
    
    private static class WorkspaceTypeAdapter implements WorkspaceType {
        
        TypeMeta type;

        public WorkspaceTypeAdapter(TypeMeta type) {
            this.type = type;
        }

        @Override
        public UUID getUUID() {
            return type.getUUID();
        }

        @Override
        public boolean isSystem() {
            return false;
        }

        @Override
        public boolean isWorkspace() {
            return true;
        }

        @Override
        public boolean isArray() {
            throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
        }

        @Override
        public boolean isEnum() {
            return type.isEnum();
        }

        @Override
        public boolean isInterface() {
            return type.isInterface();
        }

        @Override
        public boolean isClass() {
            return type.isClass();
        }

        @Override
        public String getName() {
            return type.getType();
        }
        
    }
    
}
