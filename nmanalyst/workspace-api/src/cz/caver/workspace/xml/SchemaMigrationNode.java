package cz.caver.workspace.xml;

import java.util.List;
import java.util.UUID;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlElementWrapper;
import javax.xml.bind.annotation.XmlType;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface SchemaMigrationNode {
    
    @XmlType(propOrder = { "uuid", "alias", "type", "fields" })
    public class TypeAddedNode implements SchemaMigrationNode {

        @XmlElement(name = "uuid")
        private UUID uuid;

        @XmlElement(name = "alias")
        private String alias;
        
        @XmlElement(name = "type")
        private String type;
        
        @XmlElement(name = "field")
        @XmlElementWrapper(name = "fields")
        private List<FieldNode> fields;

        public TypeAddedNode() {
            // For JAXB
        }

        public TypeAddedNode(UUID uuid, List<FieldNode> fields) {
            this.uuid = uuid;
            this.fields = fields;
        }

        public UUID getUUID() {
            return uuid;
        }

        public String getAlias() {
            return alias;
        }

        public String getType() {
            return type;
        }

        public List<FieldNode> getFields() {
            return fields;
        }

    }
    
    @XmlType(propOrder = { "uuid", "type" })
    public class TypeNameChangedNode implements SchemaMigrationNode {

        @XmlElement(name = "uuid")
        private UUID uuid;
        
        @XmlElement(name = "type")
        private String type;

        public TypeNameChangedNode() {
            // For JAXB
        }
        
        public TypeNameChangedNode(UUID uuid, String type) {
            this.uuid = uuid;
            this.type = type;
        }
        
        public UUID getUUID() {
            return uuid;
        }

        public String getType() {
            return type;
        }
        
    }
    
}
