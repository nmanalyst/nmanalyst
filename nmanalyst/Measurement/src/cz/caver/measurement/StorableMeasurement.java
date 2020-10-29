package cz.caver.measurement;

import com.caversoft.color.Color;
import com.caversoft.structure.controller.StorableStructure;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.List;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = "1c291dbb-7502-4aae-9174-7f41c0b28c79",
        fieldOrder = { "type", "structures", "atomIdefs", "color", "visible" })
public class StorableMeasurement {
    
    @XStreamAlias("type")
    public MeasurementType type;
    
    @XStreamAlias("structure")
    public List<StorableStructure> structures;
    
    @XStreamAlias("atomIdefs")
    public List<String> atomIdefs;
    
    @XStreamAlias("color")
    public Color color;
    
    @XStreamAlias("visible")
    public boolean visible;
    
}
