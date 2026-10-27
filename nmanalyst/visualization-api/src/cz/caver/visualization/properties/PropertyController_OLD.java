package cz.caver.visualization.properties;

import cz.visitlab.core.controller.AbstractController;
import cz.caver.visualization.properties.basic.*;
import cz.caver.visualization.properties.spatial.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.*;
import java.util.logging.Logger;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.visitlab.core.assertion.Assert;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.PropertyID;
import cz.visitlab.visualization.properties.SpecialPropertyID;

/**
 * Enhanced PropertyController_OLD with thread safety and performance
 * optimizations.
 */
@ServiceProvider(service = PropertyController_OLD.class)
public class PropertyController_OLD extends AbstractController {

    private static final Logger LOG = Logger.getLogger(PropertyController_OLD.class.getName());

    // Thread-safe cache for frequently accessed properties
    private final ConcurrentHashMap<IPropertyID, GenericProperty> propertyCache = new ConcurrentHashMap<>();

    // Read-write lock for controlling access to registered properties
    private final ReentrantReadWriteLock rwLock = new ReentrantReadWriteLock();
    private final Lock readLock = rwLock.readLock();
    private final Lock writeLock = rwLock.writeLock();

    // Performance monitoring
    private final AtomicLong totalLookups = new AtomicLong(0);
    private final AtomicLong threadLocalHits = new AtomicLong(0);
    private final AtomicLong concurrentCacheHits = new AtomicLong(0);
    private final AtomicLong registeredPropertyLookups = new AtomicLong(0);
    private static final int STATS_LOGGING_THRESHOLD = 10000;

    // Thread-local caching to maximize performance within rendering threads
    private static final ThreadLocal<Map<IPropertyID, GenericProperty>> threadLocalCache
            = ThreadLocal.withInitial(HashMap::new);

    // Collection of all thread-local caches for statistics
    private final Set<Map<IPropertyID, GenericProperty>> threadLocalCacheStats
            = Collections.newSetFromMap(new ConcurrentHashMap<>());

    /**
     * The list of all registered properties.
     */
    protected final HashMap<IPropertyID, GenericProperty> registeredProperties = new HashMap<>();

    /**
     * Singleton instance cache to avoid repeated lookups
     */
    private static volatile PropertyController_OLD instance = null;

    /**
     * Returns the instance of this controller using the default lookup API with
     * caching.
     *
     * @return the instance of this controller
     */
    public static PropertyController_OLD getDefault() {
        if (instance == null) {
            synchronized (PropertyController_OLD.class) {
                if (instance == null) {
                    instance = Lookup.getDefault().lookup(PropertyController_OLD.class);
                }
            }
        }
        return instance;
    }

    /**
     * Constructs a new controller and register all default properties.
     */
    public PropertyController_OLD() {
        initializeDefaultProperties();
    }

    /**
     * Initialize default properties with proper locking
     */
    private void initializeDefaultProperties() {
        writeLock.lock();
        try {
            // SPECIAL PROPERTIES
            registerPropertyInternal(SpecialPropertyID.ID, new DataItemIDProperty());

            // GENERAL
            registerPropertyInternal(PropertyID.ALPHABETICAL, new AlphabeticalProperty());
            registerPropertyInternal(PropertyID.TIME, new TimeProperty());
            registerPropertyInternal(PropertyID.AREA, new AreaProperty());
            registerPropertyInternal(PropertyID.POSITION_X, new PositionXProperty());
            registerPropertyInternal(PropertyID.POSITION_Y, new PositionYProperty());
            registerPropertyInternal(PropertyID.POSITION_Z, new PositionZProperty());

            // RESIDUE AND ATOMS
            registerPropertyInternal(PropertyID.HYDROPHOBICITY, new HydrophobicityProperty());
            registerPropertyInternal(PropertyID.CHARGE, new ChargeProperty());
            registerPropertyInternal(PropertyID.DONORS_ACCEPTORS, new DonorAcceptorProperty());
            registerPropertyInternal(PropertyID.RESIDUE_SEQUENCE_NUMBER, new ResidueSequenceProperty());
            registerPropertyInternal(PropertyID.RESIDUE_SEQUENCE_CHAIN_NUMBER, new ResidueSequenceChainProperty());
            registerPropertyInternal(PropertyID.ATOM_ELEMENT, new AtomElementProperty());
            registerPropertyInternal(PropertyID.ATOM_RESIDUE_ID, new AtomResidueIDProperty());

            // OTHER
            registerPropertyInternal(PropertyID.NUMBER_OF_MERGED_ITEMS, new MergedItemsCountProperty());

            // Pre-populate cache with commonly used properties
            propertyCache.putAll(registeredProperties);
        } finally {
            writeLock.unlock();
        }
    }

