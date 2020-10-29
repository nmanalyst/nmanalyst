package cz.caver.workspace.xml;

import java.util.UUID;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlType;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface TypeMigrationNode {
    
    @XmlType(propOrder = { "typeUUID", "alias", "type", "index" })
    public class FieldAddedNode implements TypeMigrationNode {
        
        @XmlElement(name = "type-uuid")
        private UUID typeUUID;
        
        @XmlElement(name = "alias")
        private String alias;

        @XmlElement(name = "type")
        private String type;
        
        @XmlElement(name = "index")
        private int index;

        public FieldAddedNode() {
            // For JAXB
        }
        
        public FieldAddedNode(UUID typeUUID, String alias, String type, int index) {
            this.typeUUID = typeUUID;
            this.alias = alias;
            this.type = type;
            this.index = index;
        }

        public UUID getTypeUUID() {
            return typeUUID;
        }

        public String getAlias() {
            return alias;
        }

        public String getType() {
            return type;
        }

        public int getIndex() {
            return index;
        }
        
    }
    
    @XmlType(propOrder = { "typeUUID", "alias", "type" })
    public class FieldTypeChangedNode implements TypeMigrationNode {
        
        @XmlElement(name = "type-uuid")
        private UUID typeUUID;
        
        @XmlElement(name = "alias")
        private String alias;

        @XmlElement(name = "type")
        private String type;

        public FieldTypeChangedNode() {
            // For JAXB
        }
        
        public FieldTypeChangedNode(UUID typeUUID, String alias, String type) {
            this.typeUUID = typeUUID;
            this.alias = alias;
            this.type = type;
        }

        public UUID getTypeUUID() {
            return typeUUID;
        }

        public String getAlias() {
            return alias;
        }

        public String getType() {
            return type;
        }
        
    }
    
    /*
     * Not used. see cz.caver.workspace.example.FieldOrder
     */
//    @XmlType(propOrder = { "typeUUID", "fieldOrder" })
//    public class FieldOrderChangedNode implements TypeMigrationNode {
//        
//        @XmlElement(name = "type-uuid")
//        private UUID typeUUID;
//        
//        @XmlElement(name = "field")
//        @XmlElementWrapper(name = "field-order")
//        private String[] fieldOrder;
//
//        public FieldOrderChangedNode() {
//            // For JAXB
//        }
//        
//        public FieldOrderChangedNode(UUID typeUUID, String[] fieldOrder) {
//            this.typeUUID = typeUUID;
//            this.fieldOrder = fieldOrder;
//        }
//
//        public UUID getTypeUUID() {
//            return typeUUID;
//        }
//
//        public String[] getFieldOrder() {
//            return fieldOrder;
//        }
//        
//    }
    
}
