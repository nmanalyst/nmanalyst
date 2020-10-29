package cz.caver.visualization.properties.basic;

import com.caversoft.color.Color;
import cz.caver.visualization.newAPI.DefaultColors;
import cz.caver.visualization.dataitem.interfaces.IResidueDataItem;
import cz.caver.visualization.properties.CategoricalProperty_OLD;

/**
 * The definition of a donor and acceptor property for any
 * {@link IResidueDataItem}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class DonorAcceptorProperty extends CategoricalProperty_OLD<IResidueDataItem> {

    private final static String DONOR = "Donnor";
    private final static String ACCEPTOR_AND_DONOR = "Acc. & Don.";
    private final static String ACCEPTOR = "Acceptor";
    private final static String NONE = "None";

    /**
     * Constructs a new donor and acceptor property with default colors.
     */
    public DonorAcceptorProperty() {
        super();

        addValue(DONOR, DefaultColors.DONOR);
        addValue(ACCEPTOR_AND_DONOR, DefaultColors.ACCEPTOR_AND_DONOR);
        addValue(ACCEPTOR, DefaultColors.ACCEPTOR);
        addValue(NONE, Color.DEFAULT_COLOR);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Whether the data item is donor, acceptor, or both is derived from the
     * residue type.
     */
    @Override
    public String computeValue(IResidueDataItem dataItem) {
        if (dataItem.getResidue().getType() == null) {
            return NONE;
        }
        boolean donor = false;
        if (dataItem.getResidue().getType().getDonors() != null && !dataItem.getResidue().getType().getDonors().isEmpty()) {
            donor = true;
        }
        boolean acceptor = false;
        if (dataItem.getResidue().getType().getAcceptors() != null && !dataItem.getResidue().getType().getAcceptors().isEmpty()) {
            donor = true;
        }

        if (donor && !acceptor) {
            return DONOR;
        } else if (!donor && acceptor) {
            return ACCEPTOR;
        } else {
            return ACCEPTOR_AND_DONOR;
        }
    }
}
