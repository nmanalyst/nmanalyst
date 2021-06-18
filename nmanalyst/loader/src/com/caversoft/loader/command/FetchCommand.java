package com.caversoft.loader.command;

import com.caversoft.console.Console;
import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.Syntax.RE;
import com.caversoft.loader.LoaderController;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import org.openide.util.Lookup;

/**
 * Downloads NAME files from remote server.
 *
 * @author Filip Volner <author12@nmanalyst.invalid>
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 * @author Andrej Kuročenko <author13@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class FetchCommand extends AbstractCommand {

    /**
     * Argument for download only functionality
     */
    private static final String DOWNLOAD_ONLY = "-d";

    public FetchCommand() {
        this("fetch");
    }

    /**
     * Constructor for setting alternate name to the choose.
     * 
     * @param name alternative choose name
     */
    public FetchCommand(String name) {
        command = name;
        description = "Downloads PDB file(s) from the PDB database according to specified structure code\n"
                + "into working directory (see command line prompt).";
        syntax.option("switch", "d", "donwload only")
                .multiple(true, false, RE.NAME).build();
        // examples
        addExample(command + " 1cqw", "donwloads structure 1cqw");
        addExample(command + " -d 1cqw", "donwloads but does not load structure 1cqw");
        addExample(command + " 1cqw 2por", "donwloads structures 1cqw and 2por");
    }

    @Override
    public String getDescripiton() {
        return "downloads structure file from the PDB database";
    }

    @Override
    public Status run() {
        super.run();
        return Status.RUNNING;
    }
    
    @Override
    public void execute() {
        Console console = Lookup.getDefault().lookup(Console.class);
        LoaderController lc = Lookup.getDefault().lookup(LoaderController.class);
        
        // split parameters into list of individual pdb file names
        List<String> params = Arrays.asList(parameters.trim().split("[\\t, ]+"));
        
        // check if argument for download only is present, remove from list if it is
        boolean downloadOnly = params.get(0).equalsIgnoreCase(DOWNLOAD_ONLY);
        if (downloadOnly) {
            params = params.stream()
                    .skip(1)
                    .collect(Collectors.toList());
        }
        
        // download dir
        File dir = new File(console.getWorkingDir());
        
        CompletableFuture<Void> downloads = CompletableFuture.completedFuture(null);
        List<String> errors = new ArrayList<>(); // non-thread safe access should be ok due to staging
        
        // fetch files from list
        for (String code : params) {
            // chain the download tasks
            downloads = downloads.thenCompose(r -> {
                return lc.downloadStructure(code.toLowerCase(), false, !downloadOnly, dir);
            }).handle((r, ex) -> {
                // reports error if any, and allows following stages to run
                if (ex != null) {
                    errors.add(code);
                }
                return null;
            });
        }
        
        // report errors if any
        downloads = downloads.whenComplete((r, ex) -> {
            if (!errors.isEmpty()) {
                String codes = errors.stream()
                        .collect(Collectors.joining(", "));
                // report all fauled downloads
                setError("Failed to download structure(s): " + codes + ".");
            }
        });
        
        finishAsync(downloads);
    }
    
}
