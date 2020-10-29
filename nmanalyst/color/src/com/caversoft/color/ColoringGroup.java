package com.caversoft.color;

import cz.caver.workspace.annotation.WorkspaceType;

/**
 * Definition of a coloring group so that it is extensible.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@WorkspaceType(uuid = "837606ce-93a7-4fe8-a285-43222df08b4c")
public interface ColoringGroup {
    
    String getName();
    
}
