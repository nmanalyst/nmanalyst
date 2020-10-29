package cz.caver.controller.labeling;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = "3ddb7fe9-56ad-4943-8e30-886ce64bf9d9")
public enum CustomLabelType {
    
    @XStreamAlias("ATOM") ATOM,
    @XStreamAlias("RESIDUE") RESIDUE,
    @XStreamAlias("CHAIN") CHAIN,
    @XStreamAlias("POINT") POINT
    
}
