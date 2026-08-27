package cz.caver.nma.tunnel;

import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.StorableTunnel;
import com.caversoft.tunnel.model.StorableTunnelSnapshot;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import com.thoughtworks.xstream.XStream;
import com.thoughtworks.xstream.io.xml.DomDriver;
import java.io.File;
import javax.vecmath.Vector4f;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Regression test for swept tunnel snapshots surviving a workspace round-trip
 * on a CAVER 3 derived tunnel.
 *
 * <p>THE BUG. A CAVER 3 tunnel result is saved by copying only its CAVER 3
 * output directory; the tunnel geometry is rebuilt from that directory on load.
 * The save gate therefore skipped snapshots for any tunnel result carrying a
 * computation directory, and the restore side skipped the stored snapshots
 * whenever CAVER 3 had reloaded successfully. That is correct while the tunnel
 * still holds the geometry CAVER 3 produced. It stops being correct the moment
 * an NMA trajectory sweep REPLACES the tunnel's snapshot list: the swept
 * geometry exists in no output directory, so it was written nowhere and came
 * back as the single base snapshot while the structure still had all its
 * frames. This was never a regression - it is a case CAVER 3 tunnels never
 * covered.</p>
 *
 * <p>THE FIX, AND WHY THE MARKER IS PERSISTED. A boolean on the tunnel records
 * that a sweep replaced its snapshots. It gates both halves: the save writes
 * the snapshots, and the restore installs them over the CAVER 3 rebuild. The
 * marker has to travel with the workspace rather than living only in memory,
 * because a user may load a workspace, compute nothing, and save again - and
 * that second save must re-persist the geometry without recomputing it. A
 * transient flag would be false by then and the snapshots would be lost on the
 * second save. {@link #loadThenSaveUnchangedStillPersistsTheGeometry} is the
 * assertion a transient flag fails.</p>
 *
 * <p>WHAT IS PRODUCTION CODE HERE. The decision
 * ({@link TunnelController#shouldPersistSnapshots}) and the snapshot restore
 * ({@link TunnelController#restoreSnapshots}) are called directly. The two
 * lines that copy snapshots into a storable, and the line that restores the
 * marker, are inline inside {@code TunnelController.save}/{@code load}, which
 * need a WorkspaceController, a LoadContext, a live Structure and a real CAVER 3
 * output directory to run and so cannot be driven headlessly. {@link #saveTunnel}
 * and {@link #reloadTunnel} below mirror those inline blocks exactly. What this
 * test therefore does NOT cover is the surrounding workspace plumbing: that the
 * save is reached, that {@code caver3Reloaded} is true for a real CAVER 3
 * result, and that XStream writes the new field into a real .cws. Those are
 * covered by the app run.</p>
 *
 * @author pierreb
 */
public class SweptTunnelSnapshotPersistenceTest {

    /** Frame count of the sweep on 4TPO: the structure's snapshot count. */
    private static final int SWEPT_FRAMES = 17;
    private static final int CAVER_ID = 25;

    // =====================================================================
    // Save side
    // =====================================================================

    /**
     * The bug, on the save side. A CAVER 3 tunnel whose snapshots came from a
     * sweep must be persisted in full. Fails before the fix: the gate saw a
     * non-null computation directory and wrote zero snapshots.
     */
    @Test
    public void sweptCaver3TunnelPersistsAllItsSnapshots() {
        TunnelResult tr = caver3Result();
        Tunnel t = tunnelWithSnapshots(SWEPT_FRAMES, true);

        assertTrue("a swept CAVER 3 tunnel must be persisted",
                TunnelController.shouldPersistSnapshots(tr, t));

        StorableTunnel st = saveTunnel(tr, t);
        assertEquals(SWEPT_FRAMES, st.tunnelSnapshots.size());
        assertTrue("the marker itself must be persisted", st.snapshotsFromTrajectorySweep);
    }

    /**
     * Control A, pinning the pre-existing path: a tunnel with no computation
     * directory has nothing to be rebuilt from, so it was always saved in full
     * and still is - marker or no marker.
     */
    @Test
    public void tunnelWithoutComputationDirectoryIsStillPersisted() {
        TunnelResult tr = new TunnelResult(); // no computation directory
        Tunnel t = tunnelWithSnapshots(SWEPT_FRAMES, false);

        assertTrue(TunnelController.shouldPersistSnapshots(tr, t));
        assertEquals(SWEPT_FRAMES, saveTunnel(tr, t).tunnelSnapshots.size());
    }

    /**
     * Control B, pinning that ONLY the marker changes behaviour: an untouched
     * CAVER 3 tunnel is still skipped, so workspaces do not grow with geometry
     * the output directory already restores.
     */
    @Test
    public void untouchedCaver3TunnelIsStillSkipped() {
        TunnelResult tr = caver3Result();
        Tunnel t = tunnelWithSnapshots(1, false);

        assertFalse(TunnelController.shouldPersistSnapshots(tr, t));
        assertEquals(0, saveTunnel(tr, t).tunnelSnapshots.size());
    }

    // =====================================================================
    // Restore side
    // =====================================================================

    /**
     * The bug, on the restore side. CAVER 3 rebuilds the tunnel with its single
     * base snapshot; the stored swept set supersedes it. The stored set is the
     * WHOLE geometry, not a delta - the sweep replaces the snapshot list
     * wholesale - so the rebuilt snapshot is replaced rather than appended to.
     * Fails before the fix: the stored snapshots were never read when CAVER 3
     * had reloaded.
     */
    @Test
    public void storedSweptSnapshotsSupersedeTheCaver3Rebuild() {
        StorableTunnel st = saveTunnel(caver3Result(), tunnelWithSnapshots(SWEPT_FRAMES, true));

        Tunnel rebuilt = tunnelWithSnapshots(1, false); // what CAVER 3 gives back
        assertEquals(1, rebuilt.getTunnelSnapshotCount());

        TunnelController.restoreSnapshots(st, rebuilt);

        assertEquals(SWEPT_FRAMES, rebuilt.getTunnelSnapshotCount());
        // geometry, not just count: frame 9 keeps the radius it was swept with
        assertEquals(radiusOfFrame(9), rebuilt.getTunnelSnapshots().get(9).getSphere(0).w, 1e-6f);
        assertEquals(9, rebuilt.getTunnelSnapshots().get(9).getSnapshotId());
    }

    /**
     * Control: an empty storable must not reach the restore. Applying it WOULD
     * wipe the CAVER 3 rebuild, which is precisely why the load site guards on
     * a non-empty snapshot list before calling it. Asserting both halves keeps
     * that guard from being dropped as redundant.
     */
    @Test
    public void emptyStorableIsGuardedOutBecauseRestoringItWouldWipeTheRebuild() {
        StorableTunnel st = saveTunnel(caver3Result(), tunnelWithSnapshots(1, false));
        assertTrue("the load-site guard's predicate", st.tunnelSnapshots.isEmpty());

        Tunnel rebuilt = tunnelWithSnapshots(1, false);
        TunnelController.restoreSnapshots(st, rebuilt);
        assertEquals("restoring an empty storable would destroy the rebuild",
                0, rebuilt.getTunnelSnapshotCount());
    }

    // =====================================================================
    // The round-trip the persisted marker exists for
    // =====================================================================

    /**
     * The case found in the app: load a workspace, recompute NOTHING, save
     * again. The reloaded tunnel must still carry the marker, or the second
     * save silently drops the geometry. This is the assertion a transient
     * in-memory flag fails.
     */
    @Test
    public void loadThenSaveUnchangedStillPersistsTheGeometry() {
        TunnelResult tr = caver3Result();

        StorableTunnel firstSave = saveTunnel(tr, tunnelWithSnapshots(SWEPT_FRAMES, true));

        Tunnel reloaded = reloadTunnel(firstSave);
        assertEquals(SWEPT_FRAMES, reloaded.getTunnelSnapshotCount());
        assertTrue("the marker must survive the load", reloaded.isSnapshotsFromTrajectorySweep());

        // ... and now save again without touching anything
        StorableTunnel secondSave = saveTunnel(tr, reloaded);
        assertEquals("second save must not drop the swept geometry",
                SWEPT_FRAMES, secondSave.tunnelSnapshots.size());
        assertTrue(secondSave.snapshotsFromTrajectorySweep);
    }

    // =====================================================================
    // Old-workspace compatibility
    // =====================================================================

    /**
     * A workspace written before this field exists carries no such node. The
     * field is a primitive boolean, so XStream leaves it at {@code false},
     * which is the correct meaning: a tunnel saved back then was never swept.
     * No migration is needed, which matters because the migration framework is
     * inert ({@code XStreamMigrator.doDiff} returns an empty list).
     */
    @Test
    public void workspaceWrittenWithoutTheFieldLoadsWithTheMarkerFalse() {
        assertFalse("default for a freshly deserialized storable",
                new StorableTunnel().snapshotsFromTrajectorySweep);

        // DomDriver, not the default XPP3 driver: xmlpull is not on the test
        // classpath, and the driver is irrelevant to what is being asserted.
        XStream xs = new XStream(new DomDriver());
        xs.processAnnotations(StorableTunnel.class);
        String legacy
                = "<com.caversoft.tunnel.model.StorableTunnel>"
                + "  <priority>0</priority>"
                + "  <id>" + CAVER_ID + "</id>"
                + "  <name>tun_cl_025_1</name>"
                + "  <tunnelSnapshots class=\"java.util.ArrayList\"/>"
                + "</com.caversoft.tunnel.model.StorableTunnel>";

        StorableTunnel st = (StorableTunnel) xs.fromXML(legacy);

        assertEquals(CAVER_ID, st.id);
        assertEquals("tun_cl_025_1", st.name);
        assertFalse("absent field must mean 'not swept', not a load failure",
                st.snapshotsFromTrajectorySweep);
    }

    // =====================================================================
    // Fixtures
    // =====================================================================

    /** A tunnel result standing in for a CAVER 3 computation. */
    private static TunnelResult caver3Result() {
        TunnelResult tr = new TunnelResult();
        tr.setComputationDirectory(new File("out_20260815230509_outp"));
        return tr;
    }

    /**
     * A tunnel with {@code frames} snapshots, each holding one sphere whose
     * radius identifies the frame so geometry can be checked after a restore.
     */
    private static Tunnel tunnelWithSnapshots(int frames, boolean swept) {
        Tunnel t = new Tunnel(CAVER_ID);
        t.setName("tun_cl_025_1");
        for (int i = 0; i < frames; i++) {
            TunnelSnapshot ts = new TunnelSnapshot(CAVER_ID, i);
            ts.setName("tun_cl_025_1_frame_" + i);
            ts.addSphere(new Vector4f(50.137f, 20.023f, 71.007f, radiusOfFrame(i)));
            t.addTunnelSnapshot(ts);
        }
        t.setSnapshotsFromTrajectorySweep(swept);
        return t;
    }

    private static float radiusOfFrame(int i) {
        return 1.5f + 0.01f * i;
    }

    /**
     * Mirrors the save block in {@code TunnelController.save}: build the
     * storable, then copy the snapshots when the (production) decision says so.
     */
    private static StorableTunnel saveTunnel(TunnelResult tr, Tunnel t) {
        StorableTunnel st = new StorableTunnel(t);
        if (TunnelController.shouldPersistSnapshots(tr, t)) {
            for (TunnelSnapshot ts : t) {
                st.tunnelSnapshots.add(new StorableTunnelSnapshot(ts));
            }
        }
        return st;
    }

    /**
     * Mirrors the load block in {@code TunnelController.load} for a tunnel
     * CAVER 3 rebuilt: restore the marker unconditionally, then install the
     * stored snapshots when there are any.
     */
    private static Tunnel reloadTunnel(StorableTunnel st) {
        Tunnel rebuilt = tunnelWithSnapshots(1, false); // CAVER 3's rebuild
        rebuilt.setSnapshotsFromTrajectorySweep(st.snapshotsFromTrajectorySweep);
        if (!st.tunnelSnapshots.isEmpty()) {
            TunnelController.restoreSnapshots(st, rebuilt);
        }
        return rebuilt;
    }
}
