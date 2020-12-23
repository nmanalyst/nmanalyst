package com.caversoft.configuration;

import com.caversoft.core.utilities.file.FileUtilities;
import com.thoughtworks.xstream.XStream;
import com.thoughtworks.xstream.io.xml.DomDriver;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.prefs.PreferenceChangeEvent;
import java.util.prefs.PreferenceChangeListener;
import java.util.prefs.Preferences;
import org.openide.modules.Places;
import org.openide.util.Lookup;
import org.openide.util.NbPreferences;
import org.openide.util.lookup.ServiceProvider;

/**
 * Service managing the application's global settings. <<singleton>> Each
 * component of a program can store or retrieve an arbitrary value accessible by
 * its identifier string which must be unique across all components. It loads
 * the settings at startup from settings.xml file located in CAVER_HOME/settings
 * directory and stores it at program exit. It is possible to register multiple
 * listeners which are updated when some settings changes.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Jiří Novotný <author20@nmanalyst.invalid>
 */
@ServiceProvider(service = Configuration.class)
public final class Configuration {
    
    /**
     * Parameter names.
     */
    public static final String PARAM_CAVER_HOME_DIR = "CAVER_HOME_DIR";
    public static final String PARAM_CAVER_DOWNLOAD_DIR = "CAVER_DOWNLOAD_DIR";
    public static final String PARAM_CAVER_LOCALE = "CAVER_LOCALE";
    public static final String PARAM_CAVER_CONFIG_FILE = "CAVER_CONFIG_FILE";
    public static final String PARAM_OVERWRITE_FILES = "OVERWRITE_FILES";
    public static final String PARAM_AUTOUPDATE = "AUTOUPDATE";
    public static final String PARAM_LAST_SOURCE_DIRECTORY = "LAST_SOURCE_DIRECTORY";
    public static final String PARAM_SCREENSHOT_DIRECTORY = "SCREENSHOT_DIRECTORY";
    public static final String PARAM_SCRIPT_DIR = "SCRIPT_DIR";
    
    /**
     * Settings.
     */
    private static final String SETTINGS_FILE = "settings.xml";
    /**
     * Logger.
     */
    private Logger log = Logger.getLogger(getClass().getName());
    /**
     * Contains all registered configuration parameters.
     */
    private Map<String, Object> parameters;
    /**
     * Contains all registered settings event listeners.
     */
    private List<ConfigurationListener> listeners;
    /**
     * Configuration file encoding.
     */
    private static final String CONFIG_ENCODING = "UTF-8";
    /**
     * Caver home directory.
     */
    private String caverHomeDir;

    public static Configuration getDefault() {
        return Lookup.getDefault().lookup(Configuration.class);
    }
    
    public Configuration() {
        parameters = new HashMap<>();
        listeners = new ArrayList<>();
        
        // reload CAVER home dir from preferences
        Preferences pref = NbPreferences.forModule(FileUtilities.class);
        pref.addPreferenceChangeListener(new PreferenceChangeListener() {
            @Override
            public void preferenceChange(PreferenceChangeEvent evt) {
                if (evt.getKey().equals(PARAM_CAVER_HOME_DIR)) {
                    caverHomeDir = evt.getNewValue();
                    setParameter(PARAM_CAVER_HOME_DIR, caverHomeDir);
                    if (parameters.containsKey(PARAM_CAVER_DOWNLOAD_DIR)) {
                        setParameter(PARAM_CAVER_DOWNLOAD_DIR, getParameter(PARAM_CAVER_HOME_DIR));
                    }
                    if (parameters.containsKey(PARAM_SCRIPT_DIR)) {
                        setParameter(PARAM_SCRIPT_DIR, getParameter(PARAM_CAVER_HOME_DIR));
                    }
                }
            }
        });

        caverHomeDir = pref.get(PARAM_CAVER_HOME_DIR, "");
        if (caverHomeDir.isEmpty()) {
            caverHomeDir = FileUtilities.CAVER_HOME_FOLDER;
        }

        // default working directory is set
        introduceParameter(PARAM_CAVER_HOME_DIR, caverHomeDir);
        // default directory for downloading files is set
        introduceParameter(PARAM_CAVER_DOWNLOAD_DIR, getParameter(PARAM_CAVER_HOME_DIR));
        // default CAVER localization is set
        introduceParameter(PARAM_CAVER_LOCALE, new Locale("en", "us"));
        // default configuration file is set
        introduceParameter(PARAM_CAVER_CONFIG_FILE, new File(Places.getUserDirectory(), SETTINGS_FILE).getAbsolutePath());
        // default param for indicating whether existing files should be overwritten
        introduceParameter(PARAM_OVERWRITE_FILES, true);
        // default param for AutoUpdate
        introduceParameter(PARAM_AUTOUPDATE, true);
        // last directory from which a file was opened
        introduceParameter(PARAM_LAST_SOURCE_DIRECTORY, null);
        // last directory to which a screenshot was saved
        introduceParameter(PARAM_SCREENSHOT_DIRECTORY, null);
        // last directory from which a script was run
        introduceParameter(PARAM_SCRIPT_DIR, getParameter(PARAM_CAVER_HOME_DIR));

        // read currently stored parameters from the HDD
        Map<String, Object> params = fromFile();
        if (params != null) {
            parameters.putAll(params);
        }
    }