    /**
     * Registers a new property with proper thread safety. A property of the class already registered under the ID
     * leaves the registered object in place.
     *
     * @param propertyID the ID under which the property will be registered
     * @param property the property to be registered
     */
    public final void registerProperty(IPropertyID propertyID, GenericProperty property) {
        Assert.nonNullArgument(property, "property");

        writeLock.lock();
        try {
            GenericProperty registered = registeredProperties.get(propertyID);
            if (registered != null && registered.getClass() == property.getClass()) {
                // The same property registered again (its controller built again): the registered object stays, so no
                // holder of it, a thread's cache or a data item, is left with an object the registry has dropped
                return;
            }
            registerPropertyInternal(propertyID, property);
            // Update cache after registration
            propertyCache.put(propertyID, property);
            // Clear thread-local caches to ensure consistency
            threadLocalCache.remove();
            threadLocalCacheStats.clear();
        } finally {
            writeLock.unlock();
        }
    }

    /**
     * Internal method to register property without locking (for use within
     * locked sections)
     */
    private void registerPropertyInternal(IPropertyID propertyID, GenericProperty property) {
        if (registeredProperties.containsKey(propertyID)) {
            LOG.warning("Property with ID " + propertyID + " already registered. Overwriting.");
        }
        registeredProperties.put(propertyID, property);
    }

    /**
     * Enhanced getProperty method with performance monitoring and multi-level
     * caching
     */
    public GenericProperty getProperty(IPropertyID propertyID) {
        long lookupCount = totalLookups.incrementAndGet();

        // Log statistics periodically
        if (lookupCount % STATS_LOGGING_THRESHOLD == 0) {
            logPerformanceStats();
        }

        // First check thread-local cache for maximum performance
        Map<IPropertyID, GenericProperty> localCache = threadLocalCache.get();

        // Register this cache for stats tracking if new
        if (!threadLocalCacheStats.contains(localCache)) {
            threadLocalCacheStats.add(localCache);
        }

        GenericProperty property = localCache.get(propertyID);
        if (property != null) {
            threadLocalHits.incrementAndGet();
            return property;
        }

        // Then check concurrent cache without locking
        property = propertyCache.get(propertyID);
        if (property != null) {
            concurrentCacheHits.incrementAndGet();
            // Update thread-local cache for future lookups
            localCache.put(propertyID, property);
            return property;
        }

        // Finally, use read lock to check registered properties
        registeredPropertyLookups.incrementAndGet();
        readLock.lock();
        try {
            property = registeredProperties.get(propertyID);
            if (property == null) {
                throw new IllegalStateException("Property not registered: " + propertyID);
            }

            // Update caches for future lookups
            propertyCache.put(propertyID, property);
            localCache.put(propertyID, property);
            return property;
        } finally {
            readLock.unlock();
        }
    }

    /**
     * Returns the collection of all registered properties with read locking.
     *
     * @return the collection or registered properties
     */
    public Collection<GenericProperty> getGenericProperties() {
        readLock.lock();
        try {
            return new ArrayList<>(registeredProperties.values());
        } finally {
            readLock.unlock();
        }
    }

    /**
     * Returns the quantitative property with thread safety.
     *
     * @param propertyID the ID of the requested property
     * @return the registered quantitative property
     */
    public QuantitativeProperty_OLD<IDataItem_OLD> getQuantitativeProperty(IPropertyID propertyID) {
        try {
            return (QuantitativeProperty_OLD<IDataItem_OLD>) getProperty(propertyID);
        } catch (ClassCastException ex) {
            throw new IllegalArgumentException("The property registered with the specified identifier ("
                    + propertyID + ") is not a quantitative property.");
        }
    }

    /**
     * Returns the set of quantitative properties with thread safety.
     *
     * @param propertyIDs the collection of IDs
     * @return the requested set of quantitative properties
     */
    public Set<QuantitativeProperty_OLD<IDataItem_OLD>> getQuantitativeProperties(Collection<IPropertyID> propertyIDs) {
        Set<QuantitativeProperty_OLD<IDataItem_OLD>> result = new HashSet<>();
        for (IPropertyID propertyID : propertyIDs) {
            result.add(getQuantitativeProperty(propertyID));
        }
        return result;
    }

