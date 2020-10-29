package cz.caver.renderer.effect.xml;

import java.util.List;
import javax.xml.bind.annotation.XmlAttribute;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlType;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@XmlType(propOrder = { "name", "isDefault", "passes" })
public class TechniqueNode {
    
    @XmlAttribute(name = "name", required = true)
    private String name;
    
    @XmlAttribute(name = "default")
    private boolean isDefault;
    
    @XmlElement(name = "pass")
    private List<PassNode> passes;

    public String getName() {
        return name;
    }

    public boolean isDefault() {
        return isDefault;
    }

    public List<PassNode> getPasses() {
        return passes;
    }
    
}