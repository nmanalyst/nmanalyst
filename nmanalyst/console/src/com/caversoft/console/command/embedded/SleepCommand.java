package com.caversoft.console.command.embedded;

import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.Syntax.RE;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.CompletableFuture;

/**
 * Waits for a specified time period in milliseconds.
 *
 * @author <a href="mailto:author07@nmanalyst.invalid">Ondřej Strnad</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class SleepCommand extends AbstractCommand {

    /**
     * Command name.
     */
    private final String CMD = "sleep";
    /**
     * Waiting time period.
     */
    private int milliseconds = 0;

    public SleepCommand() {
        command = "sleep";
        description = "Waits for a time period given in milliseconds.";
        syntax.parameter(true, RE.INTEGER).build();
        // examples
        addExample("sleep 1000", "waits for 1 second");
    }

    @Override
    public String getDescripiton() {
        return "waits for a given period of time";
    }

    @Override
    public Status run() {
        super.run();
        return Status.RUNNING;
    }
    
    @Override
    public void execute() {
        CompletableFuture<?> finished = new CompletableFuture<>();
        
        Timer t = new Timer();
        t.schedule(new TimerTask() {
            @Override
            public void run() {
                finished.complete(null);
            }
        }, milliseconds);
        
        finishAsync(finished);
    }

    @Override
    public void setParameters(String params) {
        parameters = params;
        if (params != null) {
            milliseconds = Integer.parseInt(params);
        } else {
            milliseconds = 0;
        }
    }

}