    /**
     * If the configuration parameter based on given identification string is
     * not present, then it creates one and sets its value. Otherwise no action
     * performed. It permits null identifier.
     *
     * @param identifier identification string of introduced configuration
     * parameter
     * @param value default parameter value
     */
    public void introduceParameter(String identifier, Object value) {
        if (!parameters.containsKey(identifier) && identifier != null) {
            parameters.put(identifier, value);
            fireConfigurationChanged(identifier);
        }
    }

    /**
     * Sets a new value to a configuration parameter based on given
     * identification string. It permits null identifier.
     *
     * @param identifier identification string of changed configuration
     * parameter
     * @param value new parameter value
     */
    public void setParameter(String identifier, Object value) {
        if (!parameters.containsKey(identifier) && identifier != null) {
            throw new IllegalArgumentException("Cannot set parameter " + identifier + "! Parameter not introduced");
        } else {
            parameters.put(identifier, value);
            fireConfigurationChanged(identifier);
        }
    }

    /**
     * Returns value of a configuration parameter based on given identification
     * string.
     *
     * @param identifier identification string of the configuration parameter
     * @return desired value
     */
    public Object getParameter(String identifier) {
        return parameters.get(identifier);
    }

    /**
     * Adds a configuration event listener to collection of listeners.
     *
     * @param cel given configuration event listener to be added
     */
    public void addConfigurationListener(ConfigurationListener cel) {
        listeners.add(cel);
    }

    /**
     * Lets all the registered listeners know, that global configuration has
     * changed.
     *
     * @param identifier identification string of changed parameter
     */
    private void fireConfigurationChanged(String identifier) {
        for (ConfigurationListener listener : listeners) {
            listener.configurationChanged(identifier);
        }
    }

    /**
     * Reads settings from existing XML file located in
     * PARAM_CAVER_CONFIG_FILE.
     *
     * @return Map with read settings represented as identifier-value pairs.
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> fromFile() {
        File config = new File((String) getParameter(Configuration.PARAM_CAVER_CONFIG_FILE));
        if (!config.exists()) {
            return null;
        }

        XStream xs = new XStream(new DomDriver());
        xs.alias("configuration", Map.class);
        xs.registerConverter(new ConfigConverter(xs.getMapper()), XStream.PRIORITY_VERY_HIGH);
        Map<String, Object> result = null;

        try (Reader reader = new InputStreamReader(new FileInputStream(config), Charset.forName(CONFIG_ENCODING))) {
            result = (Map<String, Object>) xs.fromXML(reader);
        } catch (Exception ex) {
            log.log(Level.SEVERE, "Failed to load configuration file", ex);
        }

        return result;
    }

    /**
     * Writes settings to XML file located in PARAM_CAVER_CONFIG_FILE_PATH.
     */
    public void toFile() {
        try {
            XStream xs = new XStream(new DomDriver());
            xs.alias("configuration", Map.class);
            xs.registerConverter(new ConfigConverter(xs.getMapper()), XStream.PRIORITY_VERY_HIGH);

            File config = new File((String) getParameter(Configuration.PARAM_CAVER_CONFIG_FILE));
            config.getParentFile().mkdirs();
            config.createNewFile();

            FileOutputStream fos = new FileOutputStream(config);

            try (Writer writer = new OutputStreamWriter(fos, Charset.forName(CONFIG_ENCODING))) {
                writer.write("<?xml version=\"1.0\" encoding=\"" + CONFIG_ENCODING + "\"?>\n");
                xs.toXML(parameters, writer);
            } finally {
                fos.close();
            }
        } catch (IOException ex) {
            log.log(Level.SEVERE, "Cannot perform output", ex);
        }
    }
    
}
