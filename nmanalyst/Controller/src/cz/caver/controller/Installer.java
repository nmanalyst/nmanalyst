package cz.caver.controller;

import com.caversoft.configuration.Configuration;
import com.caversoft.console.Console;
import com.caversoft.console.variables.VariablesEngine;
import com.caversoft.console.variables.VariablesList;
import com.caversoft.console.variables.exceptions.VariableExistsException;
import com.caversoft.console.variables.types.ColorVariable;
import com.caversoft.console.variables.types.StringVariable;
import cz.caver.controller.command.DeleteCommand;
import cz.caver.controller.command.RenameCommand;
import cz.caver.controller.selection.color.SelectionColorController;
import org.openide.modules.ModuleInstall;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;

public class Installer extends ModuleInstall {

    @Override
    public void restored() {
        // touch selection color controller
        SelectionColorController selectionColorController = Lookup.getDefault().lookup(SelectionColorController.class);

        // register console commands
        Console console = Lookup.getDefault().lookup(Console.class);
        console.addCommand(new DeleteCommand());
        console.addCommand(new RenameCommand());

        VariablesEngine engine = Lookup.getDefault().lookup(VariablesEngine.class);
        try {
            engine.addVariable(new ColorVariable(VariablesList.BACKGROUND_COLOR, "background color of the rendering window"));

            StringVariable var = new StringVariable(VariablesList.CURRENT_DIRECTORY, "current working directory");
            Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
            var.setValue((String) configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR));
            engine.addVariable(var);
        } catch (VariableExistsException ex) {
            Exceptions.printStackTrace(ex);
        }
    }
}
