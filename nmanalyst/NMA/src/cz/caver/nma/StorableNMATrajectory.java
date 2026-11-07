package cz.caver.nma;

import com.caversoft.structure.tertiary.AtomPositions;
import com.caversoft.structure.tertiary.FastAtomPositions;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import javax.vecmath.Vector3f;
import com.caversoft.log.Log;

/**
 * Storable representation of normal mode trajectories. This class stores the
 * essential data needed to restore or reconstruct a normal mode trajectory.
 */
@WorkspaceType(uuid = "349beaef-eacc-402f-8528-3b6726609f12",
        fieldOrder = {"amplitude", "trajRangeNegPos", "chainIdentifiers", "sourceFilePattern",
            "snapshotCount", "persistAtomPositions", "isCompressed",
            "atomPositionsData", "compressedAtomPositionsData",
            "initialSnapshotId", "externalDataFile", "activeTrajectoryModes",
            "shownBy", "shownModes", "shownSigns", "shownAmplitude", "shownTrajRangeNegPos", "shownChains", "shownSideChainSpan",
            "shownFrameCount", "shownCoefficients", "shownNmaResultId", "shownInitialSnapshotId", "shownSampleStep", "shownSample"})
public class StorableNMATrajectory implements Serializable {

    private static final Log LOG = new Log(StorableNMATrajectory.class);

    /**
     * The amplitude used for trajectory computation
     */
    @XStreamAlias("amplitude")
    public float amplitude;

    /**
     * The number of snapshots in the negative/positive directions (total =
     * 2*trajRangeNegPos)
     */
    @XStreamAlias("trajRangeNegPos")
    public int trajRangeNegPos;

    @XStreamAlias("chainIdentifiers")
    public List<String> chainIdentifiers; // List of chain IDs (e.g., "A", "B") used for this trajectory

    /**
     * The base filename pattern for trajectory sources
     */
    @XStreamAlias("sourceFilePattern")
    public String sourceFilePattern;

    /**
     * Total number of snapshots in the trajectory
     */
    @XStreamAlias("snapshotCount")
    public int snapshotCount;

    /**
     * Whether full atom positions are stored (vs. recomputation)
     */
    @XStreamAlias("persistAtomPositions")
    public boolean persistAtomPositions;

    /**
     * Whether the atom positions data is compressed
     */
    @XStreamAlias("isCompressed")
    public boolean isCompressed;

    /**
     * Serialized atom positions data (if persistAtomPositions is true and not
     * compressed)
     */
    @XStreamAlias("atomPositionsData")
    public List<List<SerializableVector3f>> atomPositionsData;

    /**
     * Compressed atom positions data (if persistAtomPositions is true and
     * compressed)
     */
    @XStreamAlias("compressedAtomPositionsData")
    public byte[] compressedAtomPositionsData;

    /**
     * The initial (mid-point) snapshot ID used as reference
     */
    @XStreamAlias("initialSnapshotId")
    public int initialSnapshotId;

    /**
     * Reference to external data file (for alternative storage approach)
     */
    @XStreamAlias("externalDataFile")
    public String externalDataFile;

    /**
     * Mode numbers used in the trajectory (for reconstruction)
     */
    @XStreamAlias("activeTrajectoryModes")
    public List<Integer> activeTrajectoryModes;

    /*
     * The record of what was shown (ShownTrajectory), written when the trajectory's frames were shown; all null in a
     * file saved before it. A reopen shows saved frames only if they match its sample.
     */

    @XStreamAlias("shownBy")
    public String shownBy;

    @XStreamAlias("shownModes")
    public List<Integer> shownModes;

    @XStreamAlias("shownSigns")
    public List<Float> shownSigns;

    @XStreamAlias("shownAmplitude")
    public Float shownAmplitude;

    @XStreamAlias("shownTrajRangeNegPos")
    public Integer shownTrajRangeNegPos;

    @XStreamAlias("shownChains")
    public List<String> shownChains;

    @XStreamAlias("shownSideChainSpan")
    public Integer shownSideChainSpan;

    @XStreamAlias("shownFrameCount")
    public Integer shownFrameCount;

    @XStreamAlias("shownCoefficients")
    public List<Float> shownCoefficients;

    @XStreamAlias("shownNmaResultId")
    public Integer shownNmaResultId;

    @XStreamAlias("shownInitialSnapshotId")
    public Integer shownInitialSnapshotId;

    @XStreamAlias("shownSampleStep")
    public Integer shownSampleStep;

    // floats, as the frames are: a byte array comes back empty from a workspace load (its array converter reads none)
    @XStreamAlias("shownSample")
    public List<Float> shownSample;

    /**
     * Default constructor for deserialization
     */
    public StorableNMATrajectory() {
        // For deserialization
    }

    /**
     * Constructor for creating a StorableTrajectory with minimal data (for
     * recomputation)
     */
    public StorableNMATrajectory(float amplitude, int trajRangeNegPos, List<String> chainIdentifiers,
            String sourceFilePattern, int snapshotCount,
            int initialSnapshotId, List<Integer> activeModes) {
        this.amplitude = amplitude;
        this.trajRangeNegPos = trajRangeNegPos;
        this.chainIdentifiers = chainIdentifiers;
        this.sourceFilePattern = sourceFilePattern;
        this.snapshotCount = snapshotCount;
        this.initialSnapshotId = initialSnapshotId;
        this.activeTrajectoryModes = activeModes;
        this.persistAtomPositions = false;
    }

