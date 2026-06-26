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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class CorrelationDataset extends DefaultMatrixDataset<CorrelationDataItem> {

    private static final com.caversoft.log.Log LOG = new com.caversoft.log.Log(CorrelationDataset.class);

    private final Map<Double, PropertyValue_OLD> rowCache = new ConcurrentHashMap<>();
    private final Map<Double, PropertyValue_OLD> columnCache = new ConcurrentHashMap<>();
    private final Map<Double, ResidueDataItem> rowResidueCache = new ConcurrentHashMap<>();
    private final Map<Double, ResidueDataItem> columnResidueCache = new ConcurrentHashMap<>();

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
        if (isEmpty()) {
            minSeq = Integer.MAX_VALUE;
            maxSeq = Integer.MIN_VALUE;
        }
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

        double seqNbCol = (double) item.getColumnResidue().getResidue().resolveResidueSequenceChainNumber();
        double seqNbRow = (double) item.getRowResidue().getResidue().resolveResidueSequenceChainNumber();

        columnCache.put(seqNbCol, item.getColumnResidue().getPropertyValue(getXProperty()));
        rowCache.put(seqNbRow, item.getRowResidue().getPropertyValue(getYProperty()));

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
            PropertyValue_OLD v = getColumnKey(item);
            if (v != null) {                     //   guard against null
                values.add(v);
            }
        }
        ArrayList<PropertyValue_OLD> result = new ArrayList<>(values);
        result.sort(Comparator.<PropertyValue_OLD>naturalOrder());
        Collections.reverse(result);
        return result;
    }

    @Override
    public List<PropertyValue_OLD> getRowKeys() {
        Set<PropertyValue_OLD> values = new HashSet<>();
        for (CorrelationDataItem item : getVisibleItems()) {
            PropertyValue_OLD v = getRowKey(item);
            if (v != null) {                     //  guard against null
                values.add(v);
            }
        }
        ArrayList<PropertyValue_OLD> result = new ArrayList<>(values);
        result.sort(Comparator.<PropertyValue_OLD>naturalOrder());
        Collections.reverse(result);
        return result;
    }

    @Override
    public PropertyValue_OLD getColumnKey(CorrelationDataItem item) {

        if (item == null || item.getColumnResidue() == null
                || item.getColumnResidue().getResidue() == null) {
            return null;
        }

        try {
            double key = (double) item.getColumnResidue().getResidue().resolveResidueSequenceChainNumber();
            return columnCache.get(key);
        } catch (Exception ex) {
            return null;
        }
    }

    @Override
    public PropertyValue_OLD getRowKey(CorrelationDataItem item) {

        if (item == null || item.getRowResidue() == null
                || item.getRowResidue().getResidue() == null) {
            return null;
        }

        try {
            double key = (double) item.getRowResidue().getResidue().resolveResidueSequenceChainNumber();
            return rowCache.get(key);
        } catch (Exception ex) {
            return null;
        }
    }

    /**
     * Override to ensure caches are initialized before batch processing
     */
    @Override
    protected void preProcessBatchItems(Collection<? extends CorrelationDataItem> items) {
        // First call parent implementation for property caching
        super.preProcessBatchItems(items);

        // Then initialize our caches
        if (isEmpty()) {
            minSeq = Integer.MAX_VALUE;
            maxSeq = Integer.MIN_VALUE;
        }
    }

    /**
     * Override to update specialized caches during batch processing
     */
    @Override
    protected void processItemInBatch(CorrelationDataItem item) {
        // Update all our cache collections - copied from addDataItem logic
        if (item != null && item.getRowResidue() != null && item.getColumnResidue() != null) {
            try {
                double seqNbCol = (double) item.getColumnResidue().getResidue().resolveResidueSequenceChainNumber();
                double seqNbRow = (double) item.getRowResidue().getResidue().resolveResidueSequenceChainNumber();

                columnCache.put(seqNbCol, item.getColumnResidue().getPropertyValue(getXProperty()));
                rowCache.put(seqNbRow, item.getRowResidue().getPropertyValue(getYProperty()));

                columnResidueCache.put(seqNbCol, item.getColumnResidue());
                rowResidueCache.put(seqNbRow, item.getRowResidue());

                minSeq = (int) Math.min(minSeq, Math.min(item.getRowResidue().getSequenceChainNumber(),
                        item.getColumnResidue().getSequenceChainNumber()));
                maxSeq = (int) Math.max(maxSeq, Math.max(item.getRowResidue().getSequenceChainNumber(),
                        item.getColumnResidue().getSequenceChainNumber()));
            } catch (Exception ex) {
                LOG.error("Error updating cache for correlation item: " + ex.getMessage());
            }
        }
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
