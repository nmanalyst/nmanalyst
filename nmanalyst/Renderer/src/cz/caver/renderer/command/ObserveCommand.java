package cz.caver.renderer.command;

import com.caversoft.console.command.AbstractCommand;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.renderer.display.algorithm.TunnelObserver;
import org.openide.util.Lookup;
import org.openide.util.RequestProcessor;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ObserveCommand extends AbstractCommand {

    public ObserveCommand() {
        command = "observe";
        description = "Observes a tunnel";
        syntax.build();
        hidden = true;
    }

    @Override
    public String getDescripiton() {
        return "observes a tunnel";
    }

    @Override
    public void execute() {
        TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        Tunnel tunnel = tunnelController.getActiveDataItems().iterator().next();
        TunnelObserver observer = new TunnelObserver(tunnel.getTunnelSnapshotByIndex(0));

        RequestProcessor rp = new RequestProcessor("CA-Tunnel-Observer", 1, true);
        RequestProcessor.Task task = rp.create(observer);
        task.schedule(0);
    }

}
