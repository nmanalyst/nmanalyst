package com.caversoft.console.command.embedded;

import com.caversoft.color.Color;
import com.caversoft.console.Console;
import com.caversoft.console.command.AbstractCommand;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.apache.commons.io.FilenameUtils;
import org.openide.util.Lookup;

/**
 *
 * @author Lukas
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class LSCommand extends AbstractCommand {

    private static final String[] FILTERS = new String[] { "a", "s" };
    
    private static final String[] FILTER_COMMENTS = new String[] {
        "All files",
        "Structure files (default)"
    };
    
    private static final Color DARK_GREEN = new Color(0, 128, 0);
    
    public LSCommand() {
        command = "ls";
        description = "Prints files in the current directory.";
        syntax.option("filter", FILTERS, FILTER_COMMENTS).build();
        // examples
        addExample("ls", "prints structure files in the current directory");
        addExample("ls -a", "prints all files in the current directory");
    }
    
    @Override
    public String getDescripiton() {
        return "prints files in the current directory";
    }

    @Override
    public void execute() {
        boolean structure = !parameters.trim().equals("-a");
        
        Console console = Lookup.getDefault().lookup(Console.class);
        String currentPath = console.getWorkingDir();
        File currentFolder = new File(currentPath);
        File[] dirFiles = currentFolder.listFiles();
        if (dirFiles == null || dirFiles.length == 0) {
            setOutput("");
            return;
        }
        
        // list directories and files
        List<String> dirs = new ArrayList<>();
        Map<String, Boolean> files = new TreeMap<>();
        for (File file : dirFiles) {
            if (file.isDirectory()) {
                dirs.add(file.getName());
            } else {
                files.put(file.getName(), isStructureFile(file));
            }
        }
        
        Collections.sort(dirs);
        
        StringBuilder sb = new StringBuilder("");
        for (String dir : dirs) {
            if (sb.length() > 0) {
                sb.append(System.getProperty("line.separator"));
            }
            sb.append(dir);
        }
        
        if (sb.length() > 0) {
            console.println(sb.toString(), Color.BLUE);
        }
        
        for (Map.Entry<String, Boolean> file : files.entrySet()) {
            if (!structure || file.getValue()) {
                Color color = file.getValue() ? DARK_GREEN : Color.BLACK;
                console.println(file.getKey(), color);
            }
        }
        
        setOutput("");
    }

    private boolean isStructureFile(File file) {
        if (!file.isFile()) {
            return false;
        }
        return FilenameUtils.isExtension(file.getName(), new String[] {
            "prmtop", "parm7", "top", "nc", "traj",
            "psf", "dcd",
            "gro", "xtc",
            "pdb", "mol",
            "gz", "zip"
        });
    }
    
}
