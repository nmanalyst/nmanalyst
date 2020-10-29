package cz.caver.workspace.impl.meta;

import java.util.Calendar;
import java.util.Date;
import java.util.Set;
import javax.xml.bind.annotation.XmlAttribute;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlElementWrapper;
import javax.xml.bind.annotation.XmlRootElement;
import javax.xml.bind.annotation.XmlType;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@XmlRootElement(name = "workspace-metadata")
@XmlType(propOrder = { "timestamp", "types" })
public class WorkspaceMeta {
    
    @XmlAttribute(name = "timestamp")
    private Calendar timestamp;
    
    @XmlElement(name = "type")
    @XmlElementWrapper(name = "types")
    private Set<TypeMeta> types;
    
    public WorkspaceMeta() {
    }
    
    public WorkspaceMeta(Date timestamp, Set<TypeMeta> types) {
        this.timestamp = Calendar.getInstance();
        this.timestamp.setTime(timestamp);
        this.types = types;
    }
    
    public Calendar getTimestamp() {
        return timestamp;
    }

    public Set<TypeMeta> getTypes() {
        return types;
    }
    
}
