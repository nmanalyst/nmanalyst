package com.caversoft.loader.command;

import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.CommandHelper;
import com.caversoft.console.command.Syntax.RE;
import com.caversoft.console.script.CaverScriptProcessor;
import com.caversoft.loader.LoaderController;
import com.caversoft.loader.StructureFileFormat;
import com.caversoft.loader.exception.StructureLoaderException;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ForkJoinPool;
import java.util.stream.Collectors;
import net.tascalate.concurrent.CompletableTask;
import net.tascalate.concurrent.Promise;
import org.openide.util.Lookup;

/**
 * Command for loading structure files.
 *
 * @author Filip Volner <author12@nmanalyst.invalid>
 * @author Andrej Kuročenko <author13@nmanalyst.invalid>
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author Adam Jurčík
 */
public class LoadCommand extends AbstractCommand {
    
    private static final String[] SWITCHES = new String[] { "amber", "gromacs", "charmm",
        "mmcif", "mol", "mol2", "sdf", "pdb", "pdbx" };
    
    private static final String[] SWITCH_COMMENTS = new String [] {
        "Amber files",
        "Gromacs files",
        "CHARMM files",
        "MMCIF files",
        "Mol files",
        "Mol2 files",
        "SDF files",
        "PDB files (default)",
        "PDBX files"
    };
    
    private Status status = Status.FINISHED;
    
    public LoadCommand() {
        command = "load";
        description = "Loads existing structure file(s) specified by parameters\n"
                + "or directories containing structure files can be used as parameters.\n"
                + "Combination of both is possible";
        syntax.option("switch", SWITCHES, SWITCH_COMMENTS).multiple(true, false, RE.PATH).build();
        // examples
        addExample("load 1cqw.pdb", "loads structure 1cqw from PDB file");
        addExample("load -pdbx 2por.pdbx", "loads structure 2por from PDBX file");
        addExample("load -amber md.prmtop md.nc", "loads dynamics md from PRMTOP (topology) and NetCDF (trajectory) files");
        addExample("load -charmm md.psf md.dcd", "loads dynamics md from PSF (topology) and DCD (trajectory) files");
    }

    @Override
    public String getDescripiton() {
        return "loads structure file";
    }

    @Override
    protected boolean hasValidParameters() {
        // split parameters to individual paths
        String paramsWithoutSubCommand = extractSubCommand(parameters);
        String[] params = CommandHelper.splitInputLine(paramsWithoutSubCommand);
        return params.length > 0;
    }
    
    /**
     * Checks if there exists a file for given path.
     *
     * @param path path to file
     * @return true if the path to file is valid, false otherwise
     */
    private boolean isValidPath(String path) {
        File file = CommandHelper.createFile(path);
        return file.exists();
    }

    @Override
    public Status run() {
        super.run();
        return status;
    }
    
    @Override
    public void execute() {
        // split parameters to individual paths
        String paramsWithoutSubCommand = extractSubCommand(parameters);
        String[] params = CommandHelper.splitInputLine(paramsWithoutSubCommand);

        // use list for easier adding of new files
        List<File> sourceFileList = new ArrayList<>();
        for (String path : params) {
            if (isValidPath(path)) {
                File file = CommandHelper.createFile(path);
                if (file.isDirectory()) {
                    // add all files from directory
                    sourceFileList.addAll(Arrays.asList(file.listFiles()));
                } else {
                    sourceFileList.add(file);
                }
            } else {
                setError(CommandHelper.ERROR_FILE_NOT_FOUND);
                return;
            }
        }

        StructureFileFormat format;
        if (parameters.startsWith("-amber")) {
            format = StructureFileFormat.AMBER;
        } else if (parameters.startsWith("-charmm")) {
            format = StructureFileFormat.CHARMM;
        } else if (parameters.startsWith("-gromacs")) {
            format = StructureFileFormat.GROMACS;
        } else if (parameters.startsWith("-mol")) {
            format = StructureFileFormat.MOL;
        } else if (parameters.startsWith("-mol2")) {
            format = StructureFileFormat.MOL2;
        } else if (parameters.startsWith("-sdf")) {
            format = StructureFileFormat.SDF;
        } else if (parameters.startsWith("-mmciff")) {
            format = StructureFileFormat.MMCIF;
        } else if (parameters.startsWith("-pdbx")) {
            format = StructureFileFormat.PDBX;
        } else {
            format = StructureFileFormat.PDB;
        }

        if (format.isDynamics()) {
            loadDynamics(sourceFileList, format);
        } else {
            loadStructures(sourceFileList, format);
        }
    }

