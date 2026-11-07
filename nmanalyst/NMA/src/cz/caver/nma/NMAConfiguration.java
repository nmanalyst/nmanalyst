/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

/**
 *
 * @author Pierre
 */
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * Configuration provides access to application-wide settings and parameters.
 * This class is registered as a singleton service through Lookup.
 */
@ServiceProvider(service = NMAConfiguration.class)
public class NMAConfiguration {

    /**
     * Common parameter names
     */
    public static final String PARAM_CAVER_HOME_DIR = "CAVER_HOME_DIR";
    public static final String PARAM_PERSIST_ALL_TRAJECTORIES = "PERSIST_ALL_TRAJECTORIES";
    public static final String PARAM_TRAJECTORY_ATOM_THRESHOLD = "TRAJECTORY_ATOM_THRESHOLD";
    public static final String PARAM_COMPRESS_TRAJECTORIES = "COMPRESS_TRAJECTORIES";
    /**
     * The large-trajectory question at a workspace load (Load, Recompute or Skip): asked for saved frames of a structure
     * above this many atoms or frames whose memory estimate is above this share of the heap.
     */
    public static final String PARAM_LARGE_TRAJECTORY_ATOMS = "LARGE_TRAJECTORY_ATOMS";
    public static final String PARAM_LARGE_TRAJECTORY_FRAMES = "LARGE_TRAJECTORY_FRAMES";
    public static final String PARAM_LARGE_TRAJECTORY_HEAP_SHARE = "LARGE_TRAJECTORY_HEAP_SHARE";
    public static final String PARAM_PERSIST_STORABLE_NMA = "PERSIST_STORABLE_NMA";

    /**
     * Thread-safe storage for configuration parameters
     */
    private final Map<String, Object> parameters = new ConcurrentHashMap<>();

    /**
     * Default constructor
     */
    public NMAConfiguration() {
        initializeDefaults();
    }

    /**
     * Initialize default configuration values
     */
    private void initializeDefaults() {
        // Set defaults for trajectory-related parameters
        parameters.put(PARAM_PERSIST_ALL_TRAJECTORIES, Boolean.FALSE);
        parameters.put(PARAM_PERSIST_STORABLE_NMA, Boolean.FALSE);
        parameters.put(PARAM_TRAJECTORY_ATOM_THRESHOLD, 10000);
        parameters.put(PARAM_COMPRESS_TRAJECTORIES, Boolean.TRUE);
        parameters.put(PARAM_LARGE_TRAJECTORY_ATOMS, 100000);
        parameters.put(PARAM_LARGE_TRAJECTORY_FRAMES, 1000);
        parameters.put(PARAM_LARGE_TRAJECTORY_HEAP_SHARE, 0.8);

    }

    /**
     * Get a configuration parameter
     *
     * @param key The parameter key
     * @return The parameter value, or null if not found
     */
    public Object getParameter(String key) {
        return parameters.get(key);
    }

    /**
     * Get a configuration parameter with a default value
     *
     * @param key The parameter key
     * @param defaultValue The default value to return if parameter is not found
     * @return The parameter value, or defaultValue if not found
     */
    public Object getParameter(String key, String defaultValue) {
        Object value = parameters.get(key);
        return value != null ? value : defaultValue;
    }

    /**
     * Set a configuration parameter
     *
     * @param key The parameter key
     * @param value The parameter value
     */
    public void setParameter(String key, Object value) {
        parameters.put(key, value);
    }

    /**
     * Check if a parameter exists
     *
     * @param key The parameter key
     * @return true if the parameter exists, false otherwise
     */
    public boolean hasParameter(String key) {
        return parameters.containsKey(key);
    }

    /**
     * Remove a parameter
     *
     * @param key The parameter key
     */
    public void removeParameter(String key) {
        parameters.remove(key);
    }

    /**
     * Get all parameters
     *
     * @return An unmodifiable map of all parameters
     */
    public Map<String, Object> getAllParameters() {
        return new HashMap<>(parameters);
    }

    /**
     * Clear all parameters
     */
    public void clearParameters() {
        parameters.clear();
        initializeDefaults();
    }

    /**
     * Convenience method to get the Configuration instance from Lookup
     *
     * @return The Configuration instance
     */
    public static NMAConfiguration getDefault() {
        return Lookup.getDefault().lookup(NMAConfiguration.class);
    }
}
