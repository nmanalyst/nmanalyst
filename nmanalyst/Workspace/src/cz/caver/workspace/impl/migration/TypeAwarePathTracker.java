package cz.caver.workspace.impl.migration;

import com.caversoft.log.Log;
import com.thoughtworks.xstream.io.path.PathTracker;
import com.thoughtworks.xstream.mapper.Mapper;
import cz.caver.workspace.WorkspaceUtils;
import cz.caver.workspace.impl.meta.FieldMeta;
import cz.caver.workspace.impl.meta.TypeMeta;
import cz.caver.workspace.migration.SystemType;
import cz.caver.workspace.migration.Type;
import cz.caver.workspace.migration.WorkspaceType;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.UUID;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class TypeAwarePathTracker extends PathTracker {
    
    private Log log = new Log(TypeAwarePathTracker.class);
    
    private static final String ARRAYS_ARRAYLIST_CLASS = "java.util.Arrays$ArrayList";
    
    private static final Map<String, Class<?>> COLOR_FIELD_TYPES;
    
    // Support for type inference of registered types
    private Map<String, TypeMeta> typesByAlias = new HashMap<>();
    private Map<String, TypeMeta> typesByName = new HashMap<>();
    // Support for workspace array and interface types
    private Map<String, WorkspaceTypeImpl> workspaceArrayTypes = new HashMap<>();
    private Map<TypeMeta, Set<TypeMeta>> implementations = new IdentityHashMap<>();
    // Support for type inference of system types (reflection cache)
    private Map<String, SystemTypeImpl> systemTypes = new HashMap<>();
    // Stack reflecting XML hierarchy
    private Type rootType;
    private Deque<NodeInfo> nodeStack = new ArrayDeque<>();
    private Deque<Integer> indiciesInParent = new ArrayDeque<>();
    private int childIndex = 0;
    
    private Mapper mapper;

    static {
        Map<String, Class<?>> colorFieldTypes = new HashMap<>();
        colorFieldTypes.put("red", Integer.class);
        colorFieldTypes.put("green", Integer.class);
        colorFieldTypes.put("blue", Integer.class);
        colorFieldTypes.put("alpha", Integer.class);
        COLOR_FIELD_TYPES = Collections.unmodifiableMap(colorFieldTypes);
    }
    
    public TypeAwarePathTracker(String rootNodeName, Set<TypeMeta> types, Mapper mapper) {
        this(types, mapper);
        // Resolve and set root type
        this.rootType = getTypeByNode(rootNodeName);
    }
    
    public TypeAwarePathTracker(Type rootType, Set<TypeMeta> types, Mapper mapper) {
        this(types, mapper);
        // Set root type
        this.rootType = rootType;
    }
    
    private TypeAwarePathTracker(Set<TypeMeta> types, Mapper mapper) {
        this.mapper = mapper;
        // Map types by name and type
        for (TypeMeta type : types) {
            typesByAlias.put(type.getAlias(), type);
            typesByName.put(type.getType(), type);
            // Resolve implementations of interfaces
            for (TypeMeta iface : type.getInterfaces()) {
                Set<TypeMeta> implTypes = implementations.get(iface);
                if (implTypes == null) {
                    implTypes = new HashSet<>();
                    implementations.put(iface, implTypes);
                }
                implTypes.add(type);
            }
        }
        // Resolve array types
        for (TypeMeta type : types) {
            for (FieldMeta field : type.getFields()) {
                WorkspaceTypeImpl arrayType = parseWorkspaceArrayType(field.getType());
                if (arrayType != null) {
                    workspaceArrayTypes.put(field.getType(), arrayType);
                }
            }
        }
    }
    
    @Override
    public void pushElement(String name) {
        throw new UnsupportedOperationException();
    }
    
    public void pushElement(String name, String classAttribute) {
        super.pushElement(name);
        indiciesInParent.push(childIndex);
        childIndex = 0;
        if (nodeStack.isEmpty()) {
            nodeStack.push(new NodeInfo(rootType, NodeKind.ROOT));
        } else {
            // Resolve child type and push it to stack
            Type parentType = nodeStack.peek().type;
            if (parentType.isWorkspace()) {
                // Parent is workspace type
                NodeInfo nodeInfo = resolve((WorkspaceTypeImpl) parentType, name, classAttribute);
                nodeStack.push(nodeInfo);
            } else {
                // Parent is system type
                NodeInfo nodeInfo = resolve((SystemTypeImpl) parentType, name, classAttribute);
                nodeStack.push(nodeInfo);
            }
        }
    }

    @Override
    public void popElement() {
        super.popElement();
        childIndex = indiciesInParent.pop();
        childIndex++;
        nodeStack.pop();
    }
    
    public int getChildIndex() {
        return childIndex;
    }
    
    public int getIndexInParent() {
        return indiciesInParent.peek();
    }
    
    public Type getNodeType() {
        return nodeStack.peek().type;
    }
    
    public NodeKind getNodeKind() {
        return nodeStack.peek().kind;
    }
    
    private NodeInfo resolve(WorkspaceTypeImpl parentType, String childNodeName, String implTypeName) {
        if (parentType.isArray()) {
            return new NodeInfo(parentType.getComponentType(), NodeKind.ARRAY_ITEM);
        } else {
            // Parent can't be interface nor enum, must be class
            Type fieldType = parentType.getFieldType(childNodeName);
            if (fieldType.isWorkspace()) {
                // Field type is workspace type
                WorkspaceTypeImpl workspaceFieldType = (WorkspaceTypeImpl) fieldType;
                if (workspaceFieldType.isInterface()) {
                    // Resolve implementation
                    workspaceFieldType = new WorkspaceTypeImpl(typesByName.get(implTypeName));
                }
                return new NodeInfo(workspaceFieldType, NodeKind.FIELD);
            } else {
                // Field type is system type
                SystemTypeImpl systemFieldType = (SystemTypeImpl) fieldType;
                if (systemFieldType.isInterface()) {
                    // Resolve implementation
                    if (implTypeName != null) {
                        systemFieldType = getSystemType(implTypeName);
                    }
                }
                return new NodeInfo(systemFieldType, NodeKind.FIELD);
            }
        }
    }
    
    private NodeInfo resolve(SystemTypeImpl parentType, String childNodeName, String implTypeName) {
        if (parentType.equals(ARRAYS_ARRAYLIST_CLASS)) {
            // Arrays.asList() results in <field><a><item/><item/><a/><field/>
            // TODO handle also workspace types!!!
            return new NodeInfo(getSystemType(implTypeName), NodeKind.FIELD);
        } else if (parentType.equals(SortedMap.class) || parentType.equals(SortedSet.class)) {
            // Contains type of comparator in <comparator>
            if (childNodeName.equals("comparator")) {
                return new NodeInfo(getType(implTypeName), NodeKind.COMPARATOR);
            } else {
                // Handle as other collection (Set, List)
                return new NodeInfo(getTypeByNode(childNodeName), NodeKind.MAP_ENTRY);
            }
        } else if (parentType.equals(Map.Entry.class)) {
            // Map entry
            if (getIndexInParent() == 0) {
                return new NodeInfo(getTypeByNode(childNodeName), NodeKind.MAP_KEY);
            } else {
                return new NodeInfo(getTypeByNode(childNodeName), NodeKind.MAP_VALUE);
            }
        } else if (parentType.isImplementationOf(Collection.class)) {
            // Collection items or map entries
            return new NodeInfo(getTypeByNode(childNodeName), NodeKind.COLLECTION_ITEM);
        } else if (parentType.isArray()) {
            return new NodeInfo(parentType.getComponentType(), NodeKind.ARRAY_ITEM);
        } else if (parentType.isInterface()) {
            // Resolve implementation
            Type fieldType;
            if (implTypeName != null) {
                // TODO handle workspace types also!!!
                fieldType = getSystemType(implTypeName);
            } else {
                fieldType = getTypeByNode(childNodeName);
            }
            return new NodeInfo(fieldType, NodeKind.FIELD);
        } else {
            // Field type is system type
            String fieldTypeName = parentType.fieldTypes.get(childNodeName).getName();
            SystemTypeImpl fieldType = getSystemType(fieldTypeName);
            if (fieldType.isInterface()) {
                // Resolve implementation
                fieldType = getSystemType(fieldTypeName);
            }
            return new NodeInfo(fieldType, NodeKind.FIELD);
        }
    }
    
    private WorkspaceTypeImpl parseWorkspaceArrayType(String type) {
        int dimension = 0;
        while (type.charAt(dimension) == '[') {
            dimension++;
        }
        if (dimension > 0) {
            // Check L char at begining of class name
            if (type.length() > (dimension + 1) && type.charAt(dimension) == 'L') {
                // Class name is preceded by 'L' character and followed by ';'
                String className = type.substring(dimension + 1, type.length() - 1);
                TypeMeta componentType = typesByName.get(className);
                if (componentType != null) {
                    return new WorkspaceTypeImpl(componentType, dimension);
                }
            }
        }
        // Type is not workspace array type
        return null;
    }
    
    private Type getType(String typeName) {
        TypeMeta type = typesByName.get(typeName);
        if (type != null) {
            // Item type is workspace type
            return new WorkspaceTypeImpl(type);
        } else {
            // Field type is system type
            return getSystemType(typeName);
        }
    }
    
    private Type getTypeByNode(String childNodeName) {
        TypeMeta type = typesByAlias.get(childNodeName);
        if (type != null) {
            // Item type is workspace type
            return new WorkspaceTypeImpl(type);
        } else {
            // Field type is system type
            return getSystemType(childNodeName);
        }
    }
    
    private SystemTypeImpl getSystemType(String typeName) {
        SystemTypeImpl type = systemTypes.get(typeName);
        if (type == null) {
            log.debug("Creating SystemTypeImpl for type " + typeName);
            type = new SystemTypeImpl(mapper.realClass(typeName));
            systemTypes.put(typeName, type);
        }
        return type;
    }
    
    public enum NodeKind {
        
        ROOT,
        ARRAY_ITEM,
        COLLECTION_ITEM,
        MAP_ENTRY,
        MAP_KEY,
        MAP_VALUE,
        COMPARATOR,
        FIELD
        
    }
    
    private static class NodeInfo {
        
        private Type type;
        private NodeKind kind;

        public NodeInfo(Type type, NodeKind kind) {
            this.type = type;
            this.kind = kind;
        }

        public Type getType() {
            return type;
        }

        public NodeKind getKind() {
            return kind;
        }
        
    }
    
    private class SystemTypeImpl implements SystemType {

        protected Class<?> type;
        protected Map<String, Class<?>> fieldTypes;
        
        public SystemTypeImpl(Class<?> type) {
            this.type = type;
            if (type.equals(java.awt.Color.class)) {
                fieldTypes = COLOR_FIELD_TYPES;
            } else {
                fieldTypes = WorkspaceUtils.getSerializableFieldsByName(type);
            }
        }

        public SystemType getComponentType() {
            String componentTypeName = type.getComponentType().getName();
            SystemTypeImpl componentType = systemTypes.get(componentTypeName);
            if (componentType == null) {
                componentType = new SystemTypeImpl(type.getComponentType());
                systemTypes.put(componentTypeName, componentType);
            }
            return componentType;
        }
        
        @Override
        public Class<?> getType() {
            return type;
        }
        
        @Override
        public boolean isSystem() {
            return true;
        }
        
        @Override
        public boolean isWorkspace() {
            return false;
        }
        
        @Override
        public boolean isArray() {
            return type.isArray();
        }
        
        @Override
        public boolean isClass() {
            return type.isInstance(Object.class);
        }

        @Override
        public boolean isEnum() {
            return type.isEnum();
        }
        
        @Override
        public boolean isInterface() {
            return type.isInterface();
        }
        
        public boolean isImplementationOf(Class<?> type) {
            return type.isAssignableFrom(this.type);
        }
        
        @Override
        public boolean isColor() {
            return type.equals(java.awt.Color.class);
        }
        
        public boolean equals(String other) {
            return type.getName().equals(other);
        }
        
        public boolean equals(Class<?> other) {
            return type.equals(other);
        }
        
        @Override
        public String getName() {
            return type.getName();
        }
        
        @Override
        public String toString() {
            return type.getName();
        }
        
    }
    
    private class WorkspaceTypeImpl implements WorkspaceType {
        
        protected TypeMeta type;
        protected Map<String, String> fieldTypes = new HashMap<>();
        protected int dimension = 0;
        
        public WorkspaceTypeImpl(TypeMeta type) {
            this(type, 0);
        }
        
        public WorkspaceTypeImpl(TypeMeta type, int dimension) {
            this.type = type;
            this.dimension = dimension;
            if (dimension == 0) {
                for (FieldMeta field : type.getFields()) {
                    fieldTypes.put(field.getAlias(), field.getType());
                }
            }
        }
        
        @Override
        public UUID getUUID() {
            return type.getUUID();
        }
        
        public WorkspaceType getComponentType() {
            if (dimension > 1) {
                return new WorkspaceTypeImpl(type, dimension - 1);
            } else {
                return null;
            }
        }
        
        public Type getFieldType(String name) {
            String fieldTypeName = fieldTypes.get(name);
            Type fieldType = workspaceArrayTypes.get(fieldTypeName);
            if (fieldType == null) {
                TypeMeta workspaceType = typesByName.get(fieldTypeName);
                if (workspaceType != null) {
                    fieldType = new WorkspaceTypeImpl(workspaceType);
                } else {
                    fieldType = getSystemType(fieldTypeName);
                }
            }
            return fieldType;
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
            return dimension > 0;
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
        
        @Override
        public String toString() {
            return type.getType();
        }
        
    }
    
}
