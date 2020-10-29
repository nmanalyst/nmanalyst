package cz.caver;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Custom boot class which enable to run multiple instances of the application.
 * This class replaces {@code org.netbeans.Main} to which it is delegated the
 * execution then.
 * 
 * @author <a href="author06@nmanalyst.invalid">Adam Jurèík</a>
 */
public class Main {
    
    private static final String LOCK_FILE = "lock";
    private static final String CONFIG_DIR = "config";
    private static final String ETC_DIR = "etc";
    private static final String PREFERENCES_DIR = "Preferences";
    private static final String WINDOWS_DIR = "Windows2Local";
    
    private static final String EXT_DIR = "ext";
    private static final String NB_CLASSPATH = "netbeans.classpath";
    private static final String NB_MAIN_CLASS = "org.netbeans.Main";

    private static Logger log = Logger.getLogger(Main.class.getName());
    
    public static void main(String[] args) throws Exception {
        // use default user dir if not locked or create temporary one otherwise
        File userDir;
        File defaultUserDir = new File(System.getProperty("netbeans.user"));
        
        File lockFile = new File(defaultUserDir, LOCK_FILE);
        if (LockFile.isValid(lockFile, defaultUserDir)) {
            File defaultConfigDir = new File(defaultUserDir, CONFIG_DIR);            
            
            // create temp user dir
            File parentDir = defaultUserDir.getParentFile();
            userDir = new File(parentDir, UUID.randomUUID().toString());
            userDir.mkdir();
            log.log(Level.INFO, "Creating temporary userdir: {0}", userDir.getAbsolutePath());
            
            // copy etc, can contain caver_analyst.conf
            copyDirectory(new File(defaultUserDir, ETC_DIR), new File(userDir, ETC_DIR));
            
            // copy Preferences and Windows2Local
            File configDir = new File(userDir, CONFIG_DIR);
            copyDirectory(new File(defaultConfigDir, PREFERENCES_DIR), new File(configDir, PREFERENCES_DIR));
            copyDirectory(new File(defaultConfigDir, WINDOWS_DIR), new File(configDir, WINDOWS_DIR));
            
            // copy all files other than lock
            for (File f : userDir.listFiles()) {
                if (f.isDirectory() || f.getName().equals(LOCK_FILE)) {
                    // skip directories and lock file
                    continue;
                }
                Files.copy(f.toPath(), defaultConfigDir.toPath().resolve(f.getName()));
            }
            
            // delete on shutdown hook
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try {
                    deleteDirectory(userDir);
                } catch (IOException ex) {
                    log.log(Level.WARNING, "Unable to delete temporary user directory", ex);
                }
            }));
            
            // set this user dir for further processing
            System.setProperty("netbeans.user", userDir.getAbsolutePath());
        } else {
            userDir = defaultUserDir;
            log.log(Level.INFO, "Using default userdir: {0}", defaultUserDir.getAbsolutePath());
        }
        
        // change userdir argument for further processing
        String[] args2 = new String[args.length];
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--userdir")) {
                args2[i] = "--userdir";
                args2[++i] = userDir.getAbsolutePath();
            } else {
                args2[i] = args[i];
            }
        }
        
        // expand the BootClassLoader classpath with classes found in platform
        // extension (platform/ext) directory, see org.netbeans.MainImpl#execute
        String platformDir = System.getProperty("netbeans.home");
        File platformExtDir = new File(platformDir, EXT_DIR);
        
        StringBuilder extCp = new StringBuilder();
        if (platformExtDir.exists()) {
            for (File f : platformExtDir.listFiles()) {
                if (f.getName().endsWith(".jar")) {
                    if (extCp.length() > 0) {
                        extCp.append(File.pathSeparator);
                    }
                    extCp.append(f.getAbsolutePath());
                }
            }
        }
        
        if (extCp.length() > 0) {
            log.log(Level.FINE, "Appending extensions to netbeans.classpath: {0}", extCp.toString());
            System.setProperty(NB_CLASSPATH, extCp.toString());
        }
        
        // hand control back to NetBeans
        ClassLoader classloader = Thread.currentThread().getContextClassLoader();
        Class<?> mainClass = Class.forName(NB_MAIN_CLASS, true, classloader);
        
        Method mainMethod = mainClass.getDeclaredMethod("main", new Class<?>[] { String[].class });
        mainMethod.invoke(null, (Object) args2);
    }
    
    private static void copyDirectory(File sourceDir, File targetDir) throws IOException {
        Path source = sourceDir.toPath();
        Path target = targetDir.toPath();
        Files.walkFileTree(source, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                Files.createDirectories(target.resolve(source.relativize(dir)));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.copy(file, target.resolve(source.relativize(file)));
                return FileVisitResult.CONTINUE;
            }
        });
    }
    
    private static void deleteDirectory(File dir) throws IOException {
        Deque<Path> paths = new ArrayDeque<>();
        
        // collect all files
        Files.walkFileTree(dir.toPath(), new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                paths.push(dir);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                paths.push(file);
                return FileVisitResult.CONTINUE;
            }
        });
        
        // delete files and directories
        while (!paths.isEmpty()) {
            Files.delete(paths.pop());
        }
    }
    
}
