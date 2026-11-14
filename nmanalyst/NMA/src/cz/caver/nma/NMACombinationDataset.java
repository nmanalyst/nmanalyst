package cz.caver.nma;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.dataitem.DefaultStringDataItem;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.DefaultDataset;
import cz.caver.visualization.properties.DatasetPropertyValues;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.PropertyValue_OLD;

import java.util.*;
import org.jfree.data.Range;

/**
 * Dataset implementation for mode combinations with enhanced performance and
 * lookup table management
 *
 * @author pierreb
 */
public class NMACombinationDataset extends NMADataset {

    private static final Log LOG = new Log(Functions.class);
    private Map<String, DefaultStringDataItem> rowItems = new HashMap<>();
    private Map<String, NMACombination> combinationCache = new HashMap<>();

    /**
     * Published by {@link #getColumnKeys()} on every sort, read by the plot.
     * Volatile because the sort runs on whichever thread triggered the draw.
     */
    private volatile GateOrdering gateOrdering = null;

    /**
     * Constructs an empty combination dataset.
     */
    public NMACombinationDataset() {
        super();
    }

    /**
     * Constructs a new dataset from a specified collection of data items.
     *
     * @param data the collection of data items to store
     */
    public NMACombinationDataset(Collection<NMADataItem> data) {
        super(data);
        // Ensure lookup tables are properly built
        rebuildLookupTables();
    }

    /**
     * Add to NMACombinationDataset class Override addDataItems to ensure
     * properties are correctly initialized
     */
    @Override
    public void addDataItems(Collection<? extends NMADataItem> items) {
        // Call super implementation first
        super.addDataItems(items);

        // Now ensure dataset properties are properly populated
        if (!items.isEmpty()) {
            LOG.info("Ensuring dataset properties after adding " + items.size() + " items");

            // First ensure items have required properties
            ensureAllItemsHaveRequiredProperties();

            // Then force property value initialization
            forcePropertyValueUpdate();

            // Finally update dataset properties map
            updateDatasetProperties();

            // Also force lookup table rebuild
            rebuildLookupTables();
        }
    }

