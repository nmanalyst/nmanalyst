package com.caversoft.console.command.embedded;

import com.caversoft.console.command.AbstractCommand;

/**
 * Command waiting for yes or no enter
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class WaitCommand extends AbstractCommand {

    /**
     * Command name.
     */
    private final String CMD = "wait";

    public WaitCommand() {
        super.hidden = true;
        super.setCommandName(CMD);
    }

    @Override
    public String getDescripiton() {
        return "waits for confirmation from user - usefull when scripting";
    }

    @Override
    public String getHelp() {
        return "Waits for confirmation from user - usefull when scripting.";
    }

    @Override
    public void execute() {
        //Console console = Lookup.getDefault().lookup(Console.class);
        //console.println("provádí se dlouhý příkaz 5s");
        //Thread.sleep(5000);
        //console.println("ok dlouhý příkaz byl proveden.");

        waitForInput("To continue pres enter...");

        //output = "imput inserted:" + input;

    }
    
}
