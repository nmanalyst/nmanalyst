package com.caversoft.core.utilities.resources;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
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
     * Keeps a file copy of a resource up to date: writes the resource to the
     * target when the target is missing or its content differs from the
     * resource, and leaves an identical copy alone.
     *
     * <p>Meant for files the application installs into the user's home folder,
     * such as the user guide: a newer release then replaces the copy an older
     * one left, which a plain "write it if it is missing" never does. The new
     * content goes to a temporary file beside the target first and is then
     * moved over it, so a copy that cannot be replaced (a guide open in a PDF
     * viewer on Windows, for instance) is kept whole rather than truncated.</p>
     *
     * @param cls the class whose class loader resolves the resource
     * @param resource the resource path, for example {@code /resources/x.pdf}
     * @param target the file to keep up to date
     * @return {@code true} when the target was written, {@code false} when it
     *         was already current or could not be written
     */
    public static boolean refreshResourceCopy(Class<?> cls, String resource, File target) {
        byte[] content;
        try (InputStream is = cls.getResourceAsStream(resource)) {
            if (is == null) {
                log.log(Level.WARNING, String.format(
                        "Resource '%s' not found via '%s', '%s' left as it is",
                        resource, cls.getName(), target.getAbsolutePath()));
                return false;
            }
            content = readAll(is);
        } catch (IOException ex) {
            log.log(Level.SEVERE, String.format("Error reading the resource '%s'", resource), ex);
            return false;
        }

        try {
            if (target.isFile() && target.length() == content.length
                    && Arrays.equals(Files.readAllBytes(target.toPath()), content)) {
                return false;
            }
        } catch (IOException ex) {
            // an unreadable copy is replaced below like a stale one
            log.log(Level.FINE, "Could not read the current copy, replacing it", ex);
        }

        File temp = new File(target.getAbsoluteFile().getParentFile(), target.getName() + ".part");
        try {
            Files.write(temp.toPath(), content);
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException ex) {
            log.log(Level.SEVERE, String.format("Error saving the resource '%s' to '%s'",
                    resource, target.getAbsolutePath()), ex);
            deleteIncompleteTarget(temp);
            return false;
        }
    }

    private static byte[] readAll(InputStream is) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = is.read(buffer)) != -1) {
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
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
