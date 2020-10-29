package cz.caver.workspace.impl.meta;

import javax.xml.bind.annotation.XmlAttribute;
import javax.xml.bind.annotation.XmlType;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@XmlType(propOrder = { "alias", "type" })
public class FieldMeta {
    
    @XmlAttribute(name = "alias")
    private String alias;
    
    @XmlAttribute(name = "type")
    private String type;
    
    public FieldMeta() {
        // For JAXB
    }

    public FieldMeta(String alias, Class<?> type) {
        this.alias = alias;
        this.type = type.getName();
    }
    
    public FieldMeta(String alias, String type) {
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
