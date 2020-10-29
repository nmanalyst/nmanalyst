package cz.caver.measurement;

import com.caversoft.color.Color;
import com.caversoft.structure.primary.Atom;
import java.util.ArrayList;
import java.util.List;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class Measurement {
    
    private MeasurementType type;
    private List<Atom> atoms = new ArrayList<>();
    private Color color;
    private boolean visible;

    Measurement() {
        // workspace support
    }
    
    public Measurement(MeasurementType type) {
        this.type = type;
        for (int i = 0; i < type.getAtomCount(); i++) {
            atoms.add(null);
        }
        color = Color.randomBright();
        visible = true;
    }
    
    public Atom getAtom(int index) {
        return atoms.get(index);
    }
    
    public Atom setAtom(int index, Atom atom) {
        return atoms.set(index, atom);
    }
    
    /**
     * Gets the count of valid atoms. The measurement may contain null atoms
     * that indicate none or invalid atoms.
     * 
     * @return valid atom count
     */
    public int getAtomCount() {
        int atomCount = 0;
        for (Atom a : atoms) {
            if (a != null) {
                atomCount++;
            }
        }
        return atomCount;
    }
    
    public int getTypeAtomCount() {
        return type.getAtomCount();
    }
    
    public boolean isValid() {
        return getAtomCount() == getTypeAtomCount();
    }
    
    public MeasurementType getType() {
        return type;
    }

    public void setType(MeasurementType type) {
        this.type = type;
    }

    public List<Atom> getAtoms() {
        return atoms;
    }

    public void setAtoms(List<Atom> atoms) {
        this.atoms = atoms;
    }

    public Color getColor() {
        return color;
    }

    public void setColor(Color color) {
        this.color = color;
    }

    public boolean isVisible() {
        return visible;
    }

    public void setVisible(boolean visible) {
        this.visible = visible;
    }
    
}