    /**
     * Returns the categorical property with thread safety.
     *
     * @param propertyID the ID of the requested property
     * @return the registered categorical property
     */
    public CategoricalProperty_OLD<IDataItem_OLD> getCategoricalProperty(IPropertyID propertyID) {
        try {
            return (CategoricalProperty_OLD<IDataItem_OLD>) getProperty(propertyID);
        } catch (ClassCastException ex) {
            throw new IllegalArgumentException("The property registered with the specified identifier ("
                    + propertyID + ") is not a categorical property.");
        }
    }

    /**
     * Returns the set of categorical properties with thread safety.
     *
     * @param propertyIDs the collection of IDs
     * @return the requested set of categorical properties
     */
    public Set<CategoricalProperty_OLD<IDataItem_OLD>> getCategoricalProperties(Collection<IPropertyID> propertyIDs) {
        Set<CategoricalProperty_OLD<IDataItem_OLD>> result = new HashSet<>();
        for (IPropertyID propertyID : propertyIDs) {
            result.add(getCategoricalProperty(propertyID));
        }
        return result;
    }

    /**
     * Returns the identifier for a property with thread safety.
     *
     * @param property the property to find
     * @return the property identifier
     */
    public IPropertyID getIdentifier(GenericProperty property) {
        readLock.lock();
        try {
            for (Map.Entry<IPropertyID, GenericProperty> entry : registeredProperties.entrySet()) {
                if (entry.getValue() == property) {
                    return entry.getKey();
                }
            }
            // The class, not the name: the name is looked up here, so asking for it would come back to this method
            throw new IllegalStateException("Property (" + property.getClass().getName() + ") not registered.");
        } finally {
            readLock.unlock();
        }
    }

    /**
     * Checks if a property is registered with thread safety.
     *
     * @param identifier the identifier to check
     * @return true if registered, false otherwise
     */
    public boolean isPropertyRegistered(IPropertyID identifier) {
        // Check cache first for performance
        if (propertyCache.containsKey(identifier)) {
            return true;
        }

        // Fall back to checking registered properties
        readLock.lock();
        try {
            return registeredProperties.containsKey(identifier);
        } finally {
            readLock.unlock();
        }
    }

    /**
     * Finds a property by string with thread safety.
     *
     * @param propertyString the string to search for
     * @return the property or null if not found
     */
    public GenericProperty findProperty(String propertyString) {
        readLock.lock();
        try {
            for (Map.Entry<IPropertyID, GenericProperty> entry : registeredProperties.entrySet()) {
                GenericProperty prop = entry.getValue();
                if (prop.getName().equals(propertyString) || entry.getKey().toString().equals(propertyString)) {
                    return prop;
                }
            }
            return null;
        } finally {
            readLock.unlock();
        }
    }

    /**
     * Logs property access performance statistics
     */
    private void logPerformanceStats() {
        long total = totalLookups.get();
        long threadLocalHit = threadLocalHits.get();
        long concurrentHit = concurrentCacheHits.get();
        long registeredLookup = registeredPropertyLookups.get();

        // Calculate hit rates
        double threadLocalHitRate = (double) threadLocalHit / total * 100;
        double concurrentHitRate = (double) concurrentHit / total * 100;
        double registeredLookupRate = (double) registeredLookup / total * 100;

        /*LOG.info(String.format(
        "PropertyController performance: %d lookups, thread-local: %.1f%%, concurrent: %.1f%%, full: %.1f%%",
        total, threadLocalHitRate, concurrentHitRate, registeredLookupRate));*/

        // Identify hot properties (most frequently accessed)
        if (registeredLookup > STATS_LOGGING_THRESHOLD / 10) {
            Map<IPropertyID, Integer> hitCount = new HashMap<>();

            for (Map<IPropertyID, GenericProperty> cache : threadLocalCacheStats) {
                for (IPropertyID id : cache.keySet()) {
                    hitCount.put(id, hitCount.getOrDefault(id, 0) + 1);
                }
            }

            // Report top 5 most accessed properties
            hitCount.entrySet().stream()
                    .sorted(Map.Entry.<IPropertyID, Integer>comparingByValue().reversed())
                    .limit(5)
                    .forEach(entry -> LOG.info("Hot property: " + entry.getKey() + " (" + entry.getValue() + " hits)"));
        }
    }

    /**
     * Clears all caches - useful for testing or low memory situations
     */
    public void clearCaches() {
        propertyCache.clear();
        threadLocalCache.remove();
        threadLocalCacheStats.clear();

        // Reset statistics
        totalLookups.set(0);
        threadLocalHits.set(0);
        concurrentCacheHits.set(0);
        registeredPropertyLookups.set(0);

        LOG.info("PropertyController caches cleared");
    }
}
