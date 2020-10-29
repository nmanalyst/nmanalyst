package cz.caver.renderer.effect.xml;

import java.util.Collections;
import java.util.Set;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlRootElement;
import javax.xml.bind.annotation.XmlType;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@XmlRootElement(name = "effect")
@XmlType(propOrder = { "techniques" })
public class EffectRoot {
    
    @XmlElement(name = "technique")
    private Set<TechniqueNode> techniques;

    public Set<TechniqueNode> getTechniques() {
        return Collections.unmodifiableSet(techniques);
    }
    
}