package cz.caver.workspace.impl.dependency;

import cz.caver.workspace.impl.MemberInfo;
import java.util.Collection;
import java.util.Collections;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class CircularDependencyException extends Exception {

    private Collection<MemberInfo> members;
    
    /**
     * Creates a new instance of
     * <code>CircularDependencyException</code> without detail message.
     */
    public CircularDependencyException(Collection<MemberInfo> members) {
        super(getMessage(members));
        this.members = members;
    }

    public Collection<MemberInfo> getMembers() {
        return Collections.unmodifiableCollection(members);
    }
    
    private static String getMessage(Collection<MemberInfo> members) {
        StringBuilder sb = new StringBuilder();
        sb.append("There was one or more circular dependency detected: ");
        for (MemberInfo member : members) {
            sb.append(member.getType());
            sb.append(", ");
        }
        int length = sb.length();
        sb.delete(length - 2, length);
        return sb.toString();
    }
    
}
