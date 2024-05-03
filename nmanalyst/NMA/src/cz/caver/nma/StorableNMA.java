package cz.caver.nma;

import com.caversoft.structure.primary.Atom;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAs;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.ArrayList;
import java.util.HashMap;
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
        fieldOrder = {"number", "name", "modeArray","modeAtomMap", "isVibrational", "vibrationalArray",
            "vibrationalAtomMap", "nmas"})
public class StorableNMA {

    @XStreamAlias("number")
    public int number;

    @XStreamAlias("name")
    public String name;

    @XStreamAlias("modeArray")
    public List<Vector3f> modeArray;

    @XStreamAlias("modeAtomMap")
    public Map<Atom, Vector3f> modeAtomMap;

    @XStreamAlias("isVibrational")
    public Boolean isVibrational;

    @XStreamAlias("vibrationalArray")
    public List<Vector3f> vibrationalArray;

    @XStreamAlias("vibrationalAtomMap")
    public Map<Atom, Vector3f> vibrationalAtomMap;

    @XStreamAlias("nmas")
    public NMAs nmas;

    public StorableNMA() {
        // for deserialization
    }

    public StorableNMA(int number, NMAs nmas) {
        this.number = number;
        this.name = "Mode#" + (number + 1);
        this.modeArray = new ArrayList<>();
        this.modeAtomMap = new HashMap<>();
        this.vibrationalArray = new ArrayList<>();
        this.vibrationalAtomMap = new HashMap<>();
        this.nmas = nmas;
    }

}
