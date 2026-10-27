package cz.caver.workspace.impl.command;

import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.CommandHelper;
import com.caversoft.console.command.Syntax;
import com.caversoft.core.utilities.file.FileUtilities;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.io.File;
import org.apache.commons.io.FilenameUtils;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class WorkspaceCommand extends AbstractCommand {

    /**
     * Command name.
     */
    private static final String CMD = "workspace";
    /**
     * Modes.
     */
    private static final String SAVE = "save";
    private static final String LOAD = "load";
    
    /**
     * Registered types for console.
     */
    public WorkspaceCommand() {
        command = CMD;
        description = "Saves or loads the workspace to or from the specified location.";
        syntax.choose(true, SAVE + "|" + LOAD, SAVE, LOAD).parameter(true, Syntax.RE.PATH).build();
        // examples
        addExample("workspace save workspace.cws", "saves workspace to file workspace.cws");
        addExample("workspace load workspace.cws", "loads workspace from file workspace.cws");
    }

    @Override
    public String getDescripiton() {
        return "saves/loads the workspace to/from the specified location";
    }
    
    @Override
    public boolean hasValidParameters() {
        String[] params = CommandHelper.splitInputLine(parameters);
        if (!isValidPath(params[0], params[1])) {
            if (params[0].equals(SAVE)) {
                setError("Could not create file, or file not writable.");
            } else { /* mode == LOAD */
                setError(CommandHelper.ERROR_FILE_NOT_FOUND);
            }
            return false;
        }
        clearError();
        return true;
    }

    private boolean isValidPath(String mode, String path) {
        path = path.replace("\"", "");
        File file = CommandHelper.createFile(path);
        if (mode.equals(SAVE)) {
            return (!file.isDirectory() && file.canWrite())
                    || FileUtilities.canWrite(file);
        } else { /* mode == LOAD */
            return !file.isDirectory() && file.canRead();
        }
    }

    @Override
    public void execute() {
        String[] params = CommandHelper.splitInputLine(parameters);

        String path = params[1].replace("\"", "").trim();
        File file = CommandHelper.createFile(path);

        String ext = FilenameUtils.getExtension(file.getName());
        if (ext.isEmpty()) {
            file = new File(file.getAbsolutePath() + ".cws");
        }

        WorkspaceControllerImpl workspaceController = Lookup.getDefault().lookup(WorkspaceControllerImpl.class);

        switch (params[0]) {
            case SAVE:
                // with the input files, as the Save Workspace dialog's default
                boolean success = workspaceController.save(file, true, true);
                // a save the user cancelled in its own question is no error
                if (!success && !workspaceController.isLastSaveCancelled()) {
                    setError("Error saving workspace");
                }
                break;
            case LOAD:
                success = workspaceController.load(file);
                if (!success) {
                    setError("Error loading workspace");
                }
                break;
        }
    }
    
}
