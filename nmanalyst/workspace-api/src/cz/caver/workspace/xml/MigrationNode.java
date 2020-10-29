package cz.caver.workspace.xml;

import cz.caver.workspace.xml.SchemaMigrationNode.TypeAddedNode;
import cz.caver.workspace.xml.SchemaMigrationNode.TypeNameChangedNode;
import cz.caver.workspace.xml.TypeMigrationNode.FieldAddedNode;
import cz.caver.workspace.xml.TypeMigrationNode.FieldTypeChangedNode;
import java.util.Calendar;
import java.util.Set;
import java.util.UUID;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlElementWrapper;
import javax.xml.bind.annotation.XmlElements;
import javax.xml.bind.annotation.XmlType;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@XmlType(propOrder = { "timestamp", "type", "method", "typeUUID", "schemaMigrations", "typeMigrations" })
public class MigrationNode {
    
    @XmlElement(name = "timestamp")
    private Calendar timestamp;
    
    @XmlElement(name = "type")
    private String type;
    
    @XmlElement(name = "method")
    private String method;
    
    @XmlElement(name = "type-uuid")
    private UUID typeUUID;
    
    @XmlElements({
        @XmlElement(name = "type-added", type = TypeAddedNode.class),
        @XmlElement(name = "type-name-changed", type = TypeNameChangedNode.class)
    })
    @XmlElementWrapper(name = "schema-migrations")
    private Set<SchemaMigrationNode> schemaMigrations;
    
    @XmlElements({
        @XmlElement(name = "field-added", type = FieldAddedNode.class),
        @XmlElement(name = "field-type-changed", type = FieldTypeChangedNode.class)
//        // Not used. See cz.caver.workspace.example.FieldOrder
//        @XmlElement(name = "field-order-changed", type = FieldOrderChangedNode.class)
    })
    @XmlElementWrapper(name = "type-migrations")
    private Set<TypeMigrationNode> typeMigrations;
    
    public MigrationNode() {
        // For JAXB
    }
    
    public MigrationNode(Calendar timestamp, String type, String method, UUID typeUUID,
            Set<SchemaMigrationNode> schemaMigrations, Set<TypeMigrationNode> typeMigrations) {
        this.timestamp = timestamp;
        this.type = type;
        this.method = method;
        this.typeUUID = typeUUID;
        this.schemaMigrations = schemaMigrations;
        this.typeMigrations = typeMigrations;
    }

    public Calendar getTimestamp() {
        return timestamp;
    }
    
    public String getType() {
        return type;
    }
    
    public String getMethod() {
        return method;
    }
    
    public UUID getTypeUUID() {
        return typeUUID;
    }

    public Set<SchemaMigrationNode> getSchemaMigrations() {
        return schemaMigrations;
    }

    public Set<TypeMigrationNode> getTypeMigrations() {
        return typeMigrations;
    }
    
}
