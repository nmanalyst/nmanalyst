package cz.caver.workspace.xml;

import java.util.UUID;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlType;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@XmlType(propOrder = { "uuid" })
public class DeadTypeNode {
    
    @XmlElement(name = "uuid")
    private UUID uuid;

    public DeadTypeNode() {
        // For JAXB
    }

    public DeadTypeNode(UUID uuid) {
        this.uuid = uuid;
    }
        
    public UUID getUUID() {
        return uuid;
    }
    
}
