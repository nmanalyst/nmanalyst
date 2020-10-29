package cz.caver.workspace.impl;

import cz.caver.workspace.annotation.WorkspaceMigration;
import cz.caver.workspace.impl.meta.FieldMeta;
import cz.caver.workspace.impl.meta.TypeKind;
import cz.caver.workspace.impl.meta.TypeMeta;
import cz.caver.workspace.xml.FieldNode;
import cz.caver.workspace.xml.SchemaMigrationNode;
import cz.caver.workspace.xml.TypeMigrationNode;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Date;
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
public class MigrationInfo {
    
    private Date timestamp;
    private Method method;
    private UUID typeUUID;
    private Set<Migration> migrations;

    public MigrationInfo(Date timestamp, Method method, UUID typeUUID, Set<Migration> migrations) {
        this.timestamp = timestamp;
        this.method = method;
        this.typeUUID = typeUUID;
        this.migrations = migrations;
    }

    public Date getTimestamp() {
        return timestamp;
    }
    
    public Method getMethod() {
        return method;
    }

    public UUID getTypeUUID() {
        return typeUUID;
    }

    public Set<Migration> getMigrations() {
        return migrations;
    }
    
    public Set<TypeMeta> migrateTypes(Set<TypeMeta> types) {
        for (MigrationInfo.Migration migration : migrations) {
            types = migration.migrateTypes(types);
        }
        return types;
    }
    
    public static abstract class Migration {
        
        protected UUID typeUUID;

        private Migration(UUID typeUUID) {
            this.typeUUID = typeUUID;
        }
        
        public UUID getTypeUUID() {
            return typeUUID;
        }
        
        public abstract Set<TypeMeta> migrateTypes(Set<TypeMeta> types);
        
    }
    
    public static class TypeAdded extends Migration {
        
        private String alias;
        private String type;
        private Map<String, String> fields;

        public TypeAdded(SchemaMigrationNode.TypeAddedNode node) {
            super(node.getUUID());
            alias = node.getAlias();
            type = node.getType();
            fields = new HashMap<>();
            for (FieldNode field : node.getFields()) {
                fields.put(field.getAlias(), field.getType());
            }
        }

        public String getAlias() {
            return alias;
        }
        
        public String getType() {
            return type;
        }
        
        public Map<String, String> getFields() {
            return fields;
        }

        @Override
        public Set<TypeMeta> migrateTypes(Set<TypeMeta> types) {
            Set<TypeMeta> migrated = new HashSet<>(types);
            List<FieldMeta> addedFields = new ArrayList<>();
            for (Map.Entry<String, String> field : fields.entrySet()) {
                addedFields.add(new FieldMeta(field.getKey(), field.getValue()));
            }
            // FIXME: add TypeKind!!!
            migrated.add(new TypeMeta(typeUUID, alias, TypeKind.CLASS, type, addedFields));
            return migrated;
        }
        
    }
    
    public static class TypeNameChanged extends Migration {
        
        private String name;
        
        public TypeNameChanged(SchemaMigrationNode.TypeNameChangedNode node) {
            super(node.getUUID());
            name = node.getType();
        }

        @Override
        public Set<TypeMeta> migrateTypes(Set<TypeMeta> types) {
            Set<TypeMeta> migrated = new HashSet<>(types.size());
            for (TypeMeta type : types) {
                if (typeUUID.equals(type.getUUID())) {
                    migrated.add(new TypeMeta(typeUUID, name, type.getKind(), name, type.getFields()));
                } else {
                    migrated.add(type);
                }
            }
            return migrated;
        }
        
    }
    
    public static class FieldAdded extends Migration {
        
        private int index;
        private String alias;
        private String type;

        public FieldAdded(TypeMigrationNode.FieldAddedNode node) {
            super(node.getTypeUUID());
            index = node.getIndex();
            alias = node.getAlias();
            type = node.getType();
        }

        public String getAlias() {
            return alias;
        }

        public String getType() {
            return type;
        }

        @Override
        public Set<TypeMeta> migrateTypes(Set<TypeMeta> types) {
            Set<TypeMeta> migrated = new HashSet<>(types.size());
            for (TypeMeta type : types) {
                if (typeUUID.equals(type.getUUID())) {
                    List<FieldMeta> migratedFields = new ArrayList<>(type.getFields());
                    if (index == WorkspaceMigration.TypeMigration.FIELD_INDEX_LAST) {
                        index = migratedFields.size();
                    }
                    migratedFields.add(index, new FieldMeta(alias, this.type));
                    migrated.add(new TypeMeta(typeUUID, type.getAlias(), type.getKind(),
                            type.getType(), migratedFields));
                } else {
                    migrated.add(type);
                }
            }
            return migrated;
        }
        
    }
    
    public static class FieldTypeChanged extends Migration {
        
        private String alias;
        private String type;

        public FieldTypeChanged(TypeMigrationNode.FieldTypeChangedNode node) {
            super(node.getTypeUUID());
            alias = node.getAlias();
            type = node.getType();
        }

        public String getAlias() {
            return alias;
        }

        public String getType() {
            return type;
        }

        @Override
        public Set<TypeMeta> migrateTypes(Set<TypeMeta> types) {
            Set<TypeMeta> migrated = new HashSet<>(types.size());
            for (TypeMeta type : types) {
                if (typeUUID.equals(type.getUUID())) {
                    List<FieldMeta> migratedFields = new ArrayList<>(type.getFields().size());
                    for (FieldMeta field : type.getFields()) {
                        if (alias.equals(field.getAlias())) {
                            migratedFields.add(new FieldMeta(alias, this.type));
                        } else {
                            migratedFields.add(field);
                        }
                    }
                    migrated.add(new TypeMeta(typeUUID, type.getAlias(), type.getKind(),
                            type.getType(), migratedFields));
                } else {
                    migrated.add(type);
                }
            }
            return migrated;
        }
        
    }
    
    /*
     * Not used. see cz.caver.workspace.example.FieldOrder
     */
//    public static class FieldOrderChanged extends Migration {
//        
//        private String[] fieldOrder;
//
//        public FieldOrderChanged(TypeMigrationNode.FieldOrderChangedNode node) {
//            super(node.getTypeUUID());
//            this.fieldOrder = node.getFieldOrder();
//        }
//
//        public String[] getFieldOrder() {
//            return fieldOrder;
//        }
//
//        @Override
//        public Set<TypeMeta> migrateTypes(Set<TypeMeta> types) {
//            Set<TypeMeta> migrated = new HashSet<>(types.size());
//            for (TypeMeta type : types) {
//                if (typeUUID.equals(type.getUUID())) {
//                    Map<String, FieldMeta> fields = new HashMap<>();
//                    for (FieldMeta field : type.getFields()) {
//                        fields.put(field.getAlias(), field);
//                    }
//                    List<FieldMeta> migratedFields = /*new ArrayList<>(*/type.getFields()/*)*/;
//                    migratedFields.clear();
//                    for (String alias : fieldOrder) {
//                        migratedFields.add(fields.get(alias));
//                    }
//                    migrated.add(type);
//                } else {
//                    migrated.add(type);
//                }
//            }
//            return migrated;
//        }
//        
//    }
    
}
