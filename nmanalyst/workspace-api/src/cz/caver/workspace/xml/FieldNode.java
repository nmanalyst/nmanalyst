package cz.caver.workspace.xml;

import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlType;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@XmlType(propOrder = { "alias", "type" })
public class FieldNode {
    
    @XmlElement(name = "alias")
    private String alias;
    
    @XmlElement(name = "type")
    private String type;

    public FieldNode() {
        // For JAXB
    }
    
    public FieldNode(String alias, String type) {
        this.alias = alias;
        this.type = type;
    }

    public String getAlias() {
        return alias;
    }

    public String getType() {
        return type;
    }
    
}
