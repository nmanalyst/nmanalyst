package cz.caver.nma;

import com.caversoft.structure.tertiary.AtomPositions;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 * What a structure's trajectory showed, recorded when its frames were shown: which button built it, the modes and the
 * signs its sweep used, the amplitude, the chains, the side-chain span, each frame's coefficient, the NMA result it was
 * built from, its initial snapshot id, and, for every frame, the positions of every 20th atom by atom index (the first
 * atom included), as the frames held them. A saved workspace carries it with the trajectory; a reopen shows saved
 * frames only if they match its sample.
 */
public final class ShownTrajectory {

    /** Every this many atoms by atom index, from the first, the sample holds the positions. */
    public static final int SAMPLE_STEP = 20;
    /** A reopened frame matches the record when every sampled atom is within this distance (A) of its sample. */
    public static final double REOPEN_TOLERANCE = 0.001;

    public static final String MODE_PANEL = "mode panel";
    public static final String CNMV = "CNMV";

    public final String button;
    /** The modes' numbers (1-based), in the order the labels name them. */
    public final List<Integer> modes;
    /** One sign (+1 or -1) per mode, as the sweep used them. */
    public final List<Float> signs;
    public final float amplitude;
    public final int trajRangeNegPos;
    public final List<String> chains;
    public final int sideChainSpan;
    public final int frameCount;
    public final List<Float> coefficients;
    public final int nmaResultId;
    public final int initialSnapshotId;
    public final int sampleStep;
    /** frameCount x sampled atoms x (x, y, z). */
    private final float[] sample;

    public ShownTrajectory(String button, List<Integer> modes, List<Float> signs, float amplitude, int trajRangeNegPos,
            List<String> chains, int sideChainSpan, List<Float> coefficients, int nmaResultId, int initialSnapshotId,
            int sampleStep, int frameCount, float[] sample) {
        this.button = button;
        this.modes = Collections.unmodifiableList(new ArrayList<>(modes));
        this.signs = Collections.unmodifiableList(new ArrayList<>(signs));
        this.amplitude = amplitude;
        this.trajRangeNegPos = trajRangeNegPos;
        this.chains = Collections.unmodifiableList(new ArrayList<>(chains));
        this.sideChainSpan = sideChainSpan;
        this.coefficients = Collections.unmodifiableList(new ArrayList<>(coefficients));
        this.nmaResultId = nmaResultId;
        this.initialSnapshotId = initialSnapshotId;
        this.sampleStep = sampleStep;
        this.frameCount = frameCount;
        this.sample = sample.clone();
    }

    /** The sample of every frame: the positions of every step-th atom by atom index, the first included. */
    public static float[] sample(AtomPositions positions, int step) {
        int frames = positions.getSnapshotCount();
        int atoms = frames == 0 ? 0 : positions.getSnapshot(0).size();
        int sampled = (atoms + step - 1) / step;
        float[] out = new float[frames * sampled * 3];
        int i = 0;
        for (int f = 0; f < frames; f++) {
            List<Vector3f> frame = positions.getSnapshot(f);
            for (int a = 0; a < atoms; a += step) {
                Vector3f p = frame.get(a);
                out[i++] = p.x;
                out[i++] = p.y;
                out[i++] = p.z;
            }
        }
        return out;
    }

    public float[] getSample() {
        return sample.clone();
    }

    /** The modes' numbers, each negative where its sign is (the labels' numbers). */
    public List<Integer> signedModes() {
        List<Integer> signed = new ArrayList<>(modes.size());
        for (int i = 0; i < modes.size(); i++) {
            signed.add(i < signs.size() && Math.signum(signs.get(i)) == -1f ? -modes.get(i) : modes.get(i));
        }
        return signed;
    }

    /** How far frames are from the record's sample: the largest distance, its frame and atom, or why they cannot match. */
    public static final class Difference {

        public final double largest;
        public final int frame;
        public final int atom;
        public final String mismatch;

        Difference(double largest, int frame, int atom, String mismatch) {
            this.largest = largest;
            this.frame = frame;
            this.atom = atom;
            this.mismatch = mismatch;
        }

        public boolean within(double tolerance) {
            return mismatch == null && largest <= tolerance;
        }

        @Override
        public String toString() {
            return mismatch != null ? mismatch
                    : String.format("largest difference %.4f A at frame %d, atom index %d", largest, frame, atom);
        }
    }

