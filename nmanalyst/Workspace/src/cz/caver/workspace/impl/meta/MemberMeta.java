package cz.caver.workspace.impl.meta;

import cz.caver.workspace.impl.MemberInfo;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlType;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@XmlType(name = "member", propOrder = { "uuid", "type" })
public class MemberMeta {
    
    @XmlElement(name = "uuid")
    private String uuid;
    
    @XmlElement(name = "type")
    private String type;

    public MemberMeta() {
        // For JAXB
    }
    
    public MemberMeta(String uuid, String type) {
        this.uuid = uuid;
        this.type = type;
    }

    public MemberMeta(MemberInfo member) {
        this(member.getUUID().toString(), member.getTypeName());
    }
    
    public String getUUID() {
        return uuid;
    }

    public String getType() {
        return type;
    }
    
}
