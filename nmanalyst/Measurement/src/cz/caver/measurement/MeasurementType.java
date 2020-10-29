package cz.caver.measurement;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = "0f2264b9-1381-4729-93d5-2ec2214a2ec3",
        fieldOrder = { "atomCount", "unit" })
public enum MeasurementType {
    
    @XStreamAlias("DISTANCE")
    DISTANCE(2, "Å"),
    
    @XStreamAlias("ANGLE")
    ANGLE(3, "°"),
    
    @XStreamAlias("DIHEDRAL")
    DIHEDRAL_ANGLE(4, "°");
    
    @XStreamAlias("atomCount")
    private final int atomCount;
    
    @XStreamAlias("unit")
    private final String unit;

    private MeasurementType(int atomCount, String unit) {
        this.atomCount = atomCount;
        this.unit = unit;
    }
    
    public int getAtomCount() {
        return atomCount;
    }
    
    public String getUnit() {
        return unit;
    }
    
}
