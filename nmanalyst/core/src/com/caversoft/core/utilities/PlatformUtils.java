package com.caversoft.core.utilities;

import java.io.File;
import java.util.logging.Logger;
import org.openide.LifecycleManager;
import org.openide.modules.InstalledFileLocator;
import org.openide.modules.Places;

/**
 * Platform utilities.
 * <p>
 * TODO maybe add methods manipulating clusters, etc.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class PlatformUtils {
    
    /**
     * Restarts the application using {@link LifecycleManager}.
     */
    public static void restart() {
        Logger.getLogger(PlatformUtils.class.getName()).info("Restarting application");
        LifecycleManager.getDefault().markForRestart();
        LifecycleManager.getDefault().exit();
    }
    
    /**
     * Returns application's installation directory.
     * <p>
     * Note: It is supposed that the application is installed under one
     * directory as a whole.
     * 
     * @return installtion directory
     */
    public static File getInstallDir() {
        return getPlatformDir().getParentFile();
    }
    
    /**
     * Returns application's NetBeans platform (cluster) directory.
     * <p>
     * Note: It is supposed that the application is installed under one
     * directory as a whole.
     * 
     * @return platform cluster directory
     */
    public static File getPlatformDir() {
        // see NbPlatform.defaultPlatformLocation()
        File coreJar = InstalledFileLocator.getDefault()
                .locate("core/core.jar", "org.netbeans.core.startup", false);
        
        return coreJar.getParentFile().getParentFile();
    }
    
    public static File getDefaultUserDir() {
        File userDir = Places.getUserDirectory();
        String version = System.getProperty("app.version", "dev");
        
        return new File(userDir.getParentFile(), version);
    }
    
    public static boolean isTemporaryUserDir() {
        Logger.getLogger(PlatformUtils.class.getName()).fine("User dir: " + Places.getUserDirectory());
        Logger.getLogger(PlatformUtils.class.getName()).fine("Default user dir: " + getDefaultUserDir());
        return !Places.getUserDirectory().equals(getDefaultUserDir());
    }
    
    public static boolean isTestUserDir() {
        return Places.getUserDirectory().getName().equals("testuserdir");
    }
    
}
