package com.caversoft.configuration.preferences;

import java.util.Map;
import java.util.prefs.Preferences;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class PreferencesUtils {

    public static void applyPreferences(Preferences preferences, Map<String, Object> state) {
        for (Map.Entry<String, Object> pair : state.entrySet()) {
            String key = pair.getKey();
            Object value = pair.getValue();
            if (value instanceof Boolean) {
                preferences.putBoolean(key, (boolean) value);
            } else if (value instanceof Float) {
                preferences.putFloat(key, (float) value);
            } else if (value instanceof Boolean) {
                preferences.putBoolean(key, (boolean) value);
            } else if (value instanceof String) {
                preferences.put(key, (String) value);
            }
        }
    }
    
}
