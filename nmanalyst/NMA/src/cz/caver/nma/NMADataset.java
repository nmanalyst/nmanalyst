package cz.caver.nma;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.model.NMA;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.dataitem.DefaultStringDataItem;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.matrix.DefaultMatrixDataset;
import cz.caver.visualization.matrix.IMatrixDataset;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.PropertyValue_OLD;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.visitlab.core.collections.NestedHashMap;
import cz.visitlab.visualization.properties.IPropertyID;
import java.util.AbstractMap;
import java.util.AbstractMap.SimpleEntry;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.vecmath.Vector4f;
import lombok.NonNull;
import org.jfree.data.DomainOrder;
import org.jfree.data.Range;
import org.jfree.data.xy.XYZDataset;
import org.openide.util.Lookup;

/**
 *
 * @author pierreb
 */
public class NMADataset extends DefaultMatrixDataset<NMADataItem> implements XYZDataset, IMatrixDataset<NMADataItem> {

    private Map<AbstractMap.SimpleEntry<List<NMA>, Double>, NMADataItem> lookup = new HashMap<>();
    private Map<AbstractMap.SimpleEntry<List<NMA>, Vector4f>, NMADataItem> lookupSphere = new HashMap<>();

    private HashMap<String, DefaultStringDataItem> rowItems = new HashMap<>();

    private static final Log LOG_NMA = new Log(Functions.class);

