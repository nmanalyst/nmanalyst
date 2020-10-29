package cz.caver.controller.info;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.controller.StructureController;
import cz.caver.controller.devel.DebugSphereManager;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 *
 * @author ondra
 */
public class GateLabel extends ItemLabel {

    private StructureController sc = null;
    private List<Atom> gate = null;
    private Vector4f sphere = null;

    public Vector4f getSphere() {
        return sphere;
    }

    public void setSphere(Vector4f sphere) {
        this.sphere = sphere;
    }

    public List<Atom> getGate() {
        return gate;
    }

    public void setGate(List<Atom> gate) {
        this.gate = gate;
    }

    /**
     * Creates new form ResidueLabel
     */
    public GateLabel(int id, float radius, List<Atom> gate) {
        super(id);

        sc = Lookup.getDefault().lookup(StructureController.class);

        this.gate = gate;

        this.itemLBL.setText(id + " - " + radius);
    }

    /**
     *
     */
    @Override
    public void select() {
        super.select();

        for (Atom a : this.gate) {
            selectionController.select(a);
        }

        List<Vector4f> res = new ArrayList<>();
        res.add(this.sphere);
        
        Structure s = sc.getStructures().get(0);
        DebugSphereManager dsm = Lookup.getDefault().lookup(DebugSphereManager.class);
        dsm.setSpheres(s, res);
        dsm.clearSphereColors(s);
    }

    /**
     *
     */
    @Override
    public void deselect() {
        super.deselect();

        for (Atom a : this.gate) {
            this.selectionController.deselect(a);
        }

        Structure s = sc.getStructures().get(0);
        DebugSphereManager dsm = Lookup.getDefault().lookup(DebugSphereManager.class);
        dsm.clearSpheres(s);
        dsm.clearSphereColors(s);
    }
}
