package cz.caver.controller.labeling;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.awt.Point;
import java.util.Map;
import java.util.Set;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = "46cfd244-4f7b-48fb-9e13-141ff532a6b3", fieldOrder = { "customLabels", "customTexts" })
public class StorableCustomLabels {
    
    @XStreamAlias("customLabels")
    public Set<StorableCustomLabel> customLabels;
    
    @XStreamAlias("customTexts")
    public Map<Point, String> customTexts;
    
}
