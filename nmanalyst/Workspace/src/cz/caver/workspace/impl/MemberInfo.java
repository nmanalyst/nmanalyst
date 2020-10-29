package cz.caver.workspace.impl;

import cz.caver.workspace.Priority;
import cz.caver.workspace.WorkspaceDataListener;
import cz.caver.workspace.WorkspaceListener;
import cz.caver.workspace.WorkspaceStateListener;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class MemberInfo {
    
    private UUID uuid;
    private Class<?> type;
    private Priority priority;
    private Set<MemberInfo> dependencies = new HashSet<>();
    
    private WorkspaceListener workspaceListener;
    private WorkspaceDataListener workspaceDataListener;
    private WorkspaceStateListener workspaceStateListener;
    
    public MemberInfo(UUID uuid, Object member, Priority priority) {
        this.uuid = uuid;
        this.type = member.getClass();
        this.priority = priority;
        if (member instanceof WorkspaceListener) {
            workspaceListener = (WorkspaceListener) member;
        }
        if (member instanceof WorkspaceDataListener) {
            workspaceDataListener = (WorkspaceDataListener) member;
        }
        if (member instanceof WorkspaceStateListener) {
            workspaceStateListener = (WorkspaceStateListener) member;
        }
    }

    public UUID getUUID() {
        return uuid;
    }
    
    public Class<?> getType() {
        return type;
    }

    public Priority getPriority() {
        return priority;
    }
    
    public void addDependency(MemberInfo dependency) {
        dependencies.add(dependency);
    }
    
    public Set<MemberInfo> getDependencies() {
        return Collections.unmodifiableSet(dependencies);
    }
    
    public String getTypeName() {
        return type.getName();
    }
    
    public WorkspaceListener asWorkspaceListener() {
        return workspaceListener;
    }

    public WorkspaceDataListener asWorkspaceDataListener() {
        return workspaceDataListener;
    }

    public WorkspaceStateListener asWorkspaceStateListener() {
        return workspaceStateListener;
    }

    boolean isWorkspaceListener() {
        return workspaceListener != null;
    }

    boolean isWorkspaceDataListener() {
        return workspaceDataListener != null;
    }

    boolean isWorkspaceStateListener() {
        return workspaceStateListener != null;
    }
    
}
