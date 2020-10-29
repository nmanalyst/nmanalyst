package com.caversoft.core.utilities.resources;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.openide.modules.Modules;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class ResourceUtils {

    private static Logger log = Logger.getLogger(ResourceUtils.class.getName());
    
    /**
     * Saves a resource belonging to a class to target destination.
     * 
     * @param cls
     * @param resource
     * @param target 
     */
    public static void saveResourceAs(Class<?> cls, String resource, File target) {
        InputStream is;
        FileOutputStream fos;

        is = cls.getResourceAsStream(resource);
        try {
            fos = new FileOutputStream(target);
            byte[] buffer = new byte[1024];
            int read;
            while ((read = is.read(buffer)) != -1) {
                fos.write(buffer, 0, read);
            }
            fos.flush();
            fos.close();
        } catch (IOException ex) {
            String msg = String.format("Error saving a resource '%s.%s' to '%s'",
                    cls.toString(), resource, target.getAbsolutePath());
            log.log(Level.SEVERE, msg, ex);
        }
    }
    
    /**
     * Uses system class loader to discover a system resource, e.g., from a
     * module that might not be visible to this module.
     * <p>
     * See <a href="http://wiki.netbeans.org/DevFaqClassLoaders">
     * http://wiki.netbeans.org/DevFaqClassLoaders</a>
     * 
     * @param name
     * 
     * @return url of resource or {@code null} if resource not found
     */
    public static URL getSystemResource(String name) {
        // use the system class loader to discover resources in other modules
        ClassLoader classLoader;
        classLoader = Lookup.getDefault().lookup(ClassLoader.class);
        if (classLoader != null) {
            // avoid "WARNING Should not use initial / ... "
            if (name.startsWith("/")) {
                name = name.substring(1);
            }
            return classLoader.getResource(name);
        }
        return null;
    }
    
    /**
     * Gets module resource as stream by prepending code name base of a module
     * to the resource name. Only a resource that is visible to the specified
     * {@code clazz}'s module class loader can be retrieved.
     * 
     * @param clazz module class
     * @param name resource name
     * 
     * @return resource as {@link InputStream} or {@code null} if not found
     */
    public static InputStream getModuleResourceAsStream(Class<?> clazz, String name) {
        String cnb = Modules.getDefault().ownerOf(clazz).getCodeNameBase();
        String resource = "/" + cnb.replace('.', '/') + name;
        
        return clazz.getResourceAsStream(resource);
    }
    
}
