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
     * <p>A resource that cannot be found is signalled by a logged warning, not
     * by an exception. The stream is checked for {@code null} before the target
     * file is opened, so a missing or misnamed resource can no longer leave a
     * zero-length target behind. That mattered: a zero-length leftover satisfies
     * a later "does the file already exist" check, which silently suppresses the
     * copy forever after.</p>
     *
     * <p>If the copy fails partway, the incomplete target is deleted for the
     * same reason. Both streams are closed on every path.</p>
     *
     * @param cls the class whose class loader resolves the resource
     * @param resource the resource path, for example {@code /resources/x.pdf}
     * @param target the file to write
     */
    public static void saveResourceAs(Class<?> cls, String resource, File target) {
        InputStream resourceStream = cls.getResourceAsStream(resource);
        if (resourceStream == null) {
            log.log(Level.WARNING, String.format(
                    "Resource '%s' not found via '%s', nothing written to '%s'",
                    resource, cls.getName(), target.getAbsolutePath()));
            return;
        }

        try (InputStream is = resourceStream;
                FileOutputStream fos = new FileOutputStream(target)) {
            byte[] buffer = new byte[1024];
            int read;
            while ((read = is.read(buffer)) != -1) {
                fos.write(buffer, 0, read);
            }
            fos.flush();
        } catch (IOException ex) {
            String msg = String.format("Error saving a resource '%s.%s' to '%s'",
                    cls.toString(), resource, target.getAbsolutePath());
            log.log(Level.SEVERE, msg, ex);
            deleteIncompleteTarget(target);
        }
    }

    /**
     * Removes a target left behind by a failed copy, so that a later existence
     * check cannot mistake it for a complete file.
     *
     * @param target the file to remove
     */
    private static void deleteIncompleteTarget(File target) {
        if (target.exists() && !target.delete()) {
            log.log(Level.WARNING, "Could not delete the incomplete file ''{0}''",
                    target.getAbsolutePath());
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
