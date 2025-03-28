package cz.caver.nma.util;

import com.caversoft.log.Log;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.util.DefaultPathConfigurationProvider;
import org.openide.util.Lookup;

/**
 * Factory class for creating and accessing PathResolver instances. This ensures
 * a single point of access for path resolution functionality.
 */
public class PathResolverFactory {

    private static final Log LOG = new Log(Functions.class);
    private static PathResolver instance;

    /**
     * Gets the singleton PathResolver instance.
     *
     * @return The PathResolver instance
     */
    public static synchronized PathResolver getInstance() {
        if (instance == null) {
            // Try to get from Lookup first
            instance = Lookup.getDefault().lookup(PathResolver.class);

            // Create default implementation if not found
            if (instance == null) {
                LOG_NMA.info("Creating default PathResolver implementation");

                // Get configuration provider
                PathConfigurationProvider configProvider = Lookup.getDefault().lookup(PathConfigurationProvider.class);

                // Create default implementation if config provider exists
                if (configProvider != null) {
                    instance = new CrossPlatformPathResolver(configProvider);
                } else {
                    // Create both the config provider and path resolver
                    configProvider = new DefaultPathConfigurationProvider();
                    instance = new CrossPlatformPathResolver(configProvider);
                }
            }
        }

        return instance;
    }

    /**
     * Resets the singleton instance, forcing a new one to be created next time.
     * Mainly used for testing.
     */
    public static synchronized void reset() {
        instance = null;
    }

    private static final Log LOG_NMA = new Log(PathResolverFactory.class);
}