    private final NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);

    /**
     * Constructs an empty dataset.
     */
    public NMADataset() {
        this(new ArrayList<NMADataItem>());
    }

    @Override
    public boolean addDataItem(NMADataItem item, boolean updateAndNotify) {
        boolean result = super.addDataItem(item, updateAndNotify);
        if (NMAController.getDefault().getBoolSR()) {
            SimpleEntry<List<NMA>, Vector4f> test = new SimpleEntry(item.getMode(), item.getSphere());
            if (!lookupSphere.containsKey(test)) {
                // add new
                lookupSphere.put(test, item);
            }
        } else {
            SimpleEntry<List<NMA>, Double> test = new SimpleEntry(item.getMode(), item.getAmplitude());
            if (!lookup.containsKey(test)) {
                // add new
                lookup.put(test, item);
            }
        }
        return result;
    }

    /**
     * Constructs a new dataset from a specified collection of data items.
     *
     * @param data the collection of data items that will be stored in this
     * dataset
     *
     * @throws IllegalArgumentException if {@code data} is {@code null}
     */
    public NMADataset(@NonNull Collection<NMADataItem> data) throws IllegalArgumentException {
        super(data);
//        nmaController.registerListener(this);
    }

    public NMADataItem getDataItem(List<NMA> mode, double amplitude) {
        SimpleEntry<List<NMA>, Double> test = new SimpleEntry(mode, amplitude);
        return lookup.get(test);
    }

    public NMADataItem getDataItem(List<NMA> mode, Vector4f sphere) {
        SimpleEntry<List<NMA>, Vector4f> test = new SimpleEntry(mode, sphere);
        return lookupSphere.get(test);
    }

    @Override
    public DomainOrder getDomainOrder() {
        return DomainOrder.ASCENDING;
    }

    @Override
    public int getItemCount(int series) {
        return this.size();
    }

    @Override
    public Number getX(int series, int item) {
        return getXValue(series, item);
    }

    @Override
    public Number getY(int series, int item) {
        return getYValue(series, item);
    }

    @Override
    public Number getZ(int series, int item) {
        return getZValue(series, item);
    }

    @Override
    public double getXValue(int series, int item) {
        return getDataItem(item).mode.getInternalId();
    }

    @Override
    public double getYValue(int series, int item) {
        if (NMAController.getDefault().getBoolSR()) {
            return NMAController.getDefault().getActiveTunnelByStruct(nmaController.getSelectedStructure()).getTunnelSnapshotById(0).getSpheres().indexOf(getDataItem(item).sphere);
        } else {
            return getDataItem(item).amplitude;
        }
    }

    @Override
    public double getZValue(int series, int item) {
        return getDataItem(item).getPropertyValue(nmaController.getSelGenericPropByStruct(nmaController.getSelectedStructure())).doubleValue();
    }

    @Override
    public int getSeriesCount() {
        return 1;
    }

    @Override
    public Comparable getSeriesKey(int series) {
        return series;
    }

    @Override
    public int indexOf(Comparable seriesKey) {
        return (int) seriesKey;
    }

    @Override
    public GenericProperty getXProperty() {
        return PropertyController_OLD.getDefault().getProperty(NMAPropertyID.MODE);
    }

    @Override
    public GenericProperty getYProperty() {
        if (NMAController.getDefault().getBoolSR()) {
            return PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_ID);
        } else {
            return PropertyController_OLD.getDefault().getProperty(NMAPropertyID.AMPLITUDE);
        }
    }

    @Override
    public GenericProperty getZProperty() {
        return nmaController.getSelGenericPropByStruct(nmaController.getSelectedStructure());
    }

    @Override
    public IDataItem_OLD getRowKeyDataItem(PropertyValue_OLD value) {
        if (!rowItems.containsKey(value.stringValue())) {
            rowItems.put(value.stringValue(), new DefaultStringDataItem(value.stringValue()));
        }
        return rowItems.get(value.stringValue());
    }

    @Override
    public IDataItem_OLD getColumnKeyDataItem(PropertyValue_OLD value) {
        if (nmaController.getSelectedStructuresFromFirst() == null) {
            return super.getColumnKeyDataItem(value);
        }

        Structure structure = nmaController.getSelectedStructure() != null ? nmaController.getSelectedStructure()
                : nmaController.getSelectedStructuresFromFirst().iterator().next();
        if (value.stringValue().contains("Mode#")) {
            for (NMA mode : NMAController.getNmaListByStruct(structure)) {
                if (String.format("%s", mode.getName()).equals(value.stringValue())) {
                    return mode;
                }
            }
        } else if (NMAController.getNmaListByStruct(structure) != null) {
            for (NMA mode : NMAController.getNmaListByStruct(structure)) {
                if ((double) mode.getNumber() == value.doubleValue()) {
                    return mode;
                }
            }
        }
        return super.getColumnKeyDataItem(value);
    }

    @Override
    public List<PropertyValue_OLD> getColumnKeys() {
        Set<PropertyValue_OLD> values = new HashSet<>();
        for (NMADataItem item : getVisibleItems()) {
            values.add(getColumnKey(item));
        }

        // coded radio button.
        boolean order = NMAController.getDefault().isSorting();

        List<PropertyValue_OLD> result = new ArrayList(values);
        result.sort(new Comparator<PropertyValue_OLD>() {
            @Override
            public int compare(PropertyValue_OLD prop1, PropertyValue_OLD prop2) {

                LinkedHashMap<NMA, Double> map = null;
                if (NMAController.getDefault().isSortingByAverageOverlap()) {
                    map = NMAController.getDefault().getReturnSortedMapByStruct(NMAController.getDefault().getSelectedStructure());
                } else {
                    map = NMAController.getDefault().getReturnSortedMapSingleModeMapByStruct(NMAController.getDefault().getSelectedStructure());
                }

                if (order && map != null && getColumnKeyDataItem(prop1) instanceof NMA && getColumnKeyDataItem(prop2) instanceof NMA) {
                    NMA nma1 = (NMA) getColumnKeyDataItem(prop1);
                    NMA nma2 = (NMA) getColumnKeyDataItem(prop2);

                    double v1 = Double.POSITIVE_INFINITY;
                    double v2 = Double.POSITIVE_INFINITY;
                    if (map.containsKey(nma1)) {
                        v1 = Math.abs(map.get(nma1));
                    }
                    if (map.containsKey(nma2)) {
                        v2 = Math.abs(map.get(nma2));
                    }

                    return Double.compare(v2, v1);
                } else {
                    if (prop1.stringValue().contains("Mode#") && prop2.stringValue().contains("Mode#")) {
                        // we use mode numbers if we can
                        String value1 = prop1.stringValue().replace("Mode#", "");
                        String value2 = prop2.stringValue().replace("Mode#", "");
                        return Integer.valueOf(value1).compareTo(Integer.valueOf(value2));
                    } else {
                        // otherwise we use the whole string (for combinations)
                        return prop1.doubleValue().compareTo(prop2.doubleValue());
                    }
                }
            }

        });

        return result;
    }

    /**
     * Gets the size of the matrix lookup table
     *
     * @return The count of entries in the matrix lookup table
     */
    public int getMatrixLookupSize() {
        if (getLookupTable() == null) {
            return 0;
        }

        // Count all entries in the nested map structure
        int count = 0;
        for (PropertyValue_OLD rowKey : getLookupTable().keySet()) {
            Map<PropertyValue_OLD, NMADataItem> columnMap = getLookupTable().get(rowKey);
            if (columnMap != null) {
                count += columnMap.size();
            }
        }

        return count;
    }

    /**
     * Adds an item without updating lookup tables (for workspace loading)
     *
     * @param item The item to add
     * @return True if the item was added
     */
    public boolean addDataItemWithoutLookup(NMADataItem item) {
        return super.addDataItem(item, false);
    }

    /**
     * Rebuilds all lookup tables from the existing data items
     */
    public void rebuildLookupTables() {
        LOG_NMA.info("Rebuilding dataset lookup tables");

        // Clear existing lookup tables
        lookup.clear();
        lookupSphere.clear();

        // Rebuild main lookup
        for (NMADataItem item : getDataItems()) {
            if (item.getMode() == null || item.getSphere() == null) {
                continue;
            }

            // Use direct property access for consistent key creation
            if (NMAController.getDefault().getBoolSR()) {
                SimpleEntry<List<NMA>, Vector4f> key
                        = new SimpleEntry<>(Collections.singletonList(item.getMode()), item.getSphere());
                lookupSphere.put(key, item);
            } else {
                SimpleEntry<List<NMA>, Double> key
                        = new SimpleEntry<>(Collections.singletonList(item.getMode()), item.getAmplitude());
                lookup.put(key, item);
            }
        }

        // Also rebuild matrix lookup table
        rebuildMatrixLookup();

        LOG_NMA.info("Lookup tables rebuilt - Mode lookup size: "
                + (NMAController.getDefault().getBoolSR() ? lookupSphere.size() : lookup.size()));
    }

    /**
     * Rebuilds the matrix lookup table
     */
    private void rebuildMatrixLookup() {
        // Initialize lookup table if needed
        if (getLookupTable() == null) {
            setLookupTable(new NestedHashMap<>());
        } else {
            getLookupTable().clear();
        }

        // For each item, explicitly build row and column keys
        for (NMADataItem item : getDataItems()) {
            if (item.getMode() == null) {
                continue;
            }

            // Create keys using direct property access
            PropertyValue_OLD rowKey = createRowKey(item);
            PropertyValue_OLD columnKey = createColumnKey(item);

            if (rowKey != null && columnKey != null) {
                getLookupTable().put(rowKey, columnKey, item);
            }
        }
    }

    /**
     * Creates a row key using direct property access
     */
    private PropertyValue_OLD createRowKey(NMADataItem item) {
        if (NMAController.getDefault().getBoolSR()) {
            // Using sphere ID
            double sphereId = item.getSphereId(item.getMode().getStructure());
            return new PropertyValue_OLD(sphereId);
        } else {
            // Using amplitude
            return new PropertyValue_OLD(item.getAmplitude());
        }
    }

    /**
     * Creates a column key using direct property access
     */
    private PropertyValue_OLD createColumnKey(NMADataItem item) {
        // Use direct mode number access instead of property
        NMA mode = item.getMode();
        if (mode == null) {
            return null;
        }

        double modeNumber = mode.getNumber();
        return new PropertyValue_OLD(modeNumber);
    }

    public void validateRanges() {
        LOG_NMA.info("Validating dataset range calculations...");

        // Check key properties
        validatePropertyRange(NMAPropertyID.SPHERE_OVERLAP);
        validatePropertyRange(NMAPropertyID.SPHERE_RADIUS);
        validatePropertyRange(NMAPropertyID.SPHERE_RADIUS_CHANGE);
        validatePropertyRange(NMAPropertyID.SPHERE_FLUCTUATION);
    }

    /**
     * Helper method to validate a specific property's range
     */
    private void validatePropertyRange(IPropertyID propertyID) {
        // Get the property
        GenericProperty property = PropertyController_OLD.getDefault().getProperty(propertyID);
        if (!(property instanceof QuantitativeProperty_OLD)) {
            return;
        }

        QuantitativeProperty_OLD<?> quantProperty = (QuantitativeProperty_OLD<?>) property;

        // Get the calculated range from dataset
        Range calculatedRange;
        try {
            calculatedRange = getPropertyValuesRange(quantProperty, true);
            LOG_NMA.info("Dataset calculated range for " + property.getName() + ": "
                    + calculatedRange.getLowerBound() + " to " + calculatedRange.getUpperBound());
        } catch (Exception e) {
            LOG_NMA.warn("Exception getting range for " + property.getName() + ": " + e.getMessage());
            return;
        }

        // Manually calculate range as sanity check
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        int nonZeroCount = 0;

        for (NMADataItem item : getDataItems()) {
            if (item.isVisible()) {
                double value = 0.0;

                // Get value based on property
                if (propertyID == NMAPropertyID.SPHERE_OVERLAP) {
                    value = item.getSphereOverlap();
                } else if (propertyID == NMAPropertyID.SPHERE_RADIUS) {
                    value = item.getSphereRadius();
                } else if (propertyID == NMAPropertyID.SPHERE_RADIUS_CHANGE) {
                    value = item.getSphereRadiusChange();
                } else if (propertyID == NMAPropertyID.SPHERE_FLUCTUATION) {
                    value = item.getSphereFluctuation();
                }

                if (value != 0) {
                    min = Math.min(min, value);
                    max = Math.max(max, value);
                    nonZeroCount++;
                }
            }
        }

        LOG_NMA.info("Manual check for " + property.getName() + ": "
                + (nonZeroCount > 0 ? min : "N/A") + " to "
                + (nonZeroCount > 0 ? max : "N/A")
                + " (" + nonZeroCount + " non-zero values)");

        // If our manual calculation differs significantly from calculated range, log a warning
        if (nonZeroCount > 0 && calculatedRange.getLength() == 0) {
            LOG_NMA.warn("*** POTENTIAL ISSUE: " + property.getName()
                    + " has values but calculated range is empty! ***");
        }
    }
}
