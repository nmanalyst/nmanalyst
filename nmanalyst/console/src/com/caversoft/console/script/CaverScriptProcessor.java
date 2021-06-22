package com.caversoft.console.script;

import com.caversoft.color.Color;
import com.caversoft.console.Console;
import com.caversoft.console.command.Command;
import com.caversoft.console.gui.ConsoleCallbackComponent;
import com.caversoft.console.gui.ConsoleTopComponent;
import java.awt.EventQueue;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 * Caver script processor.
 * 
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class CaverScriptProcessor implements ConsoleCallbackComponent {

    /**
     * Console.
     */
    private Console console = Lookup.getDefault().lookup(Console.class);
    /**
     * Settings.
     */
    private static boolean printTime = true;
    private static final DateFormat TIME_FORMAT = new SimpleDateFormat("HH:mm:ss");
    /**
     * Script.
     */
    private CaverScript script;
    /**
     * Command index.
     */
    private int command = 0;
    /**
     * Callback component. 
     */
    private ConsoleCallbackComponent ccc;

    private CaverScriptProcessor(CaverScript script, ConsoleCallbackComponent ccc) {
        this.script = script;
        this.ccc = ccc;
    }
    
    public static void runScript(CaverScript cs) {
        ConsoleTopComponent ctc = (ConsoleTopComponent) WindowManager.getDefault()
                .findTopComponent(ConsoleTopComponent.ID);
        
        new CaverScriptProcessor(cs, ctc).runScript();
    }

    private void runScript() {
        ccc.println("starting script: " + script.getFile().getAbsolutePath(), Color.BLUE, true);
        // run first command
        runCommand(0);
    }
    
    private void runCommand(int index) {
        try {
            Command cmd = script.getCommand(index);
            cmd.clearError();
            cmd.clearOutput();
            cmd.setParameters(script.getParameters(index));

            String params = cmd.getParameters() != null ? " " + cmd.getParameters() : "";
            printTimedLine(cmd.getCommandName() + params, Color.BLACK, false);
            
            console.notifyScriptRun(cmd, this);
            if (!cmd.isValid()) {
                finish(cmd.getError(), Color.RED);
                exitScript();
                return;
            }
            
            Command.Status status = cmd.run();
            if (status == Command.Status.FINISHED) {
                console.finish();
            }
        } catch (Exception ex) {
            printTimedLine(String.format("script ERROR (%s)", ex.getMessage()), Color.RED, true);
            exitScript();
        }
    }
    
    private void exitScript() {
        console.notifyScriptExit();
    }

    private void printTimedLine(String line, Color color, boolean prompt) {
        String timestamp = printTime ? "[" + TIME_FORMAT.format(new Date()) + "] " : "";
        ccc.println(String.format("%s%s", timestamp, line), color, !prompt);
    }

    @Override
    public void finish(String result, Color color) {
        Command cmd = script.getCommand(command);
        if (!cmd.getError().isEmpty()) {
            // handle error
            ccc.finish(cmd.getError(), Color.RED);
            exitScript();
        } else {
            // run next command or finish
            command++;
            if (command < script.getCommandsCount()) {
                EventQueue.invokeLater(() -> runCommand(command));
            } else {
                ccc.finish(result, color);
            }
        }
    }

    @Override
    public void print(String line, Color color) {
        ccc.print(line, color);
    }

    @Override
    public void println(String line, Color color) {
        ccc.println(line, color);
    }

    @Override
    public void println(String line, Color color, boolean withoutPrompt) {
        ccc.println(line, color, withoutPrompt);
    }
    
}
