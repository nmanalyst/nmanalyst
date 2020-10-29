package cz.caver.visualization.newAPI.dataitem.molecule;

import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.primary.Residue;
import cz.caver.visualization.newAPI.properties.PropertyID;
import cz.caver.visualization.newAPI.properties.values.DonnorAcceptorValue;
import lombok.NonNull;

/**
 * The data item used to represent any {@link Residue} from the molecule structure representation, for instance, a
 * single amino acid, solvent, or ligand.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ResidueDataItem extends StructureElementDataItem {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ResidueDataItem} representing a specific residue.
     *
     * @param residue the corresponding residue
     */
    public ResidueDataItem(@NonNull Residue residue) {
        super(residue);
        bindPropertyValue(PropertyID.RESIDUE_NAME, this::getName);
        bindPropertyValue(PropertyID.HYDROPHOBICITY, this::extractHydrophobicity);
        bindPropertyValue(PropertyID.CHARGE, this::extractCharge);
        bindPropertyValue(PropertyID.DONORS_ACCEPTORS, this::extractDonorAcceptor);
        bindPropertyValue(PropertyID.RESIDUE_SEQUENCE_NUMBER, getResidue()::getSequenceNumber);
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Returns the name of this residue defined as one letter abbreviation of amino acid type plus sequence number. The
     * string "N/A" is returned for unknown amino acids.
     *
     * @return the name of this residue
     */
    public String getName() {
        if (getResidue().getType() != null) {
            StringBuilder name = new StringBuilder();
            if (getResidue().getStructure().getChainCount() > 1) {
                name.append(getResidue().getChain().getIdentifier()).append(":");
            }
            name.append(getResidue().getType().getShortcut()).append(getResidue().getSequenceNumber());
            return name.toString();
        } else {
            return "N/A";
        }
    }

    /**
     * Extracts the hydrophobicity from the residue type. If the element represented by this item does not have a
     * residue type, zero is returned.
     *
     * @return the hydrophobicity
     */
    private float extractHydrophobicity() {
        float value = 0f;
        if (getResidue().getType() != null) {
            value = getResidue().getType().getHydrophobicity();
        }
        return value;
    }

    /**
     * Extracts the charge from the residue type. If the element represented by this item does not have a residue type,
     * zero is returned. The charge value is rounded to (-1,0,1) for negative, neutral, and positive values.
     *
     * @return the residue charge
     */
    private float extractCharge() {
        float value = 0f;
        ResidueType rt = getResidue().getType();
        if (rt != null) {
            value = rt.getCharge() == ResidueType.Charge.NEGATIVE ? -1.0f // negative, or
                    : rt.getCharge() == ResidueType.Charge.POSITIVE ? 1.0f // positive
                    : 0.0f; // neutral otherwise
        }
        return value;
    }

    /**
     * Extracts the information whether the residue is donor or acceptor from the residue type. If the element
     * represented by this item does not have a residue type, zero is returned.
     *
     * @return the donor/acceptor information
     */
    private DonnorAcceptorValue extractDonorAcceptor() {
        if (getResidue().getType() == null) {
            return DonnorAcceptorValue.NONE;
        }
        boolean donor = false;
        if (getResidue().getType().getDonors() != null && !getResidue().getType().getDonors().isEmpty()) {
            donor = true;
        }
        boolean acceptor = false;
        if (getResidue().getType().getAcceptors() != null && !getResidue().getType().getAcceptors().isEmpty()) {
            donor = true;
        }
        if (donor && !acceptor) {
            return DonnorAcceptorValue.DONOR;
        } else if (!donor && acceptor) {
            return DonnorAcceptorValue.ACCEPTOR;
        } else {
            return DonnorAcceptorValue.ACCEPTOR_AND_DONOR;
        }
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns a residue represented by this data item.
     *
     * @return the residue
     */
    public Residue getResidue() {
        return (Residue) element;
    }
}
