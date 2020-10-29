package cz.caver.workspace.impl.meta;

import java.util.Set;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlElementWrapper;
import javax.xml.bind.annotation.XmlRootElement;

/**
 * TODO JavaDoc
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@XmlRootElement(name = "members-metadata")
public class MembersMeta {
    
    @XmlElement(name = "member")
    @XmlElementWrapper(name = "members")
    private Set<MemberMeta> members;

    public MembersMeta() {
        // for JAXB
    }

    public MembersMeta(Set<MemberMeta> members) {
        this.members = members;
    }

    public Set<MemberMeta> getMembers() {
        return members;
    }
    
}
