package cz.caver.nma;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.nma.model.NMA;
import cz.caver.workspace.annotation.WorkspaceType;
import java.io.Serializable;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector3f;

/**
 * Storable counterpart of a {@link NMA}.
 * <p>
 * Versions:
 * <ul>
 * </ul>
 *
 * @author <a href="mailto:author02@nmanalyst.invalid">Pierre Bedoucha</a>
 */
@WorkspaceType(uuid = "6d8d60c1-3fb4-46c8-91f6-52d4bac2c486",
        fieldOrder = {"number", "name", "modeArray", "modeAtomMap", "isVibrational", "vibrationalArray",
            "vibrationalAtomMap", "nmas"})
public class StorableNMA implements Serializable {

    @XStreamAlias("number")
    public int number;

    @XStreamAlias("name")
    public String name;

    @XStreamAlias("modeArray")
    public List<Vector3f> modeArray;

    @XStreamAlias("modeAtomMap")
    public Map<Integer, Vector3f> modeAtomMap;

    @XStreamAlias("isVibrational")
    public Boolean isVibrational;

    @XStreamAlias("vibrationalArray")
    public List<Vector3f> vibrationalArray;

    @XStreamAlias("vibrationalAtomMap")
    public Map<Integer, Vector3f> vibrationalAtomMap;

    @XStreamAlias("nmas")
    public StorableNMAs nmas;

    public StorableNMA() {
        // for deserialization
    }

    public StorableNMA(int number, NMA nma, StorableNMAs storableNMAs) {
        this.number = number;
        this.name = "Mode#" + (number + 1);
        this.modeArray = nma.getModeArrayList();
        this.modeAtomMap = nma.getModeAtomIntegerMap();
        this.vibrationalArray = nma.getVibrationalArrayList();
        this.vibrationalAtomMap = nma.getVibrationalAtomIntegerMap();
        this.nmas = storableNMAs;
    }

}
