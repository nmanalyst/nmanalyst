package cz.caver.measurement;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.List;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = "ef3abeee-2d2d-4a5d-8726-97bc356efd52",
        fieldOrder = { "measurements", "selected" })
public class StorableMeasurements {
    
    @XStreamAlias("measurements")
    public List<StorableMeasurement> measurements;
    
    @XStreamAlias("selected")
    public StorableMeasurement selected;
    
}
