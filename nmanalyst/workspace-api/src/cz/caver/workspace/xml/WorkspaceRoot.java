package cz.caver.workspace.xml;

import java.util.Calendar;
import java.util.List;
import java.util.Set;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlElementWrapper;
import javax.xml.bind.annotation.XmlRootElement;
import javax.xml.bind.annotation.XmlType;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@XmlRootElement(name = "workspace")
@XmlType(propOrder = { "timestamp", "types", "deadTypes", "migrations", "members" })
public class WorkspaceRoot {
    
    @XmlElement(name = "timestamp")
    private Calendar timestamp;
    
    @XmlElement(name = "type")
    @XmlElementWrapper(name = "types")
    private Set<TypeNode> types;

    @XmlElement(name = "dead-type")
    @XmlElementWrapper(name = "dead-types")
    private Set<DeadTypeNode> deadTypes;
    
    @XmlElement(name = "migration")
    @XmlElementWrapper(name = "migrations")
    private List<MigrationNode> migrations;
    
    @XmlElement(name = "member")
    @XmlElementWrapper(name = "members")
    private Set<MemberNode> members;
    
    public WorkspaceRoot() {
        // For JAXB
    }
    
    public WorkspaceRoot(Calendar timestamp, Set<TypeNode> types, Set<DeadTypeNode> deadTypes,
            List<MigrationNode> migrations, Set<MemberNode> members) {
        this.timestamp = timestamp;
        this.types = types;
        this.deadTypes = deadTypes;
        this.migrations = migrations;
        this.members = members;
    }

    public Calendar getTimestamp() {
        return timestamp;
    }
    
    public Set<TypeNode> getTypes() {
        return types;
    }

    public Set<DeadTypeNode> getDeadTypes() {
        return deadTypes;
    }
    
    public List<MigrationNode> getMigrations() {
        return migrations;
    }
    
    public Set<MemberNode> getMembers() {
        return members;
    }
    
}
