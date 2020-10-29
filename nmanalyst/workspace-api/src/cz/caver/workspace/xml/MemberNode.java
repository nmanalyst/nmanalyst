package cz.caver.workspace.xml;

import cz.caver.workspace.Priority;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlElementWrapper;
import javax.xml.bind.annotation.XmlType;

/**
 * TODO JavaDoc
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@XmlType(propOrder = { "uuid", "type", "topComponentId", "priority", "dependencies" })
public class MemberNode {
    
    @XmlElement(name = "uuid")
    private UUID uuid;
    
    @XmlElement(name = "type")
    private String type;

    @XmlElement(name = "top-component-id")
    private String topComponentId;
    
    @XmlElement(name = "priority")
    private Priority priority;
    
    @XmlElement(name = "dependency")
    @XmlElementWrapper(name = "dependencies")
    private Set<String> dependencies;
    
    public MemberNode() {
        // For JAXB
    }

    public MemberNode(UUID uuid, String type, Priority priority, String[] dependencies) {
        this.uuid = uuid;
        this.type = type;
        this.priority = priority;
        this.dependencies = new HashSet<>(Arrays.asList(dependencies));
    }

    public UUID getUUID() {
        return uuid;
    }
    
    public String getType() {
        return type;
    }

    public String getTopComponentId() {
        return topComponentId;
    }

    public void setTopComponentId(String topComponentId) {
        this.topComponentId = topComponentId;
    }

    public Priority getPriority() {
        return priority;
    }
    
    public Set<String> getDependencies() {
        return dependencies;
    }
    
}
