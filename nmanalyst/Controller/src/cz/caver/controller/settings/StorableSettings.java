package cz.caver.controller.settings;

import com.caversoft.color.Color;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;

@WorkspaceType(uuid = "3d8271a0-bd55-4c13-bee6-dee6c17e355a", fieldOrder = { "backgroundColor" })
public class StorableSettings {
    
    /**
     * Items to save, feel free to add new one, but nothing what's already here
     * can't be removed! Otherwise the already saved files would stop working.
     */
    @XStreamAlias("backgroundColor")
    public Color backgroundColor;
    
}
