package cz.caver.nma;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.model.NMA;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.dataitem.DefaultStringDataItem;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.matrix.DefaultMatrixDataset;
import cz.caver.visualization.matrix.IMatrixDataset;
import cz.caver.visualization.properties.CategoricalProperty_OLD;
import cz.caver.visualization.properties.DatasetPropertyValues;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.PropertyValue_OLD;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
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

    private final Map<AbstractMap.SimpleEntry<List<NMA>, Vector4f>, NMADataItem> lookupSphere = new HashMap<>();

    private HashMap<String, DefaultStringDataItem> rowItems = new HashMap<>();

    private static final Log LOG_NMA = new Log(NMADataset.class);

    private final NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);

    /**
     * Constructs an empty dataset.
     */
    public NMADataset() {
        this(new ArrayList<NMADataItem>());
    }

    /**
     * Ensures all items have the required properties Add this to NMADataset
     * class
     */
    public void ensureAllItemsHaveRequiredProperties() {
        if (getDataItems().isEmpty()) {
            return;
        }

        // Get required properties once
        GenericProperty propOverlap = PropertyController_OLD.getDefault()
                .getProperty(NMAPropertyID.SPHERE_OVERLAP);
        GenericProperty propRadius = PropertyController_OLD.getDefault()
                .getProperty(NMAPropertyID.SPHERE_RADIUS);
        GenericProperty propRadiusChange = PropertyController_OLD.getDefault()
                .getProperty(NMAPropertyID.SPHERE_RADIUS_CHANGE);
        GenericProperty propFluctuation = PropertyController_OLD.getDefault()
                .getProperty(NMAPropertyID.SPHERE_FLUCTUATION);
        GenericProperty propSphereId = PropertyController_OLD.getDefault()
                .getProperty(NMAPropertyID.SPHERE_ID);

        // Process all items to ensure properties exist
        int fixedItems = 0;
        for (IDataItem_OLD item : getDataItems()) {
            if (item != null) {
                Set<GenericProperty> itemProps = item.getProperties();
                boolean modified = false;

                // Add missing properties
                if (!itemProps.contains(propOverlap)) {
                    itemProps.add(propOverlap);
                    modified = true;
                }
                if (!itemProps.contains(propRadius)) {
                    itemProps.add(propRadius);
                    modified = true;
                }
                if (!itemProps.contains(propRadiusChange)) {
                    itemProps.add(propRadiusChange);
                    modified = true;
                }
                if (!itemProps.contains(propFluctuation)) {
                    itemProps.add(propFluctuation);
                    modified = true;
                }
                if (!itemProps.contains(propSphereId)) {
                    itemProps.add(propSphereId);
                    modified = true;
                }

                if (modified) {
                    fixedItems++;
                }
            }
        }

        // Log results and update dataset properties if needed
        if (fixedItems > 0) {
            LOG_NMA.info("Added missing properties to " + fixedItems
                    + " items out of " + getDataItems().size());

            // Force update of dataset properties map
            updateDatasetProperties();
        }
    }

    /**
     * Optimized property values range calculation Add this to NMADataset class
     */
    @Override
    public Range getPropertyValuesRangeInBatches(IPropertyID propertyID, boolean visibleOnly) {
        QuantitativeProperty_OLD<? extends IDataItem_OLD> property
                = PropertyController_OLD.getDefault().getQuantitativeProperty(propertyID);

        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;

        int totalItems = data.size();
        if (totalItems == 0 || (visibleOnly && !hasVisibleItems())) {
            return new Range(0, 0);
        }

        int batchSize = Math.min(2000, totalItems / 10);

        for (int i = 0; i < totalItems; i += batchSize) {
            int end = Math.min(i + batchSize, totalItems);
            for (int j = i; j < end; j++) {
                IDataItem_OLD dataItem = data.get(j);
                if (!visibleOnly || dataItem.isVisible()) {
                    if (dataItem.getProperties().contains(property)) {
                        try {
                            double value = dataItem.getPropertyValue(property).doubleValue();
                            min = Math.min(min, value);
                            max = Math.max(max, value);
                        } catch (Exception e) {
                            // Skip on error
                        }
                    }
                }
            }
        }

        return min < max ? new Range(min, max) : new Range(0, 0);
    }

    /**
     * Recalculates SPHERE_ID property for all items based on current
     * ModeExploration context. This is needed when a dataset was created with
     * ModeExploration pointing to a different tunnel.
     *
     * @param targetTunnel The tunnel to use for sphere matching (the original
     * computation tunnel)
     */
    public void recalculateSphereIds(Tunnel targetTunnel) {
        LOG_NMA.info("Recalculating SPHERE_ID for " + getDataItems().size() + " items using tunnel: "
                + (targetTunnel != null ? targetTunnel.getName() : "null"));

        if (targetTunnel == null) {
            LOG_NMA.error("Cannot recalculate sphere IDs - target tunnel is null");
            return;
        }

        int recalculatedCount = 0;
        int failedCount = 0;

        for (NMADataItem item : getDataItems()) {
            if (item == null || item.getSphere() == null) {
                continue;
            }

            try {
                // Get structure from item's mode
                Structure structure = (item.getMode() != null) ? item.getMode().getStructure() : null;
                if (structure == null) {
                    failedCount++;
                    continue;
                }

                // ============ CRITICAL: Use the tunnel-specific method ============
                // This bypasses the active tunnel check which would fail during mismatch handling
                double sphereIdDouble = item.getSphereIdForTunnel(structure, targetTunnel);
                int sphereId = (int) sphereIdDouble;

                // Update the cached sphereId field on the item
                item.setComputedSphereIdentity(sphereId, targetTunnel.getInternalId());

                if (sphereId >= 0) {
                    recalculatedCount++;
                } else {
                    failedCount++;
                }
            } catch (Exception ex) {
                LOG_NMA.error("Error recalculating sphere ID for item " + item.getDataItemID() + ": " + ex.getMessage());
                failedCount++;
            }
        }

        LOG_NMA.info("Sphere ID recalculation complete: " + recalculatedCount + " successful, "
                + failedCount + " failed (returned -1)");

        // Update dataset properties to reflect new ranges
        updateDatasetProperties();
    }

    /**
     * Check if lookup table needs rebuilding Add this to NMADataset class
     */
    public boolean isLookupTableRebuildNeeded() {
        // Fast checks first
        if (getLookupTable() == null) {
            return true;
        }

        // Check if lookup table is empty
        if (getLookupTable().isEmpty() && !getDataItems().isEmpty()) {
            return true;
        }

        try {
            // For very large datasets, use sampling instead of checking everything
            if (getDataItems().size() > 1000) {
                // Sample ~1% of items to check lookup table integrity
                int sampleSize = Math.max(20, getDataItems().size() / 100);
                int step = getDataItems().size() / sampleSize;

                // Check a sample of row/column keys
                int samplesChecked = 0;
                int missingEntries = 0;

                for (int i = 0; i < getDataItems().size(); i += step) {
                    if (i < getDataItems().size()) {
                        NMADataItem item = (NMADataItem) getDataItems().get(i);
                        if (item.getMode() != null && item.getSphere() != null) {
                            try {
                                PropertyValue_OLD rowKey = getRowKey(item);
                                PropertyValue_OLD columnKey = getColumnKey(item);

                                if (rowKey != null && columnKey != null) {
                                    if (!getLookupTable().containsKey(rowKey)
                                            || !getLookupTable().get(rowKey).containsKey(columnKey)) {
                                        missingEntries++;
                                    }
                                }
                                samplesChecked++;
                            } catch (RuntimeException ex) {
                                // Sphere matching failed for this item - count as missing
                                LOG.info("Sphere matching failed during lookup table check: " + ex.getMessage());
                                missingEntries++;
                                samplesChecked++;
                            }
                        }
                    }
                }

                // If more than 5% of sampled entries are missing, rebuild
                return samplesChecked > 0 && missingEntries > 0
                        && ((double) missingEntries / samplesChecked) > 0.05;
            }

            // For smaller datasets, do a quick row/column count check
            int rowCount = getRowKeysSafe().size();
            int columnCount = getColumnKeysSafe().size();

            // If matrix is extremely sparse, we wouldn't expect full coverage
            // Just check if we have at least some reasonable coverage (10%)
            int expectedMinEntries = Math.max(1, (rowCount * columnCount) / 10);
            int actualEntries = getMatrixLookupSize();

            return actualEntries < expectedMinEntries;

        } catch (RuntimeException ex) {
            // If any sphere matching fails during the check, consider rebuild needed
            // This can happen during tunnel transitions when dataset has stale sphere references
            LOG.warning("Error checking lookup table validity (likely tunnel mismatch): " + ex.getMessage());
            return true; // Trigger rebuild attempt, which will also likely fail but at least won't crash rendering
        }
    }

    /**
     * Safe version of getRowKeys that handles sphere matching failures
     * gracefully
     */
    private Set<PropertyValue_OLD> getRowKeysSafe() {
        Set<PropertyValue_OLD> keys = new HashSet<>();
        for (NMADataItem item : getDataItems()) {
            try {
                PropertyValue_OLD key = getRowKey(item);
                if (key != null) {
                    keys.add(key);
                }
            } catch (RuntimeException ex) {
                // Skip items that fail sphere matching
                LOG.info("Skipping item in getRowKeysSafe due to: " + ex.getMessage());
            }
        }
        return keys;
    }

    /**
     * Safe version of getColumnKeys that handles sphere matching failures
     * gracefully
     */
    private Set<PropertyValue_OLD> getColumnKeysSafe() {
        Set<PropertyValue_OLD> keys = new HashSet<>();
        for (NMADataItem item : getDataItems()) {
            try {
                PropertyValue_OLD key = getColumnKey(item);
                if (key != null) {
                    keys.add(key);
                }
            } catch (RuntimeException ex) {
                // Skip items that fail sphere matching
                LOG.info("Skipping item in getColumnKeysSafe due to: " + ex.getMessage());
            }
        }
        return keys;
    }

    /**
     * Rebuild lookup tables with batching Add this to NMADataset class
     */
    public void rebuildLookupTables() {
        LOG_NMA.info("Rebuilding NMADataset lookup tables with " + getDataItems().size() + " items");

        // Force initialization of lookup table
        ensureLookupTableExists();

        // Clear existing lookup table
        if (lookupSphere != null) {
            lookupSphere.clear();
        }

        // Process each data item to rebuild the lookup tables
        for (NMADataItem item : getDataItems()) {
            try {
                if (item == null || item.getMode() == null) {
                    continue;
                }

                // Add to matrix lookup table
                PropertyValue_OLD rowKey = getRowKey(item);
                PropertyValue_OLD columnKey = getColumnKey(item);

                if (rowKey != null && columnKey != null) {
                    getLookupTable().put(rowKey, columnKey, item);
                }

                // Add to specialized lookup tables
                if (NMAController.getDefault().getBooleanIsSphereRadius() && item.getSphere() != null) {
                    SimpleEntry<List<NMA>, Vector4f> key = new SimpleEntry<>(
                            Collections.singletonList(item.getMode()), item.getSphere());
                    lookupSphere.put(key, item);
                }
            } catch (Exception ex) {
                LOG_NMA.error("Error adding item to lookup tables: " + ex.getMessage(), ex);
            }
        }

        LOG_NMA.info("Lookup tables rebuilt - matrix entries: " + getLookupTable().size()
                + ", primary entries: " + lookupSphere.size());
    }

    /**
     * Override updateDatasetProperties to ensure critical properties are
     * included Overrides DefaultDataset.updateDatasetProperties()
     */
    @Override
    public void updateDatasetProperties() {
        // First make sure all items have properties
        ensureAllItemsHaveRequiredProperties();

        // Clear existing properties
        this.datasetProperties.clear();

        // Initialize with required properties to avoid missing entries
        Set<GenericProperty> requiredProperties = new HashSet<>();
        requiredProperties.add(PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_ID));
        requiredProperties.add(PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_OVERLAP));
        requiredProperties.add(PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS));
        requiredProperties.add(PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS_CHANGE));
        requiredProperties.add(PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_FLUCTUATION));
        requiredProperties.add(PropertyController_OLD.getDefault().getProperty(NMAPropertyID.NMA_RANK));
        requiredProperties.add(PropertyController_OLD.getDefault().getProperty(NMAPropertyID.MODE));
        requiredProperties.add(PropertyController_OLD.getDefault().getProperty(NMAPropertyID.AMPLITUDE));

        // Add properties from actual items
        for (IDataItem_OLD item : getDataItems()) {
            if (item != null) {
                requiredProperties.addAll(item.getProperties());
            }
        }

        // Process each property
        for (GenericProperty property : requiredProperties) {
            if (property == null) {
                continue;
            }

            // Create property values container
            DatasetPropertyValues values = new DatasetPropertyValues(property);
            this.datasetProperties.put(property, values);

            try {
                // Calculate property values
                if (property instanceof QuantitativeProperty_OLD) {
                    Range range = calculatePropertyRange((QuantitativeProperty_OLD<?>) property);
                    values.range = range;
                    values.rangeFilter = new Range(range.getLowerBound(), range.getUpperBound());
                } else if (property instanceof CategoricalProperty_OLD) {
                    Set<String> catValues = getPropertyCategoricalValues(
                            (CategoricalProperty_OLD<IDataItem_OLD>) property, false);
                    values.categoricalValues = catValues;
                    values.categoricalFilter = new HashSet<>(catValues);
                }
            } catch (Exception ex) {
                LOG_NMA.warn("Error calculating property values for " + property.getName()
                        + ": " + ex.getMessage());

                // Set default values on error
                if (property instanceof QuantitativeProperty_OLD) {
                    values.range = new Range(0, 1);
                    values.rangeFilter = new Range(0, 1);
                } else if (property instanceof CategoricalProperty_OLD) {
                    values.categoricalValues = new HashSet<>();
                    values.categoricalFilter = new HashSet<>();
                }
            }
        }

        LOG_NMA.info("Updated dataset properties, total properties: " + datasetProperties.size());
    }

    /**
     * Helper to calculate property range with better error handling
     */
    private Range calculatePropertyRange(QuantitativeProperty_OLD<?> property) {
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        boolean foundValues = false;

        for (IDataItem_OLD item : getDataItems()) {
            try {
                if (item.getProperties().contains(property)) {
                    double value = item.getPropertyValue(property).doubleValue();
                    if (!Double.isNaN(value) && !Double.isInfinite(value)) {
                        min = Math.min(min, value);
                        max = Math.max(max, value);
                        foundValues = true;
                    }
                }
            } catch (Exception ex) {
                // Skip items with errors
            }
        }

        if (foundValues) {
            return new Range(min, max);
        } else {
            return property == PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_ID)
                    ? new Range(0, 31) // Special case for SPHERE_ID
                    : new Range(0, 1);  // Default range for other properties
        }
    }

    @Override
    public boolean addDataItem(NMADataItem item, boolean updateAndNotify) {
        // First call super which adds the item to data collection
        boolean result = super.addDataItem(item, updateAndNotify);

        // Update our specialized lookup maps
        if (NMAController.getDefault().getBooleanIsSphereRadius()) {
            SimpleEntry<List<NMA>, Vector4f> test = new SimpleEntry<>(Collections.singletonList(item.getMode()), item.getSphere());
            if (!lookupSphere.containsKey(test)) {
                lookupSphere.put(test, item);
            }
        }

        // CRITICALLY IMPORTANT: Ensure required properties are registered with the item
        // This happens BEFORE updateDatasetProperties in super.addDataItem executes
        ensureRequiredProperties(item);

        return result;
    }

    /**
     * Ensures all required properties are registered with an item Optimized for
     * performance when dealing with large datasets
     */
    private void ensureRequiredProperties(NMADataItem item) {
        if (item == null) {
            return;
        }

        // Get the set of properties on this item
        Set<GenericProperty> itemProps = item.getProperties();

        // Only add properties that are missing
        GenericProperty propOverlap = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_OVERLAP);
        GenericProperty propRadius = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS);
        GenericProperty propRadiusChange = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS_CHANGE);
        GenericProperty propFluctuation = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_FLUCTUATION);
        GenericProperty propSphereId = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_ID);

        // Check and add missing properties - avoid unnecessary set operations
        if (!itemProps.contains(propOverlap)) {
            itemProps.add(propOverlap);
        }
        if (!itemProps.contains(propRadius)) {
            itemProps.add(propRadius);
        }
        if (!itemProps.contains(propRadiusChange)) {
            itemProps.add(propRadiusChange);
        }
        if (!itemProps.contains(propFluctuation)) {
            itemProps.add(propFluctuation);
        }
        if (!itemProps.contains(propSphereId)) {
            itemProps.add(propSphereId);
        }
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
        // DIAGNOSTIC, strippable with the counters in NMADataItem. The superclass
        // constructor runs addDataItems, which is what triggers the matrix lookup
        // table build -- the 13-second stretch. One line here says how every
        // SPHERE_ID read in that build resolved.
        NMADataItem.logAndResetSphereIdOutcomes("lookup table build (constructor)");
    }

    @Override
    public void addDataItems(Collection<? extends NMADataItem> items) {
        super.addDataItems(items);
        NMADataItem.logAndResetSphereIdOutcomes("lookup table build (addDataItems)");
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
        if (NMAController.getDefault().getBooleanIsSphereRadius()) {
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
        return PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_ID);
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
     * Creates a row key using direct property access
     */
    private PropertyValue_OLD createRowKey(NMADataItem item) {
        if (NMAController.getDefault().getBooleanIsSphereRadius()) {
            // Using sphere ID
            double sphereId = item.getSphereId(item.getMode().getStructure());
            return new PropertyValue_OLD(sphereId);
        }
        return new PropertyValue_OLD(0d);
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

    /**
     * Opt-in flag for the manual second pass inside {@link #validatePropertyRange}.
     * <p>
     * {@code -J-Dnma.validate.ranges.manual=true} re-enables it. Default OFF.
     * <p>
     * WHY IT IS GATED RATHER THAN DELETED. The second walk exists only to recompute
     * a range that pass 1 already computed, so it can be compared and a warning
     * logged if they disagree. That warning has apparently never fired -- but if it
     * ever did it would be a genuine signal about the range machinery, so the code
     * stays. What it must not do is run unconditionally in production: it doubled
     * the cost of every validateRanges call, and validateRanges runs four times per
     * chart refresh attempt, three attempts per refresh.
     */
    private static final String VALIDATE_RANGES_MANUAL_PROPERTY = "nma.validate.ranges.manual";

    public void validateRanges() {
        // DIAGNOSTIC TIMING, strippable. validateRanges walks the whole dataset once
        // per property via getPropertyValuesRange, and the memo is typically cleared
        // just before it is called, so those passes are real work rather than cache
        // hits. This says how much.
        long startMillis = System.currentTimeMillis();
        int itemCount = getDataItems().size();

        LOG_NMA.info("Validating dataset range calculations...");

        // Check key properties
        validatePropertyRange(NMAPropertyID.SPHERE_OVERLAP);
        validatePropertyRange(NMAPropertyID.SPHERE_RADIUS);
        validatePropertyRange(NMAPropertyID.SPHERE_RADIUS_CHANGE);
        validatePropertyRange(NMAPropertyID.SPHERE_FLUCTUATION);

        LOG_NMA.info("[VALIDATE_RANGES_TIMING] " + (System.currentTimeMillis() - startMillis)
                + " ms for 4 properties x " + itemCount + " items (manual second pass "
                + (Boolean.getBoolean(VALIDATE_RANGES_MANUAL_PROPERTY) ? "ON" : "OFF") + ")");
    }

    /**
     * Verifies dataset properties map contains all required properties Adds
     * them directly if missing
     */
    private void verifyDatasetPropertiesComplete() {
        GenericProperty propSphereId = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_ID);
        GenericProperty propOverlap = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_OVERLAP);

        // Check for SPHERE_ID and SPHERE_OVERLAP specifically as these are causing issues
        if (!datasetProperties.keySet().contains(propSphereId) && !getDataItems().isEmpty()) {
            LOG_NMA.warn("SPHERE_ID property missing from datasetProperties - forcing addition");

            // Create values object and add it to map
            DatasetPropertyValues values = new DatasetPropertyValues(propSphereId);

            // Calculate range manually for this property
            double min = Double.POSITIVE_INFINITY;
            double max = Double.NEGATIVE_INFINITY;

            // Sample first 10 items max to get range quickly
            int count = Math.min(10, getDataItems().size());
            for (int i = 0; i < count; i++) {
                NMADataItem item = (NMADataItem) getDataItems().get(i);
                if (item.getMode() != null && item.getSphere() != null) {
                    // Use direct sphere ID calculation
                    double sphereId = item.getSphereId(item.getMode().getStructure());
                    if (sphereId >= 0) {  // Valid sphere ID
                        min = Math.min(min, sphereId);
                        max = Math.max(max, sphereId);
                    }
                }
            }

            // Set range for the property
            if (min < max) {
                values.range = new Range(min, max);
                values.rangeFilter = new Range(min, max);
                datasetProperties.put(propSphereId, values);
                LOG_NMA.info("Added SPHERE_ID property with range " + min + " to " + max);
            } else {
                // Default range if no valid values found
                values.range = new Range(0, 31);  // Typical number of spheres
                values.rangeFilter = new Range(0, 31);
                datasetProperties.put(propSphereId, values);
                LOG_NMA.info("Added SPHERE_ID property with default range 0 to 31");
            }
        }

        // Similar check for SPHERE_OVERLAP
        if (!datasetProperties.keySet().contains(propOverlap) && !getDataItems().isEmpty()) {
            LOG_NMA.warn("SPHERE_OVERLAP property missing from datasetProperties - forcing addition");

            // Create values object and add it to map
            DatasetPropertyValues values = new DatasetPropertyValues(propOverlap);
            values.range = new Range(0, 1);  // Default range for overlap
            values.rangeFilter = new Range(0, 1);
            datasetProperties.put(propOverlap, values);

            LOG_NMA.info("Added SPHERE_OVERLAP property with default range 0 to 1");
        }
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

        // Manually calculate range as sanity check. GATED: see
        // VALIDATE_RANGES_MANUAL_PROPERTY. This is a second full walk of the dataset
        // whose only product is the log line and warning below.
        if (!Boolean.getBoolean(VALIDATE_RANGES_MANUAL_PROPERTY)) {
            return;
        }

        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        int nonZeroCount = 0;

        for (NMADataItem item : getDataItems()) {
            if (item.isVisible()) {
                double value = 0.0;

                // Get value based on property. Overlap goes through the display
                // accessor so this sanity check compares like for like against the
                // calculated range above, which follows the display variant.
                if (propertyID == NMAPropertyID.SPHERE_OVERLAP) {
                    value = item.getSphereOverlapDisplayed();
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
