package cz.caver.gui;

import com.caversoft.console.command.CommandHelper;
import com.caversoft.console.script.CaverScript;
import com.caversoft.console.script.CaverScriptParser;
import com.caversoft.console.script.CaverScriptProcessor;
import com.caversoft.loader.LoaderController;
import com.caversoft.loader.StructureFileFormat;
import com.caversoft.log.Log;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.io.File;
import org.netbeans.api.sendopts.CommandException;
import org.netbeans.spi.sendopts.Arg;
import org.netbeans.spi.sendopts.ArgsProcessor;
import org.netbeans.spi.sendopts.Description;
import org.netbeans.spi.sendopts.Env;
import org.openide.LifecycleManager;
import org.openide.util.Lookup;

/**
 * Processes {@code --workspace}, {@code --script} and {@code --pdb} input
 * arguments in order to enable one of the following startup actions:
 * <ol>
 *   <li>Direct workspace load ({@code --workspace path})</li>
 *   <li>Script execution ({@code --script path})</li>
 *   <li>PDB data load ({@code --pdb path})</li>
 * </ol>
 * If more options are specified, precedence is given in the beforehand defined
 * order.
 * 
 * @author <a href="mailto:author07@nmanalyst.invalid">Ondřej Strnad</a>
 */
public class InputArgsProcessor implements ArgsProcessor {

    private Log log = new Log(InputArgsProcessor.class);
    
    @Arg(longName = "script")
    @Description(displayName = "script file", shortDescription = "external script")
    public String scriptFilePath;
    
    @Arg(longName = "workspace")
    @Description(displayName = "workspace file", shortDescription = "saved workspace session")
    public String workspaceFilePath;
    
    @Arg(longName = "pdb")
    @Description(displayName = "protein data file", shortDescription = "protein data file")
    public String pdbFilePath;
    
    private WorkspaceControllerImpl workspaceController = Lookup.getDefault().lookup(WorkspaceControllerImpl.class);

    @Override
    public void process(Env env) throws CommandException {
        if (workspaceFilePath != null) {
            log.info("Opening workspace specified using --workspace " + workspaceFilePath
                    + " command line argument");
            if (scriptFilePath != null) {
                log.warn("Argument --script ignored since --workspace argument was specified");
            }
            if (pdbFilePath != null) {
                log.warn("Argument --pdb ignored since --workspace argument was specified");
            }
            try {
                File workspaceFile = parseFilePath(env, workspaceFilePath);

                workspaceController.loadAsync(workspaceFile);
            } catch (Exception ex) {
                log.error("Error processing --workspace command line argument", ex);
                LifecycleManager.getDefault().exit();
            }
        } else if (scriptFilePath != null) {
            log.info("Running script specified using --script " + scriptFilePath
                    + " command line argument");
            if (pdbFilePath != null) {
                log.warn("Argument --script ignored since --workspace argument was specified");
            }
            try {
                File scriptFile = parseFilePath(env, scriptFilePath);

                CaverScript cs = CaverScriptParser.parse(scriptFile);
                CaverScriptProcessor.runScript(cs);
            } catch (Exception ex) {
                log.error("Error processing --script command line argument", ex);
                LifecycleManager.getDefault().exit();
            }
        } else if (pdbFilePath != null) {
            log.info("Loading PDB file specified using --pdb " + pdbFilePath
                    + " command line argument");
            try {
                File pdbFile = parseFilePath(env, pdbFilePath);
                
                LoaderController lc = Lookup.getDefault().lookup(LoaderController.class);
                lc.loadStructure(pdbFile, StructureFileFormat.PDB);
            } catch (Exception ex) {
                log.error("Error processing --pdb command line argument", ex);
                LifecycleManager.getDefault().exit();
            }
        }
    }
    
    private File parseFilePath(Env env, String path) {
        File file = CommandHelper.parseFilePath(path);
        
        if (!file.canRead()) {
            String message = String.format("Cannot read '%s' file", path);
            // log
            log.error(message);
            env.getErrorStream().println("ERROR [cz.caver.gui.InputArgsProcessor]: " + message);
            // exit application
            LifecycleManager.getDefault().exit();
        }
        
        return file;
    }
    
}
