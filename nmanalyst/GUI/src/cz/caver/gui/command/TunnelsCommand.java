package cz.caver.gui.command;

import com.caversoft.caverapi.caver3.api.Caver3Params;
import com.caversoft.console.Console;
import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.CommandHelper;
import com.caversoft.console.command.Syntax.RE;
import com.caversoft.console.variables.VariablesEngine;
import com.caversoft.sites.SiteController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.controller.selection.SelectionHelper;
import cz.caver.gui.functions.Functions;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class TunnelsCommand extends AbstractCommand {

    private StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
    private SiteController siteController = Lookup.getDefault().lookup(SiteController.class);
    private VariablesEngine variableEngine = Lookup.getDefault().lookup(VariablesEngine.class);

    public TunnelsCommand() {
        command = "tunnels";
        description = "Computes tunnels for the specified structure.";
        syntax.parameter(true, RE.STRUCTURE_IDENTIFIER).build();
        // examples
        addExample("tunnels 1cqw", "computes tunnels in structure 1cqw");
    }

    @Override
    public String getDescripiton() {
        return "computes tunnels for the structure";
    }

    @Override
    protected boolean hasValidParameters() {
        String[] params = CommandHelper.splitInputLine(parameters);
        if (!params[0].equals(CommandHelper.ALL)) {
            if (structureController.getStructure(params[0]) == null) {
                setError(CommandHelper.ERROR_NO_STRUCTURE);
                return false;
            }
        }
        return true;
    }

    @Override
    public Status run() {
        super.run();
        return Status.RUNNING;
    }
    
    @Override
    public void execute() {
        String[] params = CommandHelper.splitInputLine(parameters);

        // select structure
        final Structure structure = SelectionHelper.selectStructure(params[0]);
        structureController.setActiveStructure(structure);
        
        // get CAVER 3 parameters
        final Caver3Params caverParams = new Caver3Params(tunnelController.getParams());
        
        // compute tunnels
        CompletableFuture<?> tunnels = CompletableFuture.runAsync(() -> {            
            final CountDownLatch latch = new CountDownLatch(1);
            
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                if (!structure.isDynamic()) {
                    Functions.computeStaticTunnels(caverParams, false, latch::countDown);
                } else {
                    Functions.computeDynamicTunnels(caverParams, false, latch::countDown);
                }
            });
            
            try {
                latch.await();
            } catch (InterruptedException ex) {
                // TODO cancellation support
            }
        });
        
        // finish command
        finishAsync(tunnels);
    }
    
}
