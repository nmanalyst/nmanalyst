package cz.caver.workspace.impl.command;

import com.caversoft.console.command.AbstractCommand;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import org.openide.LifecycleManager;
import org.openide.util.Lookup;

/**
 * Terminates the application.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Jan Byška <author01@nmanalyst.invalid>
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class ExitCommand extends AbstractCommand {

    public ExitCommand() {
        command = "exit";
        description = "Closes the application.";
        syntax.build();
        // examples
        addExample("exit", "closes CAVER Analyst");
    }

    @Override
    public String getDescripiton() {
        return "closes the application";
    }

    @Override
    public void execute() {
//        String[] params = CommandHelper.splitInputLine(parameters);

//        if (params.length > 0 && params[0].equals("-noSave")) {
            WorkspaceControllerImpl workspaceController = Lookup.getDefault().lookup(WorkspaceControllerImpl.class);
            workspaceController.setSaved(true);
//        }

        LifecycleManager.getDefault().exit();
    }
    
}
