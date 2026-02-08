package cz.caver.nma.computation;

import com.caversoft.structure.Structure;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages suggestion settings per structure.
 *
 * <p>Settings are stored per structure and retrieved when the user
 * opens the settings dialog again for the same structure.</p>
 */
public class SuggestionSettingsManager {

    private static final SuggestionSettingsManager INSTANCE = new SuggestionSettingsManager();

    /** Settings stored per structure. Uses WeakHashMap to allow GC of structures. */
    private final Map<Structure, SuggestionSettings> settingsByStructure = new ConcurrentHashMap<>();

    private SuggestionSettingsManager() {
        // Singleton
    }

    public static SuggestionSettingsManager getInstance() {
        return INSTANCE;
    }

    /**
     * Gets the settings for a structure, or defaults if not previously set.
     */
    public SuggestionSettings getSettings(Structure structure) {
        return settingsByStructure.getOrDefault(structure, SuggestionSettings.defaults());
    }

    /**
     * Stores settings for a structure.
     */
    public void setSettings(Structure structure, SuggestionSettings settings) {
        if (structure != null && settings != null) {
            settingsByStructure.put(structure, settings);
        }
    }

    /**
     * Removes settings for a structure (e.g., when structure is closed).
     */
    public void removeSettings(Structure structure) {
        settingsByStructure.remove(structure);
    }

    /**
     * Clears all stored settings.
     */
    public void clearAll() {
        settingsByStructure.clear();
    }
}