    /** Compares saved frames with the record's sample, every sampled atom of every frame. */
    public Difference compare(AtomPositions positions) {
        List<List<Vector3f>> frames = new ArrayList<>(positions.getSnapshotCount());
        for (int f = 0; f < positions.getSnapshotCount(); f++) {
            frames.add(positions.getSnapshot(f));
        }
        return compare(frames, "the saved frames");
    }

    /**
     * Compares frames, each the positions of every atom by atom index (a rebuild's, before they are shown), with the
     * record's sample, every sampled atom of every frame; what names them in a mismatch.
     */
    public Difference compare(List<List<Vector3f>> positions, String what) {
        int frames = positions.size();
        if (frames != frameCount) {
            return new Difference(Double.NaN, -1, -1, what + " are " + frames + ", the record's " + frameCount);
        }
        int atoms = frames == 0 ? 0 : positions.get(0).size();
        int sampled = (atoms + sampleStep - 1) / sampleStep;
        if (sample.length != frames * sampled * 3) {
            return new Difference(Double.NaN, -1, -1, what + " hold " + atoms + " atoms, which the record's"
                    + " sample does not fit (" + sample.length + " values, " + frames * sampled * 3 + " expected)");
        }
        int i = 0;
        double largest = 0;
        int atFrame = 0;
        int atAtom = 0;
        for (int f = 0; f < frames; f++) {
            List<Vector3f> frame = positions.get(f);
            if (frame.size() != atoms) {
                return new Difference(Double.NaN, -1, -1, what + ": frame " + f + " holds " + frame.size()
                        + " atoms, frame 0 " + atoms);
            }
            for (int a = 0; a < atoms; a += sampleStep) {
                Vector3f p = frame.get(a);
                double dx = p.x - sample[i++];
                double dy = p.y - sample[i++];
                double dz = p.z - sample[i++];
                double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (!(d <= largest)) {
                    largest = d;
                    atFrame = f;
                    atAtom = a;
                }
            }
        }
        return new Difference(largest, atFrame, atAtom, null);
    }

    /** Writes the record into a saved trajectory. */
    public void writeTo(StorableNMATrajectory trajectory) {
        trajectory.shownBy = button;
        trajectory.shownModes = new ArrayList<>(modes);
        trajectory.shownSigns = new ArrayList<>(signs);
        trajectory.shownAmplitude = amplitude;
        trajectory.shownTrajRangeNegPos = trajRangeNegPos;
        trajectory.shownChains = new ArrayList<>(chains);
        trajectory.shownSideChainSpan = sideChainSpan;
        trajectory.shownFrameCount = frameCount;
        trajectory.shownCoefficients = new ArrayList<>(coefficients);
        trajectory.shownNmaResultId = nmaResultId;
        trajectory.shownInitialSnapshotId = initialSnapshotId;
        trajectory.shownSampleStep = sampleStep;
        trajectory.shownSample = new ArrayList<>(sample.length);
        for (float value : sample) {
            trajectory.shownSample.add(value);
        }
    }

    /** The record a saved trajectory carries, or null (a file saved before records, or an incomplete one). */
    public static ShownTrajectory readFrom(StorableNMATrajectory t) {
        if (t == null || t.shownBy == null || t.shownModes == null || t.shownSigns == null || t.shownAmplitude == null
                || t.shownTrajRangeNegPos == null || t.shownChains == null || t.shownSideChainSpan == null
                || t.shownFrameCount == null || t.shownCoefficients == null || t.shownNmaResultId == null
                || t.shownInitialSnapshotId == null || t.shownSampleStep == null || t.shownSampleStep <= 0
                || t.shownSample == null) {
            return null;
        }
        float[] sample = new float[t.shownSample.size()];
        for (int i = 0; i < sample.length; i++) {
            Float value = t.shownSample.get(i);
            if (value == null) {
                return null;
            }
            sample[i] = value;
        }
        return new ShownTrajectory(t.shownBy, t.shownModes, t.shownSigns, t.shownAmplitude, t.shownTrajRangeNegPos,
                t.shownChains, t.shownSideChainSpan, t.shownCoefficients, t.shownNmaResultId, t.shownInitialSnapshotId,
                t.shownSampleStep, t.shownFrameCount, sample);
    }
}