    /**
     * Enhanced version of forcePropertyValueUpdate to handle property
     * initialization
     */
    public void forcePropertyValueUpdate() {
        LOG.info("Initializing combination dataset property values");

        // Get required properties
        GenericProperty propOverlap = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_OVERLAP);
        GenericProperty propRadius = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS);
        GenericProperty propRadiusChange = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS_CHANGE);
        GenericProperty propFluctuation = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_FLUCTUATION);
        GenericProperty propSphereId = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_ID);

        // First create item-based property map to compute proper ranges
        Map<GenericProperty, Range> propertyRanges = new HashMap<>();

        // Process all items to gather ranges
        int itemsWithValues = 0;
        int processedItems = 0;

        for (NMADataItem item : getDataItems()) {
            try {
                // Only process items with valid data
                if (item.getSphere() == null) {
                    continue;
                }

                // Process properties in batches to maintain performance
                processedItems++;

                // Use direct property access which is more reliable.
                // Overlap goes through the display accessor: this builds the CNMV
                // colour range, so it must track the same variant the cells paint.
                double overlapValue = item.getSphereOverlapDisplayed();
                double radiusValue = item.getSphereRadius();
                double radiusChangeValue = item.getSphereRadiusChange();
                double fluctuationValue = item.getSphereFluctuation();
                double sphereIdValue = item.getSphereId(item.getMode().getStructure());

                // Only count items with actual values
                if (overlapValue > 0 || radiusValue > 0 || Math.abs(radiusChangeValue) > 0 || fluctuationValue > 0) {
                    itemsWithValues++;

                    // Update ranges for each property
                    updatePropertyRange(propertyRanges, propOverlap, overlapValue);
                    updatePropertyRange(propertyRanges, propRadius, radiusValue);
                    updatePropertyRange(propertyRanges, propRadiusChange, radiusChangeValue);
                    updatePropertyRange(propertyRanges, propFluctuation, fluctuationValue);
                    updatePropertyRange(propertyRanges, propSphereId, sphereIdValue);
                }

                // Log progress for large datasets
                if (processedItems % 100 == 0) {
                    LOG.debug("Processed " + processedItems + " items for property ranges");
                }
            } catch (Exception ex) {
                // Skip problematic items
            }
        }

        LOG.info("Found " + itemsWithValues + " items with valid values out of " + processedItems);

        // Now force datasetProperties to include all required properties with correct ranges
        if (datasetProperties == null) {
            LOG.warn("datasetProperties is null - creating new map");
            try {
                // Use reflection to access the private field if needed
                java.lang.reflect.Field field = DefaultDataset.class.getDeclaredField("datasetProperties");
                field.setAccessible(true);
                field.set(this, new TreeMap<>());
            } catch (Exception ex) {
                LOG.error("Error creating datasetProperties: " + ex.getMessage());
                return;
            }
        }

        // ============ FIX 2d: Use actual computed ranges, not hardcoded defaults ============
        // Hardcoded Range(0,1) for overlap masked values >1.0 and caused chart rendering
        // artifacts. Now we only fall back to defaults if NO data items had valid values.
        // After Fix 1 (amplitude normalization), overlap should naturally stay near [0,1],
        // but we should never assume that — let the data speak.
        ensurePropertyInMap(propOverlap, propertyRanges.containsKey(propOverlap)
                ? propertyRanges.get(propOverlap)
                : new Range(0, 1));
        ensurePropertyInMap(propRadius, propertyRanges.containsKey(propRadius)
                ? propertyRanges.get(propRadius)
                : new Range(0, 2));
        ensurePropertyInMap(propRadiusChange, propertyRanges.containsKey(propRadiusChange)
                ? propertyRanges.get(propRadiusChange)
                : new Range(-1, 1));
        ensurePropertyInMap(propFluctuation, propertyRanges.containsKey(propFluctuation)
                ? propertyRanges.get(propFluctuation)
                : new Range(0, 1));
        ensurePropertyInMap(propSphereId, propertyRanges.containsKey(propSphereId)
                ? propertyRanges.get(propSphereId)
                : new Range(0, 31));

        // Log actual vs default ranges for diagnostic purposes
        for (Map.Entry<GenericProperty, Range> entry : propertyRanges.entrySet()) {
            LOG.info("CNMV actual data range for " + entry.getKey().getName()
                    + ": [" + entry.getValue().getLowerBound()
                    + ", " + entry.getValue().getUpperBound() + "]");
        }
    }

    /**
     * Helper method to update a property range
     */
    private void updatePropertyRange(Map<GenericProperty, Range> ranges, GenericProperty property, double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return;
        }

        Range currentRange = ranges.get(property);
        if (currentRange == null) {
            ranges.put(property, new Range(value, value));
        } else {
            double min = Math.min(currentRange.getLowerBound(), value);
            double max = Math.max(currentRange.getUpperBound(), value);
            ranges.put(property, new Range(min, max));
        }
    }

    /**
     * Ensures a property is registered in datasetProperties with proper values
     */
    private void ensurePropertyInMap(GenericProperty property, Range range) {
        try {
            // Special handling for range validation
            if (range.getLowerBound() >= range.getUpperBound()) {
                // Invalid range - expand slightly
                double value = range.getLowerBound();
                range = new Range(value * 0.9, value * 1.1);

                // Ensure range is never zero-length
                if (range.getLength() == 0) {
                    range = new Range(0, 1);
                }
            }

            // Create property values
            DatasetPropertyValues values = new DatasetPropertyValues(property);
            values.range = range;
            values.rangeFilter = new Range(range.getLowerBound(), range.getUpperBound());

            // Add to dataset properties
            datasetProperties.put(property, values);

            LOG.info("Added " + property.getName() + " to dataset with range: "
                    + range.getLowerBound() + " to " + range.getUpperBound());
        } catch (Exception ex) {
            LOG.warn("Error adding property to dataset: " + ex.getMessage());
        }
    }

    @Override
    public boolean addDataItem(NMADataItem item, boolean updateAndNotify) {
        // First call super which adds the item to data collection
        boolean result = super.addDataItem(item, updateAndNotify);

        // Ensure required properties are registered with the item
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
        GenericProperty propPhase = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.PHASE);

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
        if (!itemProps.contains(propPhase)) {
            itemProps.add(propPhase);
        }
    }

    @Override
    public void rebuildLookupTables() {
        LOG.info("Rebuilding combination dataset lookup tables");

        // Rebuild our specialized caches
        combinationCache.clear();
        rowItems.clear();

        // Call super implementation which rebuilds the main lookup tables
        super.rebuildLookupTables();

        // Additional validation for combination-specific properties
        validateDatasetPropertiesComplete();

        LOG.info("Combination dataset lookup tables rebuilt with "
                + getMatrixLookupSize() + " matrix entries");
    }

    /**
     * Verifies dataset properties include combination-specific properties
     */
    private void validateDatasetPropertiesComplete() {
        GenericProperty propPhase = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.PHASE);
        GenericProperty propSphereId = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_ID);

        // Check for critical properties
        if (!datasetProperties.keySet().contains(propPhase) && !getDataItems().isEmpty()) {
            LOG.warn("PHASE property missing from datasetProperties - forcing addition");

            // Create values object and add it to map
            DatasetPropertyValues values = new DatasetPropertyValues(propPhase);
            values.range = new Range(-1, 1);  // Default range for phase
            values.rangeFilter = new Range(-1, 1);
            datasetProperties.put(propPhase, values);

            LOG.info("Added PHASE property with default range -1 to 1");
        }

        // Similar check for SPHERE_ID
        if (!datasetProperties.keySet().contains(propSphereId) && !getDataItems().isEmpty()) {
            LOG.warn("SPHERE_ID property missing from datasetProperties - forcing addition");

            // Create values object and add it to map
            DatasetPropertyValues values = new DatasetPropertyValues(propSphereId);
            values.range = new Range(0, 31);  // Typical number of spheres
            values.rangeFilter = new Range(0, 31);
            datasetProperties.put(propSphereId, values);

            LOG.info("Added SPHERE_ID property with default range 0 to 31");
        }
    }

    @Override
    public GenericProperty getXProperty() {
        return PropertyController_OLD.getDefault().getProperty(NMAPropertyID.PHASE);
    }

    @Override
    public GenericProperty getYProperty() {
        return PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_ID);
    }

    @Override
    public GenericProperty getZProperty() {
        NMAController controller = NMAController.getDefault();
        return controller.getSelGenericPropCombinedByStruct(controller.getSelectedStructure());
    }

    @Override
    public IDataItem_OLD getColumnKeyDataItem(PropertyValue_OLD value) {
        Structure structure = NMAController.getDefault().getSelectedStructure();
        if (structure == null) {
            return super.getColumnKeyDataItem(value);
        }

        // Check cache first for performance
        String valueStr = value.stringValue();
        if (combinationCache.containsKey(valueStr)) {
            return combinationCache.get(valueStr);
        }

        // Not in cache, look up in NMA combinations
        List<NMACombination> selectedNMACombinationList = NMAController.getNMACombinationListByStruct(structure);
        if (selectedNMACombinationList != null) {
            for (NMACombination modeComb : selectedNMACombinationList) {
                List<Integer> returnList = new ArrayList<>();
                Iterator<NMA> it2 = modeComb.getNmaSet().iterator();
                Iterator<Float> it3 = modeComb.getPhases().iterator();
                while (it2.hasNext() && it3.hasNext()) {
                    if (Math.signum(it3.next()) == -1) {
                        returnList.add(-1 * (it2.next().getNumber() + 1));
                    } else {
                        returnList.add(it2.next().getNumber() + 1);
                    }
                }
                if (String.format("%s", returnList.toString()).equals(valueStr)) {
                    // Store in cache for future lookups
                    combinationCache.put(valueStr, modeComb);
                    return modeComb;
                }
            }
        }

        // Not found, use default behavior
        return super.getColumnKeyDataItem(value);
    }

    @Override
    public IDataItem_OLD getRowKeyDataItem(PropertyValue_OLD value) {
        // Cache row items for efficiency
        String valueStr = value.stringValue();
        if (!rowItems.containsKey(valueStr)) {
            rowItems.put(valueStr, new DefaultStringDataItem(valueStr));
        }
        return rowItems.get(valueStr);
    }

    @Override
    public NMADataItem getPair(PropertyValue_OLD rowKey, PropertyValue_OLD columnKey) {
        if (getLookupTable() == null) {
            LOG.warn("getPair: Lookup table is null - rebuilding");
            rebuildLookupTables();
            if (getLookupTable() == null) {
                return null;
            }
        }

        NMADataItem result = super.getPair(rowKey, columnKey);

        if (result == null) {
            // Check if row exists
            Map<PropertyValue_OLD, NMADataItem> rowMap = getLookupTable().get(rowKey);
            if (rowMap == null) {
                LOG.debug("getPair MISS: rowKey not found. rowKey=" + rowKey.stringValue()
                        + " (double=" + rowKey.doubleValue() + ", hash=" + rowKey.hashCode() + ")"
                        + ". Available row keys: " + getLookupTable().keySet().size());
            } else {
                LOG.debug("getPair MISS: columnKey not found in row. columnKey=" + columnKey.stringValue()
                        + " (double=" + columnKey.doubleValue() + ", hash=" + columnKey.hashCode() + ")"
                        + ". Row has " + rowMap.size() + " columns. "
                        + "First 3 stored column keys: " + rowMap.keySet().stream()
                                .limit(3)
                                .map(k -> k.stringValue() + "(d=" + k.doubleValue() + ",h=" + k.hashCode() + ")")
                                .collect(java.util.stream.Collectors.joining(", ")));
            }
        }

        return result;
    }

    /**
     * Ensures all items in dataset have required properties
     */
    @Override
    public void ensureAllItemsHaveRequiredProperties() {
        if (getDataItems().isEmpty()) {
            return;
        }

        // Get required properties once
        GenericProperty propOverlap = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_OVERLAP);
        GenericProperty propRadius = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS);
        GenericProperty propRadiusChange = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS_CHANGE);
        GenericProperty propFluctuation = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_FLUCTUATION);
        GenericProperty propSphereId = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_ID);
        GenericProperty propPhase = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.PHASE);

        // Process items in small batches for better performance
        int batchSize = 100;
        int processedCount = 0;
        int fixedItems = 0;

        for (int i = 0; i < getDataItems().size(); i += batchSize) {
            int end = Math.min(i + batchSize, getDataItems().size());

            for (int j = i; j < end; j++) {
                IDataItem_OLD item = getDataItems().get(j);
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
                    if (!itemProps.contains(propPhase)) {
                        itemProps.add(propPhase);
                        modified = true;
                    }

                    if (modified) {
                        fixedItems++;
                    }
                }

                processedCount++;
            }
        }

        // Only log if any items were fixed
        if (fixedItems > 0) {
            LOG.info("Added missing properties to " + fixedItems + " items out of " + processedCount);

            // Force update of dataset properties map
            updateDatasetProperties();
        }
    }

    @Override
    public void updateDatasetProperties() {
        // First ensure all items have required properties
        ensureAllItemsHaveRequiredProperties();

        // Then call super to update the datasetProperties map
        super.updateDatasetProperties();

        // Verify critical properties were added to the map
        validateDatasetPropertiesComplete();
    }

    /**
     * {@inheritDoc}
     * <p>
     * Overridden to return column keys ordered by the binary value of each
     * combination's phase pattern, so that the Combined NMA view renders its
     * columns in a stable, meaningful order across runs.
     * <p>
     * The base implementation in {@link NMADataset} collects keys from a
     * {@code HashSet} and sorts combinations by {@code doubleValue()}, which is
     * not meaningful for the categorical string values produced by
     * {@code ModePhaseProperty}. The result is an effectively random, unstable
     * order.
     * <p>
     * Here we preserve the base implementation's key collection (so that
     * visibility filtering and other dataset behaviour are unchanged) and only
     * replace the ordering: keys are sorted by the binary-packed phase pattern
     * of the {@link NMACombination} they represent, treating negative phases as
     * 0 and positive phases as 1, with the most significant bit corresponding
     * to the first mode in the combination's {@code NmaSet}.
     * <p>
     * Combinations whose {@link NMACombination} cannot be resolved (e.g. the
     * active combination list has not yet been set for the current structure)
     * fall back to the end of the returned list, preserving their relative
     * order from {@code super.getColumnKeys()}. This mirrors the defensive
     * behaviour of {@link #getColumnKeyDataItem} which also falls back to the
     * superclass result when a combination can't be resolved.
     *
     * @return column keys ordered by binary phase value
     */
    @Override
    public List<PropertyValue_OLD> getColumnKeys() {
        List<PropertyValue_OLD> keys = super.getColumnKeys();
        if (keys == null || keys.size() < 2) {
            gateOrdering = null;
            return keys;
        }

        // Sort by binary phase value. Unresolved combinations (null) sort last
        // so they remain visible but grouped together.
        keys.sort(Comparator.comparingInt((PropertyValue_OLD k) -> {
            IDataItem_OLD item = getColumnKeyDataItem(k);
            if (item instanceof NMACombination) {
                return binaryPhaseValue((NMACombination) item);
            }
            return Integer.MAX_VALUE;
        }));

        // Gate-opening order, when the user asked for it AND a table vouches for
        // this exact chart. Both halves resolved ONCE here, never per comparison.
        applyGateOpeningOrder(keys);

        return keys;
    }

    /**
     * Reorders {@code keys} by gate opening and publishes the per-column rows the
     * plot draws from, or leaves both untouched.
     *
     * <p>ONE RESOLUTION, TWO CONSUMERS. The order and the rank cap / honesty
     * marks come from this single pass: the plot reads {@link #getGateOrdering()}
     * positionally against the list returned by {@link #getColumnKeys()} and
     * performs no lookup of its own. Colour therefore cannot describe a different
     * column from the one it sits above.</p>
     *
     * <p>THE READ-TIME PROVENANCE CHECK. The controller's table is cleared on the
     * combinations lifecycle, not on mode change, so a user who changes modes
     * after a scan still has a stale table in hand. Every read compares the
     * structure name, tunnel name, tunnel CAVER id and the ORDERED unsigned mode
     * vector before trusting a row; any mismatch leaves the binary-phase order in
     * place and draws nothing. That is stronger than clearing, because it also
     * catches a mode set that changed without an event.</p>
     */
    private void applyGateOpeningOrder(List<PropertyValue_OLD> keys) {
        gateOrdering = null;

        NMAController controller = NMAController.getDefault();
        if (controller == null || !controller.isCnmvOrderByGateOpening()) {
            return;
        }
        Structure structure = controller.getSelectedStructure();
        if (structure == null) {
            return;
        }
        GateScanTable table = controller.getGateScanTableByStruct(structure);
        if (table == null) {
            return;
        }

        // Any column carries the mode set; they all share one within a chart.
        NMACombination sample = null;
        for (PropertyValue_OLD k : keys) {
            IDataItem_OLD item = getColumnKeyDataItem(k);
            if (item instanceof NMACombination) {
                sample = (NMACombination) item;
                break;
            }
        }
        if (!provenanceMatches(table, structure, controller.getActiveTunnelByStruct(structure), sample)) {
            return;
        }

        // One key build and one map get per column.
        final Map<PropertyValue_OLD, StorableGateScanRow> rowByKey = new IdentityHashMap<>();
        final Map<PropertyValue_OLD, Boolean> foldedByKey = new IdentityHashMap<>();
        for (PropertyValue_OLD k : keys) {
            IDataItem_OLD item = getColumnKeyDataItem(k);
            if (!(item instanceof NMACombination)) {
                continue;
            }
            NMACombination combo = (NMACombination) item;
            rowByKey.put(k, table.getRow(GateScanTable.foldedKey(combo)));
            foldedByKey.put(k, GateScanTable.isFolded(combo));
        }

        // Rank by gateRadius descending, the same key the batch ranked by when
        // it stamped the table, so the chart order equals the table's own order.
        // Columns with no clean in-window row sort last, as unresolved columns
        // already do under the binary-phase order. Ties (T63): of two sign twins
        // (one row: one key, one opening) the twin whose lowest mode number is
        // positive first, as the paper names combinations; any other tie by
        // ascending signed mode list, the same at every start.
        keys.sort((a, b) -> {
            int byScore = Double.compare(scoreOf(rowByKey.get(b)), scoreOf(rowByKey.get(a)));
            if (byScore != 0) {
                return byScore;
            }
            IDataItem_OLD ia = getColumnKeyDataItem(a);
            IDataItem_OLD ib = getColumnKeyDataItem(b);
            if (!(ia instanceof NMACombination) || !(ib instanceof NMACombination)) {
                return Boolean.compare(!(ia instanceof NMACombination), !(ib instanceof NMACombination));
            }
            List<Integer> sa = signedModes((NMACombination) ia);
            List<Integer> sb = signedModes((NMACombination) ib);
            StorableGateScanRow ra = rowByKey.get(a);
            if (ra != null && ra == rowByKey.get(b) && !sa.isEmpty() && !sb.isEmpty() && (sa.get(0) > 0) != (sb.get(0) > 0)) {
                return sa.get(0) > 0 ? -1 : 1;
            }
            for (int i = 0; i < Math.min(sa.size(), sb.size()); i++) {
                int bySign = Integer.compare(sa.get(i), sb.get(i));
                if (bySign != 0) {
                    return bySign;
                }
            }
            return Integer.compare(sa.size(), sb.size());
        });

        List<GateColumn> columns = new ArrayList<>(keys.size());
        double minOpening = Double.POSITIVE_INFINITY;
        double maxOpening = Double.NEGATIVE_INFINITY;
        for (PropertyValue_OLD k : keys) {
            StorableGateScanRow row = rowByKey.get(k);
            boolean folded = Boolean.TRUE.equals(foldedByKey.get(k));
            columns.add(new GateColumn(row, folded));
            if (row != null && Boolean.TRUE.equals(row.cleanInWindow) && row.openingPct != null) {
                minOpening = Math.min(minOpening, row.openingPct);
                maxOpening = Math.max(maxOpening, row.openingPct);
            }
        }
        int gateSphereIndex = table.getProvenance().gateSphereIndex == null
                ? -1 : table.getProvenance().gateSphereIndex;
        gateOrdering = new GateOrdering(gateSphereIndex, columns, minOpening, maxOpening);
    }

    /**
     * A column's modes in ascending mode number, each signed by its phase (its phase paired with its mode by position in
     * the combination, as binaryPhaseValue pairs them): the order T63 breaks the gate ranking's ties by.
     */
    static List<Integer> signedModes(NMACombination combination) {
        List<NMA> modes = new ArrayList<>(combination.getNmaSet());
        List<Float> phases = combination.getPhases();
        List<int[]> pairs = new ArrayList<>(modes.size());
        for (int i = 0; i < modes.size(); i++) {
            Float phase = phases != null && i < phases.size() ? phases.get(i) : null;
            boolean positive = phase != null && !Float.isNaN(phase) && phase >= 0f;
            pairs.add(new int[]{modes.get(i).getNumber(), positive ? 1 : -1});
        }
        pairs.sort(Comparator.comparingInt(x -> x[0]));
        List<Integer> signed = new ArrayList<>(pairs.size());
        for (int[] x : pairs) {
            signed.add(x[0] * x[1]);
        }
        return signed;
    }

    /** Ranking key: the row's gate radius, or -1 for "no clean in-window peak". */
    private static double scoreOf(StorableGateScanRow row) {
        if (row == null || !Boolean.TRUE.equals(row.cleanInWindow) || row.gateRadius == null) {
            return -1.0;
        }
        return row.gateRadius;
    }

    /**
     * Whether the table describes THIS chart: same structure, same tunnel, same
     * mode set in the same order. Deliberately does not consult the tunnel's
     * internalId, which is a per-session counter and is not persisted.
     */
    static boolean provenanceMatches(GateScanTable table, Structure structure,
            Tunnel tunnel, NMACombination sample) {
        if (table == null || structure == null) {
            return false;
        }
        StorableGateScanProvenance prov = table.getProvenance();
        if (prov == null || sample == null || sample.getNmaSet() == null) {
            return false;
        }
        if (!Objects.equals(structure.getName(), prov.structure)) {
            return false;
        }
        if (tunnel == null || prov.tunnelName == null || prov.tunnelCaverId == null
                || !prov.tunnelName.equals(tunnel.getName())
                || prov.tunnelCaverId != tunnel.getId()) {
            return false;
        }
        // a table restored with its tunnel: that tunnel only, not one of another set of the same name and id
        if (table.getTunnel() != null && table.getTunnel() != tunnel) {
            return false;
        }
        if (prov.modes == null || prov.modes.size() != sample.getNmaSet().size()) {
            return false;
        }
        // Ordered, unsigned, 1-based — exactly the display vector the batch stamped.
        int i = 0;
        for (NMA mode : sample.getNmaSet()) {
            Integer expected = prov.modes.get(i++);
            if (expected == null || expected != mode.getNumber() + 1) {
                return false;
            }
        }
        // the signs (apply 97 B2-1): the rows are named by the signs of the modes the table was made with, so modes with
        // the other sign at a stored row would read rows of other combinations; the table is not read, and why is said
        // once per table (a repaint reads it on every column)
        if (prov.modeSignature != null && prov.modeSignature.size() == prov.modes.size()) {
            List<Integer> turned = new ArrayList<>();
            int j = 0;
            for (NMA mode : sample.getNmaSet()) {
                Integer signature = prov.modeSignature.get(j++);
                if (signature != null && !StorableGateScanProvenance.signAgrees(signature, mode)) {
                    turned.add(mode.getNumber() + 1);
                }
            }
            if (!turned.isEmpty()) {
                if (SIGN_REPORTED.add(table)) {
                    cz.caver.nma.ReasonLog.info("The gate-scan table of " + structure.getName() + " is not shown: modes "
                            + turned + " now have the other sign than the modes it was ranked with, so its rows would name"
                            + " other combinations. Rank by gate opening again.");
                }
                return false;
            }
        }
        return true;
    }

    /** The tables whose sign mismatch has been said (apply 97 B2-1): once each. */
    private static final Set<GateScanTable> SIGN_REPORTED = Collections.synchronizedSet(
            Collections.newSetFromMap(new WeakHashMap<GateScanTable, Boolean>()));

    /**
     * The per-sort gate resolution, aligned positionally with the list
     * {@link #getColumnKeys()} last returned. Null when the ranking is off, no
     * table is held, or the provenance does not match — the three cases in which
     * the chart must look exactly as it did before Stage 2.
     */
    public GateOrdering getGateOrdering() {
        return gateOrdering;
    }

    /** One column's gate-scan row and its fold state. */
    public static final class GateColumn {

        /** The table row, or null when this column has no clean in-window peak. */
        public final StorableGateScanRow row;
        /** True when the column is the mirror half; {@code peakCoeff} displays negated. */
        public final boolean folded;

        GateColumn(StorableGateScanRow row, boolean folded) {
            this.row = row;
            this.folded = folded;
        }

        /** The displayed peak coefficient, sign-flipped for a folded column. */
        public Double displayPeakCoeff() {
            if (row == null || row.peakCoeff == null) {
                return null;
            }
            return folded ? -row.peakCoeff : row.peakCoeff;
        }

        public boolean hasCleanPeak() {
            return row != null && Boolean.TRUE.equals(row.cleanInWindow);
        }
    }

    /** The whole per-sort resolution the plot draws from. */
    public static final class GateOrdering {

        /** The sphere index the table measured, from provenance; -1 when absent. */
        public final int gateSphereIndex;
        /** One entry per column, in the order {@code getColumnKeys()} returned. */
        public final List<GateColumn> columns;
        public final double minOpening;
        public final double maxOpening;

        GateOrdering(int gateSphereIndex, List<GateColumn> columns,
                double minOpening, double maxOpening) {
            this.gateSphereIndex = gateSphereIndex;
            this.columns = Collections.unmodifiableList(columns);
            this.minOpening = minOpening;
            this.maxOpening = maxOpening;
        }

        /** 0 (palest) to 1 (deepest) for the rank cap; 0 when the span is degenerate. */
        public double normalisedOpening(GateColumn column) {
            if (column == null || !column.hasCleanPeak() || column.row.openingPct == null) {
                return Double.NaN;
            }
            if (!(maxOpening > minOpening)) {
                return 1.0;
            }
            return (column.row.openingPct - minOpening) / (maxOpening - minOpening);
        }
    }

    /**
     * Packs an {@link NMACombination}'s phase pattern into an integer, MSB
     * first. Negative phases map to bit 0, non-negative (zero or positive) to
     * bit 1.
     * <p>
     * The method is tolerant of unusual states: a null combination or empty
     * phase list returns {@code Integer.MAX_VALUE}, which places such entries
     * at the end of any ascending sort. Phases beyond 32 modes are ignored —
     * the combined chart is capped at 6 modes (64 combinations) elsewhere in
     * the controller, so this limit is not a practical concern.
     *
     * @param combination the combination whose phases to pack; may be null
     * @return the packed binary value, or {@code Integer.MAX_VALUE} on
     * unresolved / missing input
     */
    private static int binaryPhaseValue(NMACombination combination) {
        if (combination == null) {
            return Integer.MAX_VALUE;
        }
        List<Float> phases = combination.getPhases();
        if (phases == null || phases.isEmpty()) {
            return Integer.MAX_VALUE;
        }

        int value = 0;
        int limit = Math.min(phases.size(), 31);
        for (int i = 0; i < limit; i++) {
            Float phase = phases.get(i);
            // Treat null or NaN phases as negative, for safety.
            boolean isPositive = phase != null && !Float.isNaN(phase) && phase >= 0f;
            value = (value << 1) | (isPositive ? 1 : 0);
        }
        return value;
    }

    /**
     * Add to NMACombinationDataset class Ensures all required properties have
     * valid values
     */
    private void ensurePropertyValues() {
        if (getDataItems().isEmpty()) {
            return;
        }

        // Get required properties
        GenericProperty propOverlap = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_OVERLAP);
        GenericProperty propRadius = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS);
        GenericProperty propRadiusChange = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS_CHANGE);
        GenericProperty propFluctuation = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_FLUCTUATION);

        // Verify we have real values for these properties
        boolean hasOverlapValues = false;
        boolean hasRadiusValues = false;

        // Sample a few items to check values
        for (int i = 0; i < Math.min(5, getDataItems().size()); i++) {
            if (getDataItems().get(i) instanceof NMADataItem) {
                NMADataItem item = (NMADataItem) getDataItems().get(i);

                if (item.getSphereOverlap() > 0) {
                    hasOverlapValues = true;
                }
                if (item.getSphereRadius() > 0) {
                    hasRadiusValues = true;
                }

                // If we already found values, no need to check more
                if (hasOverlapValues && hasRadiusValues) {
                    break;
                }
            }
        }

        // If missing values, forcibly update the dataset properties
        if (!hasOverlapValues || !hasRadiusValues) {
            LOG.info("Missing property values detected, forcing values update");
            forcePropertyValueUpdate();
        }
    }

    public boolean validateAndRepair() {
        boolean isValid = true;

        // Check lookup table
        if (getLookupTable() == null) {
            LOG.warn("Combination dataset has null lookup table - rebuilding");
            rebuildLookupTables();
            isValid = false;
        }

        // Check for missing properties
        for (NMADataItem item : getDataItems()) {
            Set<GenericProperty> itemProps = item.getProperties();
            if (!itemProps.contains(PropertyController_OLD.getDefault().getProperty(NMAPropertyID.PHASE))
                    || !itemProps.contains(PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_ID))) {
                isValid = false;
                break;
            }
        }

        if (!isValid) {
            LOG.info("Repairing combination dataset with " + getDataItems().size() + " items");
            ensureAllItemsHaveRequiredProperties();
            rebuildLookupTables();
        }

        // Also check property values
        ensurePropertyValues();

        return isValid;
    }
}