    /**
     * Constructor for creating a StorableTrajectory with full atom positions
     */
    public StorableNMATrajectory(float amplitude, int trajRangeNegPos, List<String> chainIdentifiers,
            String sourceFilePattern, int snapshotCount,
            int initialSnapshotId, List<Integer> activeModes,
            AtomPositions positions, boolean useCompression) {
        this(amplitude, trajRangeNegPos, chainIdentifiers, sourceFilePattern, snapshotCount, initialSnapshotId, activeModes);

        if (positions != null) {
            this.persistAtomPositions = true;
            storeAtomPositions(positions, useCompression);
        }
    }

    /**
     * Store atom positions data, optionally using compression
     */
    private void storeAtomPositions(AtomPositions positions, boolean useCompression) {
        this.atomPositionsData = new ArrayList<>(positions.getSnapshotCount());

        // Convert all snapshots to serializable form
        for (int i = 0; i < positions.getSnapshotCount(); i++) {
            List<Vector3f> snapshot = positions.getSnapshot(i);
            List<SerializableVector3f> serializableSnapshot = new ArrayList<>(snapshot.size());

            for (Vector3f vec : snapshot) {
                serializableSnapshot.add(new SerializableVector3f(vec));
            }

            atomPositionsData.add(serializableSnapshot);
        }

        // Apply compression if requested
        if (useCompression) {
            compressAtomPositionsData();
        }
    }

    /**
     * Compress atom positions data to reduce storage size
     */
    public void compressAtomPositionsData() {
        if (!persistAtomPositions || atomPositionsData == null) {
            return;
        }

        try {
            // Convert to byte array
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ObjectOutputStream oos = new ObjectOutputStream(baos);
            oos.writeObject(atomPositionsData);
            oos.close();

            // Compress
            byte[] uncompressedData = baos.toByteArray();
            byte[] compressedData = gzipCompress(uncompressedData);

            // Store compressed data and clear original
            this.compressedAtomPositionsData = compressedData;
            this.atomPositionsData = null;
            this.isCompressed = true;

        } catch (IOException e) {
            LOG.error("Failed to compress atom positions data", e);
        }
    }

    /**
     * Decompress atom positions data when needed
     */
    @SuppressWarnings("unchecked")
    public void decompressAtomPositionsData() {
        if (!isCompressed || compressedAtomPositionsData == null) {
            return;
        }

        try {
            // Decompress
            byte[] decompressedData = gzipDecompress(compressedAtomPositionsData);

            // Convert back to object
            ByteArrayInputStream bais = new ByteArrayInputStream(decompressedData);
            ObjectInputStream ois = new ObjectInputStream(bais);
            this.atomPositionsData = (List<List<SerializableVector3f>>) ois.readObject();
            ois.close();

            // Clear compressed data
            this.compressedAtomPositionsData = null;
            this.isCompressed = false;

        } catch (IOException | ClassNotFoundException e) {
            LOG.error("Failed to decompress atom positions data", e);
        }
    }

    /**
     * Create AtomPositions from stored data
     */
    public AtomPositions createAtomPositions() {
        if (!persistAtomPositions) {
            return null;
        }

        // Decompress if necessary
        if (isCompressed) {
            decompressAtomPositionsData();
            if (atomPositionsData == null) {
                LOG.error("Failed to decompress atom positions data");
                return null;
            }
        }

        FastAtomPositions positions = new FastAtomPositions();

        for (List<SerializableVector3f> serializableSnapshot : atomPositionsData) {
            List<Vector3f> snapshot = new ArrayList<>(serializableSnapshot.size());

            for (SerializableVector3f serVec : serializableSnapshot) {
                snapshot.add(serVec.toVector3f());
            }

            positions.addSnapshot(snapshot);
        }

        return positions;
    }

    /**
     * Generate source files list based on pattern and amplitudes
     */
    public List<File> generateSourceFiles() {
        List<File> sources = new ArrayList<>(snapshotCount);

        // Extract base filename
        File baseFile = new File(sourceFilePattern);

        // Calculate step size based on amplitude and range
        float step = amplitude / (trajRangeNegPos / 2f);

        // Generate filenames for first half (including middle)
        for (int i = 0; i <= trajRangeNegPos; i++) {
            float currentAmplitude = -amplitude + (i * step);
            sources.add(new File(baseFile.getAbsolutePath() + currentAmplitude));
        }

        // Generate filenames for second half (oscillation back)
        for (int i = trajRangeNegPos - 1; i >= 0; i--) {
            float currentAmplitude = -amplitude + (i * step);
            sources.add(new File(baseFile.getAbsolutePath() + "_2_" + currentAmplitude));
        }

        return sources;
    }

    /**
     * Helper method to compress data using GZIP
     */
    private byte[] gzipCompress(byte[] uncompressedData) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (GZIPOutputStream gzos = new GZIPOutputStream(baos)) {
            gzos.write(uncompressedData);
        }
        return baos.toByteArray();
    }

    /**
     * Helper method to decompress GZIP data
     */
    private byte[] gzipDecompress(byte[] compressedData) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ByteArrayInputStream bais = new ByteArrayInputStream(compressedData);
                GZIPInputStream gzis = new GZIPInputStream(bais)) {

            byte[] buffer = new byte[1024];
            int len;
            while ((len = gzis.read(buffer)) > 0) {
                baos.write(buffer, 0, len);
            }
        }
        return baos.toByteArray();
    }

    /**
     * Serializable wrapper for Vector3f
     */
    public static class SerializableVector3f implements Serializable {

        public float x, y, z;

        public SerializableVector3f() {
            // For deserialization
        }

        public SerializableVector3f(Vector3f vec) {
            this.x = vec.x;
            this.y = vec.y;
            this.z = vec.z;
        }

        public Vector3f toVector3f() {
            return new Vector3f(x, y, z);
        }
    }
}
