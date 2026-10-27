package cz.caver.nma.gui.correlation;

import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.data.molecule.ResidueDataItem;
import cz.caver.visualization.dataitem.DefaultDataItem_OLD;
import cz.visitlab.visualization.properties.IPropertyID;
import org.apache.commons.lang3.ArrayUtils;

public class CorrelationDataItem extends DefaultDataItem_OLD {

    private ResidueDataItem rowResidue;
    private ResidueDataItem columnResidue;
    private float correlation;

    public CorrelationDataItem(ResidueDataItem rowResidue, ResidueDataItem columnResidue, float correlation) {

        super(ArrayUtils.addAll(new IPropertyID[]{NMAPropertyID.CORRELATION}));
        this.rowResidue = rowResidue;
        this.columnResidue = columnResidue;
        this.correlation = correlation;

    }

    public ResidueDataItem getRowResidue() {
        return rowResidue;
    }

    public ResidueDataItem getColumnResidue() {
        return columnResidue;
    }

    public float getCorrelation() {
        return correlation;
    }

    /**
     * The pair's own id, from its row and column residues: one item per pair of a structure, the same at every load.
     * A dataset refuses an item whose id it already holds, so an id from the identity hash (the default, which two
     * items can share) could drop a pair.
     */
    @Override
    public String getDataItemID() {
        if (rowResidue == null || columnResidue == null
                || rowResidue.getResidue() == null || columnResidue.getResidue() == null) {
            return super.getDataItemID();
        }
        return "CorrelationDataItem_" + rowResidue.getResidue().getId() + "_" + columnResidue.getResidue().getId();
    }

}
