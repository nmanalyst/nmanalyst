package cz.caver.nma.gui.correlation;

import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.data.molecule.ResidueDataItem;
import cz.caver.visualization.dataitem.DefaultDataItem_OLD;
import cz.visitlab.visualization.properties.IPropertyID;
import org.apache.commons.lang3.ArrayUtils;

public class CorrelationDataItem extends DefaultDataItem_OLD{
    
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
    
    
    
    
    
}
