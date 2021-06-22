package cz.visitlab.visualization.tunnel.molecollar;

import com.caversoft.log.Log;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.visitlab.core.controller.progress.ListenableRunnable;
import cz.visitlab.asymmetric.crosssection.Volume;
import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * A task for computation of tunnel volumes.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class VolumeComputationTask extends ListenableRunnable {

//==============================================================================
// Variables
//==============================================================================
    /**
     * Log.
     */
    private static final Log log = new Log(VolumeComputationTask.class);
    /**
     * The directory where the computed volumes will be stored.
     */
    private final File dir;
    /**
     * The tunnel for which the volumes should be computed.
     */
    private final Tunnel tunnel;
    /**
     * The list of snapshots for which the volumes should be computed.
     */
    private final List<TunnelSnapshot> snapshots;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link VolumeComputation} for specified values.
     *
     * @param dir       the directory where the computed volumes will be stored
     * @param tunnel    tunnel for which the volumes should be computed
     * @param snapshots list of snapshots for which the volumes should be computed
     */
    public VolumeComputationTask(File dir, Tunnel tunnel, List<TunnelSnapshot> snapshots) {
        super(snapshots.size());
        this.dir = dir;
        this.tunnel = tunnel;
        this.snapshots = snapshots;
    }

//==============================================================================
// ListenableRunnable
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the volumes will be computed.
     */
    @Override
    public void run() {
        for (TunnelSnapshot ts : snapshots) {
            try {
                // Checks for cancellation.
                if (Thread.interrupted()) {
                    return;
                }

                // Computes a volume.
                Volume.save(dir, tunnel, ts);

                // Reports the progress.
                progress(1);
            } catch (IOException ex) {
                log.error(String.format("Unable to save a tunnel volume for tunnel: '%s' and snapshots '%s'.", tunnel.getName(), ts.getSnapshotId()), ex);
            }
        }

    }
}
