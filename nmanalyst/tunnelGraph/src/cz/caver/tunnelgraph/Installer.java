package cz.caver.tunnelgraph;

import cz.caver.tunnelgraph.tunnels.TunnelGraphController;
import org.openide.modules.ModuleInstall;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

public class Installer extends ModuleInstall {

    @Override
    public void restored() {
        // touch tunnel graph controller
        TunnelGraphController tunnelGraphController = Lookup.getDefault().lookup(TunnelGraphController.class);
        TunnelGraphTopComponent tc = (TunnelGraphTopComponent) WindowManager.getDefault().findTopComponent("TunnelGraphTopComponent");
    }
}
