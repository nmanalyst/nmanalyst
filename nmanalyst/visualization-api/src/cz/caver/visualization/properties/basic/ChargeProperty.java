package cz.caver.visualization.properties.basic;

import com.caversoft.structure.chemistry.AmberAminoAcids;
import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import cz.caver.visualization.newAPI.DefaultColors;
import cz.caver.visualization.data.molecule.AtomDataItem;
import cz.caver.visualization.data.molecule.ResidueDataItem;
import cz.caver.visualization.data.molecule.StructureElementDataItem;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import javax.vecmath.Vector3f;

/**
 * The definition of a charge property for any {@link StructureElementDataItem}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ChargeProperty extends QuantitativeProperty_OLD<StructureElementDataItem> {

    /**
     * Constructs a new residue charge property with default values.
     */
    public ChargeProperty() {
        super(DefaultColors.CHARGE_NEGATIVE, DefaultColors.CHARGE_NEUTRAL, DefaultColors.CHARGE_POSITIVE);
    }

    /**
     * {@inheritDoc}
     * <p>
     * The charge of a residue is computed from the individual partial charges
     * on the residue atoms.
     */
    @Override
    public double computeValue(StructureElementDataItem item) {
        // AJ: charge at residue center will very probably be different, even
        // oposite, than charge at the residue "end", e.g., carboxyl group for
        // acidic amino acids. So, what to do:
        // - find a point somewhere in between of residues and tunnel, or
        // - use "net" charge of residue, but it is qualitative property than
        //   (negative, neutral, positive).

        //Vector3f point = StructureHelper.getCenter(dataItem.getResidue());
        //return computeCharge(point, dataItem.getResidue());
        if (item instanceof ResidueDataItem) {
            ResidueType rt = ((ResidueDataItem) item).getResidue().getType();
            if (rt != null) {
                return rt.getCharge() == ResidueType.Charge.NEGATIVE ? -1.0
                        : // negative, or
                        rt.getCharge() == ResidueType.Charge.POSITIVE ? 1.0 : 0.0; // positive, neutral otherwise
            }
        } else if (item instanceof AtomDataItem) {
            Float charge = AmberAminoAcids.getDefault().getCharge(((AtomDataItem) item).getAtom());
            if (charge != null) {
                return charge;
            }
        }
        return 0.0;
    }

    /**
     * Computes a charge in a given point assuming partial charges on atoms of a
     * given residue.
     *
     * @param point the point in space
     * @param residue the residue
     * @return the partial charge
     */
    private float computeCharge(Vector3f point, Residue residue) {
        float charge = 0;
        Vector3f direction = new Vector3f();
        for (Atom atom : residue.getAtoms()) {
            direction.set(atom.getPosition().x - point.x, atom.getPosition().y - point.y, atom.getPosition().z - point.z);
            float distance = direction.length();
            if (residue.getAtoms().size() > 1) {
                charge += atom.getPartialCharge() / distance;
            }
        }
        return charge;
    }
}
