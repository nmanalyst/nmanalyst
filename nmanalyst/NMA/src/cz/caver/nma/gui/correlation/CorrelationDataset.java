package cz.caver.nma.gui.correlation;

import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.data.molecule.ResidueDataItem;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.matrix.DefaultMatrixDataset;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.PropertyValue_OLD;
import cz.visitlab.visualization.properties.PropertyID;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class CorrelationDataset extends DefaultMatrixDataset<CorrelationDataItem> {

    private HashMap<Double, PropertyValue_OLD> rowCache;
    private HashMap<Double, PropertyValue_OLD> columnCache;
    private HashMap<Double, ResidueDataItem> rowResidueCache;
    private HashMap<Double, ResidueDataItem> columnResidueCache;

    private int minSeq;
    private int maxSeq;

    /**
     * Constructs an empty dataset.
     */
    public CorrelationDataset() {
        this(new ArrayList<CorrelationDataItem>());
    }

    public CorrelationDataset(Collection<CorrelationDataItem> data) throws IllegalArgumentException {
        super(data);
    }

    @Override
    public void removeDataItem(CorrelationDataItem item) {
        super.removeDataItem(item);
        rowResidueCache.remove((double) item.getRowResidue().getResidue().resolveResidueSequenceChainNumber());
        columnResidueCache.remove((double) item.getColumnResidue().getResidue().resolveResidueSequenceChainNumber());
        columnCache.remove(item.getPropertyValue(PropertyID.RESIDUE_SEQUENCE_CHAIN_NUMBER).doubleValue());
        rowCache.remove(item.getPropertyValue(PropertyID.RESIDUE_SEQUENCE_CHAIN_NUMBER).doubleValue());
        // todo update min and max seq values
    }

    @Override
    public void removeDataItems() {
        super.removeDataItems();
        columnCache.clear();
        rowCache.clear();
        rowResidueCache.clear();
        columnResidueCache.clear();
        // todo update min and max seq values
    }

    @Override
    public boolean addDataItem(CorrelationDataItem item, boolean updateAndNotify) {
        if (columnCache == null) {
            columnCache = new HashMap<>();
        }
        if (rowCache == null) {
            rowCache = new HashMap<>();
        }

        double seqNbCol = (double) item.getColumnResidue().getResidue().resolveResidueSequenceChainNumber();
        double seqNbRow = (double) item.getRowResidue().getResidue().resolveResidueSequenceChainNumber();

        columnCache.put(seqNbCol, item.getColumnResidue().getPropertyValue(getXProperty()));
        rowCache.put(seqNbRow, item.getRowResidue().getPropertyValue(getYProperty()));

        if (columnResidueCache == null) {
            columnResidueCache = new HashMap<>();
        }
        if (rowResidueCache == null) {
            rowResidueCache = new HashMap<>();
        }

        columnResidueCache.put(seqNbCol, item.getColumnResidue());
        rowResidueCache.put(seqNbRow, item.getRowResidue());

        if (isEmpty()) {
            minSeq = Integer.MAX_VALUE;
            maxSeq = Integer.MIN_VALUE;
        }

        minSeq = (int) Math.min(minSeq, Math.min(item.getRowResidue().getSequenceChainNumber(), item.getColumnResidue().getSequenceChainNumber()));
        maxSeq = (int) Math.max(maxSeq, Math.max(item.getRowResidue().getSequenceChainNumber(), item.getColumnResidue().getSequenceChainNumber()));

        return super.addDataItem(item, updateAndNotify);
    }

    @Override
    public List<PropertyValue_OLD> getColumnKeys() {
        Set<PropertyValue_OLD> values = new HashSet<>();
        for (CorrelationDataItem item : getVisibleItems()) {
            values.add(getColumnKey(item));
        }
        ArrayList<PropertyValue_OLD> result = new ArrayList(values);
        result.sort(Comparator.<PropertyValue_OLD>naturalOrder());
        Collections.reverse(result);
        return result;
    }

    @Override
    public PropertyValue_OLD getColumnKey(CorrelationDataItem item) {
        return columnCache.get((double) item.getColumnResidue().getResidue().resolveResidueSequenceChainNumber());
    }

    @Override
    public PropertyValue_OLD getRowKey(CorrelationDataItem item) {
        return rowCache.get((double) item.getRowResidue().getResidue().resolveResidueSequenceChainNumber());
    }

    @Override
    public IDataItem_OLD getColumnKeyDataItem(PropertyValue_OLD value) {
        return columnResidueCache.get(value.doubleValue());
    }

    @Override
    public IDataItem_OLD getRowKeyDataItem(PropertyValue_OLD value) {
        return rowResidueCache.get(value.doubleValue());
    }

    @Override
    public GenericProperty getXProperty() {
        return PropertyController_OLD.getDefault().getProperty(PropertyID.RESIDUE_SEQUENCE_CHAIN_NUMBER);
    }

    @Override
    public GenericProperty getYProperty() {
        return PropertyController_OLD.getDefault().getProperty(PropertyID.RESIDUE_SEQUENCE_CHAIN_NUMBER);
    }

    @Override
    public GenericProperty getZProperty() {
        return PropertyController_OLD.getDefault().getProperty(NMAPropertyID.CORRELATION);
    }

    public int getMinSeq() {
        return minSeq;
    }

    public int getMaxSeq() {
        return maxSeq;
    }

    public void updateRanges() {
        minSeq = Integer.MAX_VALUE;
        maxSeq = Integer.MIN_VALUE;
        for (CorrelationDataItem item : getDataItems()) {
            if (item.isVisible()) {
                minSeq = (int) Math.min(minSeq, Math.min(item.getRowResidue().getSequenceChainNumber(), item.getColumnResidue().getSequenceChainNumber()));
                maxSeq = (int) Math.max(maxSeq, Math.max(item.getRowResidue().getSequenceChainNumber(), item.getColumnResidue().getSequenceChainNumber()));
            }
        }
    }
}
