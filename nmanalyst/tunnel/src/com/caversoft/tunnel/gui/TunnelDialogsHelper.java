package com.caversoft.tunnel.gui;

import com.caversoft.core.gui.dialog.Dialogs;
import org.openide.NotifyDescriptor;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class TunnelDialogsHelper {

    public static final String TUNNEL_COMPUTATION_TITLE = "Tunnel Computation";
    
    public static void channelComputationFailed(Exception ex) {
        Dialogs.showMessageDialog("<html><body>Channel computation failed!<br />" + ex.getMessage() + "</body></html>",
                TUNNEL_COMPUTATION_TITLE,
                NotifyDescriptor.ERROR_MESSAGE);
    }

    public static void startingPointOutsideTheStructure() {
        Dialogs.showMessageDialog("<html><body>Channel computation failed! Starting point outside of the protein structure.</body></html>",
                TUNNEL_COMPUTATION_TITLE,
                NotifyDescriptor.ERROR_MESSAGE);
    }

    public static void sitesTooClose() {
        Dialogs.showMessageDialog("<html><body>Selected sites are too close!</body></html>",
                TUNNEL_COMPUTATION_TITLE,
                NotifyDescriptor.ERROR_MESSAGE);
    }

    public static void noTunnelsFound() {
        Dialogs.showMessageDialog("<html><body>No tunnels were found in the given directory due to one of the following reasons:<br />   - results were computed on different structure<br />   - results were computed by an incompatible older version<br />Please, try again.</body></html>",
                TUNNEL_COMPUTATION_TITLE,
                NotifyDescriptor.ERROR_MESSAGE);
    }
    
    public static void noSnapshotsFound(int from, int to) {
        Dialogs.showMessageDialog("No snapshots found from frame " + from + " to frame " + to + ".",
                TUNNEL_COMPUTATION_TITLE,
                NotifyDescriptor.INFORMATION_MESSAGE);
    }
    
}
