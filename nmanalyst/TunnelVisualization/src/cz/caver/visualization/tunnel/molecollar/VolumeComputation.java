package cz.caver.visualization.tunnel.molecollar;

import com.caversoft.log.Log;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.asymmetric.crosssection.Volume;
import cz.caver.core.controller.ListenableRunnable;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.commons.lang3.mutable.MutableInt;

/**
 * The helper class for computation of tunnel volumes.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class VolumeComputation extends ListenableRunnable {

    /**
     * Log.
     */
    private static final Log log = new Log(VolumeComputation.class);
    /**
     * A file directory.
     */
    private final File dir;
    private final Tunnel tunnel;
    private final List<TunnelSnapshot> tunnelSnapshots;
    /**
     * DEBUG statistics.
     */
    private static AtomicInteger totalUncompressed = new AtomicInteger();
    private static AtomicInteger totalCompressed = new AtomicInteger();

    public VolumeComputation(File dir, Tunnel tunnel, List<TunnelSnapshot> tunnelSnapshots) {
        super(tunnelSnapshots.size());
        this.dir = dir;
        this.tunnel = tunnel;
        this.tunnelSnapshots = tunnelSnapshots;
    }

    @Override
    public void run() {
        // statistics
        MutableInt uncompressed = new MutableInt();
        MutableInt compressed = new MutableInt();

        for (TunnelSnapshot ts : tunnelSnapshots) {
            try {
                // check for cancellation
                if (Thread.interrupted()) {
                    return;
                }
                
                Volume.save(dir, tunnel, ts, uncompressed, compressed);

                // report progress
                progress(1);

                // DEBUG statistics
//                totalUncompressed.addAndGet(uncompressed.intValue());
//                totalCompressed.addAndGet(compressed.intValue());
            } catch (IOException ex) {
                log.error("Unable to save tunnel surface", ex);
            }
        }

        // DEBUG
//        synchronized (lock) {
//            System.out.println("Total computed volumes: " + computed.get());
//            System.out.println("Avg uncomporessed size: " + getAvgUncompressed());
//            System.out.println("Avg comporessed size: " + getAvgCompressed());
//        }
    }

    // DEBUG
//    private double getAvgUncompressed() {
//        return totalUncompressed.get() / (double) computed.get();
//    }
//
//    private double getAvgCompressed() {
//        return totalCompressed.get() / (double) computed.get();
//    }

}
