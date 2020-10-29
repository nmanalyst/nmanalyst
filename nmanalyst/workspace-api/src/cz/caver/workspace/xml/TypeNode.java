package cz.caver.workspace.xml;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlElementWrapper;
import javax.xml.bind.annotation.XmlType;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@XmlType(propOrder = { "uuid", "alias", "type", "fieldOrder" })
public class TypeNode {
    
    @XmlElement(name = "uuid")
    private UUID uuid;
    
    @XmlElement(name = "alias")
    private String alias;
    
    @XmlElement(name = "type")
    private String type;
    
    @XmlElement(name = "field")
    @XmlElementWrapper(name = "field-order")
    private List<String> fieldOrder;
    
    public TypeNode() {
        // For JAXB
    }
    
    public TypeNode(UUID uuid, String alias, String type, String[] fieldOrder) {
        this.uuid = uuid;
        this.alias = alias;
        this.type = type;
        this.fieldOrder = Arrays.asList(fieldOrder);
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

    public List<String> getFieldOrder() {
        return fieldOrder;
    }
    
}