    @Override
    public List<String> complete() {
        // split parameters to individual paths
        String[] tokens = parameters.trim().split("\\s+");
        List<String> result = new ArrayList<>();
        String path = tokens[tokens.length - 1];

        if (tokens.length == 1) {
            List<String> subCommands = completeSubCommand(tokens[0]);
            if (subCommands != null && !subCommands.isEmpty()) {
                result.addAll(subCommands);
                return result;
            }
        }

        //take away '"' from last path if it is present
        if (path.startsWith("\"")) {
            path = path.substring(1);
        }
        if (path.endsWith("\"")) {
            path = path.substring(0, path.length() - 1);
        }

        File file = CommandHelper.createFile(path);
        if (file.exists() && file.isDirectory()) {
            for (File f : file.listFiles()) {
                result.add(f.getName());
            }
        } else if (file.getParentFile().exists()) {
            for (File f : file.getParentFile().listFiles()) {
                if (file.exists()) {
                    //list all files in same directory if last file in parameters exists
                    result.add(f.getName());
                } else if (f.getName().startsWith(file.getName())) {
                    result.add(f.getName());
                }
            }
        }

        //if autocomplete should complete line on cnosole instead of listing multiple possibilities, concat a parenthesis
        if (result.size() == 1) {
            result.set(0, result.get(0));
        }

        return result;
    }

    private List<String> completeSubCommand(String token) {
        List<String> results = new ArrayList<>();
        if (token == null || token.length() == 0) {
            return null;
        }

        if (token.charAt(0) == '-') {
            String dashless = token.substring(1);
            for (String sw : SWITCHES) {
                if (sw.startsWith(dashless)) {
                    results.add(sw);
                }
            }
        }
        if (results.isEmpty()) {
            return null;
        }
        return results;
    }

//    private boolean isSubCommand(String token) {
//        if (token == null || token.length() == 0) {
//            return false;
//        }
//        int n = token.length();
//        for (int i = 0; i < n; i++) {
//            if (SWITCHES[i].equals(token)) {
//                return true;
//            }
//        }
//        return false;
//    }

    private String extractSubCommand(String path) {
        if (path == null) {
            return null;
        }
        if (path.length() == 0) {
            return path;
        }
        if (path.charAt(0) == '-') {
            String dashless = path.substring(1);
            String[] parts = dashless.split(" ");
            if (parts.length == 0) {
                return path;
            }
            for (String sw : SWITCHES) {
                if (parts[0].equals(sw)) {
                    return dashless.substring(sw.length());
                }
            }
        }
        return path;
    }

    private void loadStructures(List<File> files, StructureFileFormat format) {
        LoaderController lc = Lookup.getDefault().lookup(LoaderController.class);
        
        // continue asynchronously
        status = Status.RUNNING;
        
        List<String> errors = new ArrayList<>();
        
        Promise<?> loaded = CompletableTask.asyncOn(ForkJoinPool.commonPool());
        for (File f : files) {
            loaded = loaded
                .thenComposeAsync(v -> {
                    return lc.loadStructure(f, format);
                }).whenComplete((s, ex) -> {
                    if (ex != null && ex instanceof StructureLoaderException) {
                        errors.add(f.getPath());
                    }
                });
        }
        
        // report errors if any
        Promise<?> reported = loaded.whenComplete((r, ex) -> {
            if (!errors.isEmpty()) {
                String paths = errors.stream()
                        .collect(Collectors.joining(", "));
                setError("Failed to load structure(s): " + paths);
            }
        });
        
        finishAsync(reported);
    }

    private void loadDynamics(List<File> files, StructureFileFormat format) {
        if (files == null || files.isEmpty()) {
            return;
        }
        List<File> trajectoryFiles = files.subList(1, files.size());
        File[] trajectoryFilesArray = trajectoryFiles.toArray(new File[trajectoryFiles.size()]);

        LoaderController lc = Lookup.getDefault().lookup(LoaderController.class);
        
        // continue asynchronously
        status = Status.RUNNING;
        
        Promise<?> loaded = lc.loadDynamics(files.get(0), trajectoryFilesArray, format)
                .whenComplete((r, ex) -> {
                    if (ex != null && ex instanceof StructureLoaderException) {
                        setError("Failed to load dynamics: " + files.get(0).getName());
                    }
                });
        
        finishAsync(loaded);
    }
    
}
