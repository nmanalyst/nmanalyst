package cz.caver.nma.verify;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.CRC32;
import javax.vecmath.Vector4f;

/**
 * Reusable, platform-free comparator for NMA chart data files (the on-disk
 * {@code .dat} main file and its sibling {@code .dat.sphere} geometry file).
 *
 * <p>This is both the Task 3 localizer (run {@link #main(String[])} on two
 * {@code .dat} files to see which column moved) and the engine behind the
 * fixture-driven regression test. It has no NetBeans platform or NMAController
 * dependency: only {@code java.io}, {@code java.util.zip.CRC32} and
 * {@code javax.vecmath.Vector4f} (a plain library, used to index spheres). It is
 * therefore unit-testable and runnable as a standalone main.</p>
 *
 * <p><b>Wire format.</b> The record layout is read straight from the exporters
 * (SingleNMAChartExport / CombineNMAChartExport) and matches the byte counts
 * exactly. The full existing readers cannot be reused here because they build
 * {@code NMADataItem} objects and need a live controller, mode map and
 * structure; this engine mirrors only the same big-endian
 * {@code DataInputStream} format that {@code createSphereDebugFile} also reads.
 * Every field is big-endian ({@code java.io.DataInput} is always big-endian).</p>
 *
 * <ul>
 * <li>Header (both types): three {@code readUTF} strings. Header 1 identifies the
 * type ("Single ..." vs "Combine ...").</li>
 * <li>SNMV: {@code readInt(modeCount)}, {@code readInt(sphereCount)}; then per
 * record: {@code double modeNumber}, {@code double overlap},
 * {@code double radius}, {@code double radiusChange}, {@code double fluctuation}
 * (40 bytes/record).</li>
 * <li>CNMV: {@code readInt(modeCombinationCount)}, {@code readInt(sphereCount)},
 * {@code readInt(nModes)}, then {@code nModes} mode-number ints; then per record:
 * {@code nModes} {@code float} phases, {@code double overlap},
 * {@code double radius}, {@code double radiusChange}, {@code double fluctuation}
 * ({@code nModes*4 + 32} bytes/record).</li>
 * <li>The sphere goes to the sibling {@code .dat.sphere} file, one
 * {@code ObjectOutputStream}-serialized {@code Vector4f} per record.</li>
 * </ul>
 *
 * <p>The overlap column is the TEST column (it holds the deformation value,
 * written via {@code getSphereOverlap()} which never consults the display
 * toggle). radius, radiusChange and fluctuation are CONTROL columns.</p>
 *
 * @author pierreb
 */
public final class NMAChartDatComparator {

    /** Chart type, detected from the first header string. */
    public enum ChartType {
        SNMV, CNMV
    }

    /**
     * What KIND of difference a candidate {@code .dat} has against the golden.
     *
     * <p>The distinction that matters is the last constant. The parser reads and
     * DISCARDS the CNMV per-record phase floats, so a change confined to them is
     * invisible to every value column. It is still a real difference, and the
     * only evidence of it is a whole-file CRC32 that moved while all four columns
     * stayed bit-identical.</p>
     */
    public enum DatVerdict {
        /** Same record count, same four value columns, same whole-file CRC32. */
        IDENTICAL,
        /**
         * The candidate is not the same CHART: a different chart type, a different
         * chart shape, a different mode set, or a path naming a different structure
         * or tunnel. Outranks every value verdict, because comparing values across
         * two different charts produces differences that read as regressions.
         */
        WRONG_FILE,
        /**
         * The files hold a different number of records, so cell-for-cell column
         * verdicts would be meaningless. Outranks every other verdict.
         */
        RECORD_COUNT_DIFFERS,
        /** At least one of overlap / radius / radiusChange / fluctuation moved. */
        VALUE_COLUMNS_DIFFER,
        /**
         * Every value column is bit-identical and the file still differs. For a
         * CNMV {@code .dat} the candidate bytes are the per-record phase floats,
         * the combination's mode-number ints, and the header strings — in that
         * order of likelihood, since the phases are the only per-record field
         * outside the columns.
         */
        NON_COLUMN_BYTES_DIFFER
    }

    /**
     * The four quantitative value columns parsed from a {@code .dat} file, plus
     * the identity fields the header carries.
     *
     * <p><b>What identity the file actually holds.</b> The header is three fixed
     * {@code writeUTF} strings ("# Combine Normal Mode Chart from NMAnalyst",
     * "# Description: " with an empty description at the call site, and a format
     * line), then the chart shape and the combination's mode numbers. There is NO
     * structure name, NO tunnel name or id, NO amplitude and NO reference snapshot
     * id anywhere in the {@code .dat}, and the {@code .dat.sphere} is bare
     * serialized {@code Vector4f} geometry with no labels either. So content can
     * establish the chart type, the shape and the mode set — and nothing more.</p>
     */
    public static final class ParsedChart {

        public final ChartType type;
        public final int itemCount;
        /** CNMV: mode-combination count. SNMV: mode count. */
        public final int modeCombinationCount;
        public final int sphereCount;
        /** ZERO-BASED mode numbers ({@code NMA.getNumber()}); the UI shows these +1. Empty for SNMV. */
        public final int[] modeNumbers;
        public final double[] overlap;
        public final double[] radius;
        public final double[] radiusChange;
        public final double[] fluctuation;

        ParsedChart(ChartType type, int modeCombinationCount, int sphereCount, int[] modeNumbers,
                double[] overlap, double[] radius, double[] radiusChange, double[] fluctuation) {
            this.type = type;
            this.itemCount = overlap.length;
            this.modeCombinationCount = modeCombinationCount;
            this.sphereCount = sphereCount;
            this.modeNumbers = modeNumbers;
            this.overlap = overlap;
            this.radius = radius;
            this.radiusChange = radiusChange;
            this.fluctuation = fluctuation;
        }

        /** @return the mode numbers as the UI labels them (stored value + 1). */
        public String modesAsDisplayed() {
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < modeNumbers.length; i++) {
                sb.append(i == 0 ? "" : ", ").append(modeNumbers[i] + 1);
            }
            return sb.append(']').toString();
        }
    }

    /**
     * The structure directory and tunnel index recovered from an exported chart's
     * FILENAME.
     *
     * <p>This is the only place the tunnel identity exists. Two charts on
     * different tunnels of one structure, same mode set, are byte-comparable and
     * content-identical in every header field; only the name
     * {@code <structureDir>_combine-nma_tunnel_<N>.dat} tells them apart. The
     * exporter builds it at NMAController's CNMV export as
     * {@code cleanStructureName + "_combine-nma" + "_tunnel_" + tunnel.getId()},
     * where {@code getId()} is the CAVER cluster id.</p>
     */
    public static final class ExporterPath {

        public final String structureDir;
        public final int tunnelIndex;
        /** Which exporter wrote it: {@link ChartType#CNMV} or {@link ChartType#SNMV}. */
        public final ChartType chartKind;

        ExporterPath(String structureDir, int tunnelIndex, ChartType chartKind) {
            this.structureDir = structureDir;
            this.tunnelIndex = tunnelIndex;
            this.chartKind = chartKind;
        }

        @Override
        public String toString() {
            return "structure='" + structureDir + "' tunnel=" + tunnelIndex + " kind=" + chartKind;
        }
    }

    /** The fixed markers the two exporters put between the structure name and the tunnel index. */
    private static final String COMBINE_MARKER = "_combine-nma_tunnel_";
    private static final String SINGLE_MARKER = "_single-nma_tunnel_";

    /**
     * Recovers the structure directory and tunnel index from an exported CNMV
     * filename.
     *
     * <p>The structure part is taken lazily up to the LAST occurrence of the fixed
     * marker: structure names go through PathSanitizer and may themselves contain
     * underscores and digits (e.g. {@code out_20260719195455_outp_1}), so a greedy
     * or word-character pattern would mis-split them.</p>
     *
     * @param fileName a bare file name, not a path
     * @return the parsed identity, or null when the name was not written by the
     * CNMV exporter — in which case the caller must refuse to verify rather than
     * guess
     */
    public static ExporterPath parseExporterFilename(String fileName) {
        return parseWithMarker(fileName, COMBINE_MARKER, ChartType.CNMV);
    }

    /**
     * Like {@link #parseExporterFilename} but accepts EITHER exporter's naming, so
     * a workspace listing can enumerate SNMV charts too.
     *
     * <p>Deliberately a separate method: the regression test's wrong-file gate
     * validates a CNMV candidate and must go on rejecting an SNMV filename
     * outright, rather than accepting it and leaning on a later content check.</p>
     *
     * @param fileName a bare file name, not a path
     * @return the parsed identity including which exporter wrote it, or null
     */
    public static ExporterPath parseAnyChartFilename(String fileName) {
        ExporterPath combine = parseWithMarker(fileName, COMBINE_MARKER, ChartType.CNMV);
        return (combine != null) ? combine : parseWithMarker(fileName, SINGLE_MARKER, ChartType.SNMV);
    }

    private static ExporterPath parseWithMarker(String fileName, String marker, ChartType kind) {
        if (fileName == null || !fileName.endsWith(DAT_SUFFIX)) {
            return null;
        }
        String stem = fileName.substring(0, fileName.length() - DAT_SUFFIX.length());
        int at = stem.lastIndexOf(marker);
        if (at <= 0) {
            return null;
        }
        String structure = stem.substring(0, at);
        String index = stem.substring(at + marker.length());
        if (structure.isEmpty() || index.isEmpty()) {
            return null;
        }
        for (int i = 0; i < index.length(); i++) {
            if (!Character.isDigit(index.charAt(i))) {
                return null;
            }
        }
        try {
            return new ExporterPath(structure, Integer.parseInt(index), kind);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static final String DAT_SUFFIX = ".dat";
    private static final String SPHERE_SUFFIX = ".sphere";

    /** Per-column comparison outcome. */
    public static final class ColumnResult {

        public final String name;
        public final int recordCount;
        public final boolean bitIdentical;
        public final double maxAbsDiff;
        public final double maxRelDiff;
        public final int firstDiffIndex;

        ColumnResult(String name, int recordCount, boolean bitIdentical,
                double maxAbsDiff, double maxRelDiff, int firstDiffIndex) {
            this.name = name;
            this.recordCount = recordCount;
            this.bitIdentical = bitIdentical;
            this.maxAbsDiff = maxAbsDiff;
            this.maxRelDiff = maxRelDiff;
            this.firstDiffIndex = firstDiffIndex;
        }

        @Override
        public String toString() {
            if (bitIdentical) {
                return String.format("%-13s bit-identical over %d records", name, recordCount);
            }
            return String.format("%-13s DIFFERS: maxAbs=%.6g maxRel=%.6g firstDiffCell=%d (of %d)",
                    name, maxAbsDiff, maxRelDiff, firstDiffIndex, recordCount);
        }
    }

    /** Geometry ({@code .sphere}) comparison outcome. */
    public static final class SphereResult {

        public final int sphereCount;
        public final boolean bitIdentical;
        public final int firstDiffIndex;

        SphereResult(int sphereCount, boolean bitIdentical, int firstDiffIndex) {
            this.sphereCount = sphereCount;
            this.bitIdentical = bitIdentical;
            this.firstDiffIndex = firstDiffIndex;
        }

        @Override
        public String toString() {
            String scope = (sphereCount >= 0)
                    ? sphereCount + " spheres"
                    : "byte comparison (per-sphere count needs vecmath on the classpath)";
            if (bitIdentical) {
                return "SPHERE geometry bit-identical over " + scope;
            }
            return "SPHERE geometry DIFFERS: firstDiffSphere=" + firstDiffIndex + " over " + scope;
        }
    }

    /** Full comparison of a candidate {@code .dat}/{@code .sphere} pair against a golden pair. */
    public static final class ComparisonResult {

        public final ChartType candidateType;
        public final ChartType goldenType;
        public final boolean recordCountMatches;
        public final int candidateItemCount;
        public final int goldenItemCount;
        public final ColumnResult overlap;
        public final ColumnResult radius;
        public final ColumnResult radiusChange;
        public final ColumnResult fluctuation;
        public final SphereResult sphere;
        /** Empty when the candidate is the same chart as the golden. */
        public final List<String> identityMismatches;
        public final long candidateDatCrc;
        public final long goldenDatCrc;
        public final long candidateSphereCrc;
        public final long goldenSphereCrc;

        ComparisonResult(ChartType candidateType, ChartType goldenType,
                boolean recordCountMatches, int candidateItemCount, int goldenItemCount,
                ColumnResult overlap, ColumnResult radius, ColumnResult radiusChange,
                ColumnResult fluctuation, SphereResult sphere, List<String> identityMismatches,
                long candidateDatCrc, long goldenDatCrc,
                long candidateSphereCrc, long goldenSphereCrc) {
            this.identityMismatches = identityMismatches;
            this.candidateType = candidateType;
            this.goldenType = goldenType;
            this.recordCountMatches = recordCountMatches;
            this.candidateItemCount = candidateItemCount;
            this.goldenItemCount = goldenItemCount;
            this.overlap = overlap;
            this.radius = radius;
            this.radiusChange = radiusChange;
            this.fluctuation = fluctuation;
            this.sphere = sphere;
            this.candidateDatCrc = candidateDatCrc;
            this.goldenDatCrc = goldenDatCrc;
            this.candidateSphereCrc = candidateSphereCrc;
            this.goldenSphereCrc = goldenSphereCrc;
        }

        /** @return true when every {@code .dat} value column is bit-identical. */
        public boolean datBitIdentical() {
            return overlap.bitIdentical && radius.bitIdentical
                    && radiusChange.bitIdentical && fluctuation.bitIdentical;
        }

        /**
         * The value columns that moved, in file order, so a failure can name them
         * rather than making the reader diff the report by eye.
         *
         * @return the differing column names; empty when every column matches
         */
        public List<String> differingColumnNames() {
            List<String> names = new ArrayList<>(4);
            for (ColumnResult column : new ColumnResult[]{overlap, radius, radiusChange, fluctuation}) {
                if (!column.bitIdentical) {
                    names.add(column.name);
                }
            }
            return names;
        }

        /** @return true when the candidate is the same chart as the golden. */
        public boolean identityMatches() {
            return identityMismatches.isEmpty();
        }

        /** @return the triage of this comparison's value-column difference. */
        public ColumnPattern columnPattern() {
            ColumnResult[] all = {overlap, radius, radiusChange, fluctuation};
            int differing = 0;
            double weakest = Double.MAX_VALUE;
            for (ColumnResult column : all) {
                if (!column.bitIdentical) {
                    differing++;
                    weakest = Math.min(weakest, column.maxRelDiff);
                }
            }
            return classifyColumnPattern(differing, all.length,
                    differing == 0 ? 0.0 : weakest);
        }

        /** @return the kind of difference this comparison found. */
        public DatVerdict datVerdict() {
            return classifyDat(identityMatches(), recordCountMatches, datBitIdentical(),
                    candidateDatCrc, goldenDatCrc);
        }

        /** @return true when the geometry file is bit-identical. */
        public boolean sphereBitIdentical() {
            return sphere.bitIdentical;
        }

        public String report() {
            StringBuilder sb = new StringBuilder();
            sb.append("NMA chart comparison\n");
            sb.append("  type: candidate=").append(candidateType)
                    .append(" golden=").append(goldenType).append('\n');
            if (!identityMismatches.isEmpty()) {
                sb.append("  IDENTITY MISMATCH — not the same chart:\n");
                for (String problem : identityMismatches) {
                    sb.append("    - ").append(problem).append('\n');
                }
            }
            sb.append("  records: candidate=").append(candidateItemCount)
                    .append(" golden=").append(goldenItemCount)
                    .append(recordCountMatches ? " (match)" : " (MISMATCH)").append('\n');
            sb.append("  .dat   CRC32: candidate=").append(candidateDatCrc)
                    .append(" golden=").append(goldenDatCrc)
                    .append(candidateDatCrc == goldenDatCrc ? " (match)" : " (DIFFER)").append('\n');
            sb.append("  .sphere CRC32: candidate=").append(candidateSphereCrc)
                    .append(" golden=").append(goldenSphereCrc)
                    .append(candidateSphereCrc == goldenSphereCrc ? " (match)" : " (DIFFER)").append('\n');
            sb.append("  ").append(sphere).append('\n');
            sb.append("  TEST    ").append(overlap).append('\n');
            sb.append("  CONTROL ").append(radius).append('\n');
            sb.append("  CONTROL ").append(radiusChange).append('\n');
            sb.append("  CONTROL ").append(fluctuation).append('\n');
            sb.append("  verdict: ").append(datVerdict()).append('\n');
            return sb.toString();
        }
    }

    private NMAChartDatComparator() {
    }

    /** Triage of a value-column difference: operator error, or code change? */
    public enum ColumnPattern {
        /**
         * Every column moved, and by a lot. Far more consistent with the chart
         * having been computed at different PARAMETERS than with a code change.
         */
        PARAMETER_MISMATCH_LIKELY,
        /** A subset of columns moved, or all of them only slightly. */
        CODE_CHANGE_LIKELY
    }

    /**
     * Below this weakest-relative-difference, an all-columns move reads as a
     * numerical refinement rather than a different parameter.
     *
     * <p>NOT the discriminator — see {@link #classifyColumnPattern}. Measured
     * parameter mismatches sat at 0.489 and 0.520 on their weakest column, so
     * this floor is five times below anything observed and exists only to stop a
     * uniform hairline shift being shouted at as an operator error.</p>
     */
    private static final double UNIFORM_SHIFT_RELATIVE_FLOOR = 0.10;

    /**
     * Triages a value-column difference from its SHAPE, because the parameters
     * that would explain it are not in the file.
     *
     * <p>Amplitude, reference snapshot and wall-sway state are never written to a
     * {@code .dat}, so no gate can verify them, and the commonest operator error —
     * computing the candidate at the wrong screening amplitude — arrives looking
     * exactly like a regression.</p>
     *
     * <p><b>The column COUNT is the discriminator, not the magnitude.</b> Measured
     * against the 4TPO golden: a wrong amplitude moved 4 of 4 columns (weakest
     * relative difference 0.489), a wrong tunnel 4 of 4 (0.520), while the genuine
     * {@code d3dc7bef} radius-convention change moved 2 of 4 — and moved them
     * HARDER (0.582) than either operator error. Magnitude alone would have
     * mislabelled it.</p>
     *
     * <p><b>KNOWN BLIND SPOT.</b> This reads a shape, not a fact, and it is
     * one-directional: a genuine code change that touched all four columns
     * substantially — a change to the sphere set, the reference frame handling, or
     * the displacement pipeline — is indistinguishable here from an operator
     * error, and would be reported as {@code PARAMETER_MISMATCH_LIKELY}. That is a
     * deliberate trade: the operator error is far commoner, and the recovery is
     * cheap. The recovery is the closing line of the triage message, which tells
     * the reader that if all three parameters check out the triage is wrong and
     * the difference is a regression. Any change to this classifier must keep
     * that line, or the blind spot becomes silent.</p>
     *
     * @param differingColumns how many value columns moved
     * @param totalColumns how many value columns there are
     * @param weakestRelativeDifference the smallest {@code maxRel} among the
     * columns that moved
     * @return the triage verdict
     */
    public static ColumnPattern classifyColumnPattern(int differingColumns, int totalColumns,
            double weakestRelativeDifference) {
        boolean allMoved = totalColumns > 0 && differingColumns == totalColumns;
        if (allMoved && weakestRelativeDifference >= UNIFORM_SHIFT_RELATIVE_FLOOR) {
            return ColumnPattern.PARAMETER_MISMATCH_LIKELY;
        }
        return ColumnPattern.CODE_CHANGE_LIKELY;
    }

    /**
     * The ways in which the candidate is not the same CHART as the golden, from
     * the identity the files actually carry: type, shape and mode set.
     *
     * <p>This CANNOT see a wrong tunnel of the same structure with the same mode
     * set — measured, that case is content-identical in every header field. Only
     * {@link #parseExporterFilename} distinguishes it. Callers must apply both.</p>
     *
     * @param candidate the candidate chart
     * @param golden the golden chart
     * @return human-readable mismatches; empty when the two are the same chart
     */
    public static List<String> identityMismatches(ParsedChart candidate, ParsedChart golden) {
        List<String> problems = new ArrayList<>();
        if (candidate.type != golden.type) {
            problems.add("chart type: candidate=" + candidate.type + " expected=" + golden.type);
        }
        if (candidate.modeCombinationCount != golden.modeCombinationCount) {
            problems.add("mode-combination count: candidate=" + candidate.modeCombinationCount
                    + " expected=" + golden.modeCombinationCount);
        }
        if (candidate.sphereCount != golden.sphereCount) {
            problems.add("sphere count: candidate=" + candidate.sphereCount
                    + " expected=" + golden.sphereCount
                    + " (a different sphere count means a different tunnel)");
        }
        if (!java.util.Arrays.equals(candidate.modeNumbers, golden.modeNumbers)) {
            problems.add("mode set: candidate=" + candidate.modesAsDisplayed()
                    + " expected=" + golden.modesAsDisplayed() + " (as the UI labels them)");
        }
        return problems;
    }

    /**
     * Classifies a {@code .dat} difference from primitives, so the decision is
     * unit-testable without a fixture.
     *
     * <p>The branch order is the precedence: a wrong file makes everything else
     * noise, a record-count mismatch makes the
     * columns incomparable, a moved column is the headline whatever the CRC says,
     * and only when the columns agree does the whole-file CRC become the evidence
     * of a difference outside them.</p>
     *
     * @param identityMatches whether the two files are the same chart at all
     * (type, shape and mode set); false makes every value verdict meaningless
     * @param recordCountMatches whether both files hold the same record count
     * @param valueColumnsBitIdentical whether all four value columns are bit-identical
     * @param candidateDatCrc CRC32 of the candidate {@code .dat}
     * @param goldenDatCrc CRC32 of the golden {@code .dat}
     * @return the verdict
     */
    public static DatVerdict classifyDat(boolean identityMatches, boolean recordCountMatches,
            boolean valueColumnsBitIdentical, long candidateDatCrc, long goldenDatCrc) {
        if (!identityMatches) {
            return DatVerdict.WRONG_FILE;
        }
        if (!recordCountMatches) {
            return DatVerdict.RECORD_COUNT_DIFFERS;
        }
        if (!valueColumnsBitIdentical) {
            return DatVerdict.VALUE_COLUMNS_DIFFER;
        }
        if (candidateDatCrc != goldenDatCrc) {
            return DatVerdict.NON_COLUMN_BYTES_DIFFER;
        }
        return DatVerdict.IDENTICAL;
    }

    /**
     * Parses a chart {@code .dat} file into its four value columns.
     *
     * @param datFile the {@code .dat} main file
     * @return the parsed columns
     * @throws IOException on read error, truncation, or an unrecognized header
     */
    public static ParsedChart parseDat(File datFile) throws IOException {
        try (DataInputStream dis = new DataInputStream(
                new BufferedInputStream(new FileInputStream(datFile)))) {

            String header1 = dis.readUTF();
            dis.readUTF();
            dis.readUTF();

            ChartType type;
            if (header1.contains("Combine")) {
                type = ChartType.CNMV;
            } else if (header1.contains("Single")) {
                type = ChartType.SNMV;
            } else {
                throw new IOException("Unrecognized chart header: \"" + header1 + "\" in " + datFile);
            }

            int count1 = dis.readInt();
            int count2 = dis.readInt();
            int itemCount = count1 * count2;
            if (itemCount <= 0) {
                throw new IOException("Non-positive item count " + itemCount + " in " + datFile);
            }

            int phaseCount = 0;
            int[] modeNumbers = new int[0];
            if (type == ChartType.CNMV) {
                phaseCount = dis.readInt();
                modeNumbers = new int[phaseCount];
                for (int i = 0; i < phaseCount; i++) {
                    // Zero-based: the exporter writes NMA.getNumber() verbatim.
                    modeNumbers[i] = dis.readInt();
                }
            }

            double[] overlap = new double[itemCount];
            double[] radius = new double[itemCount];
            double[] radiusChange = new double[itemCount];
            double[] fluctuation = new double[itemCount];

            try {
                for (int i = 0; i < itemCount; i++) {
                    if (type == ChartType.SNMV) {
                        dis.readDouble();
                    } else {
                        for (int p = 0; p < phaseCount; p++) {
                            dis.readFloat();
                        }
                    }
                    overlap[i] = dis.readDouble();
                    radius[i] = dis.readDouble();
                    radiusChange[i] = dis.readDouble();
                    fluctuation[i] = dis.readDouble();
                }
            } catch (EOFException eof) {
                throw new IOException("Truncated " + datFile + ": expected " + itemCount
                        + " records but hit end of file", eof);
            }

            return new ParsedChart(type, count1, count2, modeNumbers,
                    overlap, radius, radiusChange, fluctuation);
        }
    }

    /**
     * @param file any file
     * @return the CRC32 of the whole file, matching the debug tool's
     * {@code calculateCRC32} (returns a value in {@code [0, 2^32 - 1]})
     * @throws IOException on read error
     */
    public static long crc32(File file) throws IOException {
        CRC32 crc = new CRC32();
        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = fis.read(buffer)) != -1) {
                crc.update(buffer, 0, read);
            }
        }
        return crc.getValue();
    }

    private static byte[] readAllBytes(File file) throws IOException {
        try (FileInputStream fis = new FileInputStream(file)) {
            long len = file.length();
            byte[] data = new byte[(int) len];
            int off = 0;
            int read;
            while (off < data.length && (read = fis.read(data, off, data.length - off)) != -1) {
                off += read;
            }
            return data;
        }
    }

    /**
     * Deserializes the {@code .dat.sphere} geometry file into its spheres.
     *
     * @param sphereFile the sibling {@code .dat.sphere} file
     * @return the spheres in write order
     * @throws IOException on read error
     * @throws ClassNotFoundException if a serialized class is unavailable
     */
    public static List<Vector4f> parseSpheres(File sphereFile)
            throws IOException, ClassNotFoundException {
        List<Vector4f> spheres = new ArrayList<>();
        try (ObjectInputStream ois = new ObjectInputStream(
                new BufferedInputStream(new FileInputStream(sphereFile)))) {
            while (true) {
                Object obj;
                try {
                    obj = ois.readObject();
                } catch (EOFException eof) {
                    break;
                }
                if (obj instanceof Vector4f) {
                    spheres.add((Vector4f) obj);
                }
            }
        }
        return spheres;
    }

    private static ColumnResult compareColumn(String name, double[] cand, double[] gold) {
        int n = Math.min(cand.length, gold.length);
        boolean identical = cand.length == gold.length;
        double maxAbs = 0.0;
        double maxRel = 0.0;
        int firstDiff = -1;
        for (int i = 0; i < n; i++) {
            if (Double.doubleToLongBits(cand[i]) != Double.doubleToLongBits(gold[i])) {
                identical = false;
                if (firstDiff < 0) {
                    firstDiff = i;
                }
            }
            double absDiff = Math.abs(cand[i] - gold[i]);
            if (absDiff > maxAbs) {
                maxAbs = absDiff;
            }
            double denom = Math.max(Math.abs(cand[i]), Math.abs(gold[i]));
            double relDiff = (denom == 0.0) ? 0.0 : absDiff / denom;
            if (relDiff > maxRel) {
                maxRel = relDiff;
            }
        }
        return new ColumnResult(name, n, identical, maxAbs, maxRel, firstDiff);
    }

    private static SphereResult compareSpheres(File candidateSphere, File goldenSphere)
            throws IOException {
        byte[] candBytes = readAllBytes(candidateSphere);
        byte[] goldBytes = readAllBytes(goldenSphere);
        boolean bitIdentical = java.util.Arrays.equals(candBytes, goldBytes);

        int firstDiff = -1;
        int sphereCount = -1;
        try {
            List<Vector4f> cand = parseSpheres(candidateSphere);
            List<Vector4f> gold = parseSpheres(goldenSphere);
            sphereCount = Math.min(cand.size(), gold.size());
            if (cand.size() != gold.size() && firstDiff < 0) {
                firstDiff = sphereCount;
            }
            for (int i = 0; i < sphereCount; i++) {
                Vector4f a = cand.get(i);
                Vector4f b = gold.get(i);
                if (Float.floatToIntBits(a.x) != Float.floatToIntBits(b.x)
                        || Float.floatToIntBits(a.y) != Float.floatToIntBits(b.y)
                        || Float.floatToIntBits(a.z) != Float.floatToIntBits(b.z)
                        || Float.floatToIntBits(a.w) != Float.floatToIntBits(b.w)) {
                    if (firstDiff < 0) {
                        firstDiff = i;
                    }
                }
            }
        } catch (ClassNotFoundException | RuntimeException ex) {
            // Fall back to the byte verdict; the per-sphere index stays unknown.
            firstDiff = bitIdentical ? -1 : firstDiff;
        }

        return new SphereResult(sphereCount, bitIdentical, bitIdentical ? -1 : firstDiff);
    }

    /**
     * Compares a candidate chart against a golden chart, both {@code .dat} plus
     * the sibling {@code .dat.sphere}. The sibling sphere path is the {@code .dat}
     * path with ".sphere" appended, matching the exporter.
     *
     * @param candidateDat the candidate {@code .dat}
     * @param goldenDat the golden {@code .dat}
     * @return the structured comparison
     * @throws IOException on read error
     */
    public static ComparisonResult compare(File candidateDat, File goldenDat) throws IOException {
        ParsedChart cand = parseDat(candidateDat);
        ParsedChart gold = parseDat(goldenDat);

        File candidateSphere = new File(candidateDat.getPath() + SPHERE_SUFFIX);
        File goldenSphere = new File(goldenDat.getPath() + SPHERE_SUFFIX);

        ColumnResult overlap = compareColumn("overlap", cand.overlap, gold.overlap);
        ColumnResult radius = compareColumn("radius", cand.radius, gold.radius);
        ColumnResult radiusChange = compareColumn("radiusChange", cand.radiusChange, gold.radiusChange);
        ColumnResult fluctuation = compareColumn("fluctuation", cand.fluctuation, gold.fluctuation);
        SphereResult sphere = compareSpheres(candidateSphere, goldenSphere);

        return new ComparisonResult(cand.type, gold.type,
                cand.itemCount == gold.itemCount, cand.itemCount, gold.itemCount,
                overlap, radius, radiusChange, fluctuation, sphere,
                identityMismatches(cand, gold),
                crc32(candidateDat), crc32(goldenDat),
                crc32(candidateSphere), crc32(goldenSphere));
    }

    // =========================================================================
    // Workspace resolution
    //
    // A .cws is a zip whose members are 'extra', 'state', 'data' and
    // 'state-meta'. 'data' is ITSELF a zip, holding one directory per structure
    // named by PathSanitizer.sanitizeWorkspaceFilename(structure.getName()), and
    // the CNMV charts inside it as
    //   <structureDir>/<structureDir>_combine-nma_tunnel_<CAVER tunnel id>.dat
    // plus a sibling .dat.sphere. This mirrors NMAController's CNMV export, which
    // stages into new File(tmpNMADataDir, cleanStructureName) and then merges that
    // staging tree into the nested data zip via DataZipBundler.
    // =========================================================================

    /** One exported CNMV chart found inside a workspace. */
    public static final class WorkspaceChart {

        public final String structureDir;
        public final int tunnelIndex;
        /** Which exporter wrote it, from the filename. */
        public final ChartType chartKind;
        /** Path of the .dat inside the data zip, or relative to an extracted directory. */
        public final String entryPath;
        /** The extracted .dat on disk, ready to parse. */
        public final File datFile;

        WorkspaceChart(String structureDir, int tunnelIndex, ChartType chartKind,
                String entryPath, File datFile) {
            this.structureDir = structureDir;
            this.tunnelIndex = tunnelIndex;
            this.chartKind = chartKind;
            this.entryPath = entryPath;
            this.datFile = datFile;
        }
    }

    private static boolean isChartDat(String entryName) {
        String base = entryName.substring(entryName.lastIndexOf('/') + 1);
        return parseAnyChartFilename(base) != null;
    }

    /**
     * Extracts every CNMV chart (and its {@code .sphere} sibling) from a workspace
     * into {@code destDir}, preserving the structure-directory layout.
     *
     * @param workspace a {@code .cws} file, a directory holding an extracted
     * {@code data} member, or a directory that already contains the structure
     * directories
     * @param destDir where to put the extracted files
     * @return every CNMV chart found, in encounter order
     * @throws IOException on read error, or when the workspace shape is not one of
     * the three recognized forms
     */
    public static List<WorkspaceChart> extractCharts(File workspace, File destDir)
            throws IOException {
        if (workspace == null || !workspace.exists()) {
            throw new IOException("workspace does not exist: " + workspace);
        }
        if (workspace.isDirectory()) {
            File nestedData = new File(workspace, "data");
            if (nestedData.isFile()) {
                return extractFromDataZip(nestedData, destDir);
            }
            return collectFromDirectory(workspace);
        }
        // A .cws: a zip whose 'data' member is itself a zip.
        try (java.util.zip.ZipFile cws = new java.util.zip.ZipFile(workspace)) {
            java.util.zip.ZipEntry dataEntry = cws.getEntry("data");
            if (dataEntry == null) {
                throw new IOException("no 'data' member in " + workspace
                        + " — is this really a .cws workspace?");
            }
            try (InputStream in = cws.getInputStream(dataEntry)) {
                return extractFromDataStream(in, destDir);
            }
        } catch (java.util.zip.ZipException e) {
            // Not a zip at all: fall back to treating it as a bare data zip, which
            // is what a hand-extracted 'data' member looks like.
            return extractFromDataZip(workspace, destDir);
        }
    }

    private static List<WorkspaceChart> extractFromDataZip(File dataZip, File destDir)
            throws IOException {
        try (InputStream in = new BufferedInputStream(new FileInputStream(dataZip))) {
            return extractFromDataStream(in, destDir);
        }
    }

    private static List<WorkspaceChart> extractFromDataStream(InputStream dataStream, File destDir)
            throws IOException {
        List<WorkspaceChart> found = new ArrayList<>();
        java.util.zip.ZipInputStream zis = new java.util.zip.ZipInputStream(dataStream);
        java.util.zip.ZipEntry entry;
        while ((entry = zis.getNextEntry()) != null) {
            String name = entry.getName();
            if (entry.isDirectory()) {
                continue;
            }
            boolean isDat = isChartDat(name);
            boolean isSphere = name.endsWith(SPHERE_SUFFIX)
                    && isChartDat(name.substring(0, name.length() - SPHERE_SUFFIX.length()));
            if (!isDat && !isSphere) {
                continue;
            }
            File out = new File(destDir, name);
            File parent = out.getParentFile();
            if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
                throw new IOException("cannot create extraction directory: " + parent);
            }
            copyStream(zis, out);
            if (isDat) {
                String base = name.substring(name.lastIndexOf('/') + 1);
                ExporterPath id = parseAnyChartFilename(base);
                found.add(new WorkspaceChart(id.structureDir, id.tunnelIndex, id.chartKind, name, out));
            }
        }
        return found;
    }

    private static List<WorkspaceChart> collectFromDirectory(File root) {
        List<WorkspaceChart> found = new ArrayList<>();
        collectRecursively(root, root, found);
        return found;
    }

    private static void collectRecursively(File root, File dir, List<WorkspaceChart> found) {
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            if (child.isDirectory()) {
                collectRecursively(root, child, found);
            } else {
                ExporterPath id = parseAnyChartFilename(child.getName());
                if (id != null) {
                    String rel = child.getAbsolutePath()
                            .substring(root.getAbsolutePath().length()).replace(File.separatorChar, '/');
                    found.add(new WorkspaceChart(id.structureDir, id.tunnelIndex, id.chartKind,
                            rel.startsWith("/") ? rel.substring(1) : rel, child));
                }
            }
        }
    }

    private static void copyStream(InputStream in, File out) throws IOException {
        try (java.io.OutputStream os = new java.io.BufferedOutputStream(
                new java.io.FileOutputStream(out))) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                os.write(buffer, 0, read);
            }
        }
    }

    /**
     * Picks the one chart in a workspace matching a structure directory and tunnel
     * index.
     *
     * <p>The rule is exact, in both fields: a workspace holding several structures
     * is not ambiguous, because the manifest names which structure directory is
     * wanted. Zero matches is an error naming everything that WAS found, so the
     * caller can see what the workspace actually holds rather than guess.</p>
     *
     * @param charts every chart found in the workspace
     * @param structureDir the expected structure directory
     * @param tunnelIndex the expected tunnel index
     * @return the single match
     * @throws IOException when there is no match, or more than one
     */
    public static WorkspaceChart selectChart(List<WorkspaceChart> charts,
            String structureDir, int tunnelIndex) throws IOException {
        List<WorkspaceChart> matches = new ArrayList<>();
        for (WorkspaceChart chart : charts) {
            // Filter on the chart KIND too. Now that the listing enumerates SNMV
            // charts as well, a workspace holds outp_single-nma_tunnel_2.dat AND
            // outp_combine-nma_tunnel_2.dat, which share a structure and tunnel
            // index; without this the golden resolver would see two matches and
            // hard-fail on a workspace that is perfectly fine.
            if (chart.chartKind == ChartType.CNMV
                    && chart.structureDir.equals(structureDir)
                    && chart.tunnelIndex == tunnelIndex) {
                matches.add(chart);
            }
        }
        if (matches.size() == 1) {
            return matches.get(0);
        }
        StringBuilder sb = new StringBuilder();
        sb.append(matches.isEmpty() ? "no CNMV chart" : matches.size() + " CNMV charts")
                .append(" in the workspace for structure '").append(structureDir)
                .append("' tunnel ").append(tunnelIndex).append(".\n");
        if (charts.isEmpty()) {
            sb.append("  The workspace holds NO exported CNMV chart at all. Recompute the CNMV"
                    + " and save before extracting.");
        } else {
            sb.append("  The workspace holds:\n");
            for (WorkspaceChart chart : charts) {
                sb.append("    structure='").append(chart.structureDir)
                        .append("' tunnel=").append(chart.tunnelIndex)
                        .append("  ").append(chart.entryPath).append('\n');
            }
        }
        throw new IOException(sb.toString());
    }

    /**
     * Standalone localizer. With two {@code .dat} paths, prints the full
     * per-column comparison. With one, prints that file's identity and CRCs. With
     * {@code --list}, prints every CNMV chart a workspace holds.
     *
     * @param args {@code candidate.dat golden.dat}, a single {@code file.dat}, or
     * {@code --list <workspace.cws|dir>}
     * @throws IOException on read error
     */
    public static void main(String[] args) throws IOException {
        if (args.length == 2 && "--list".equals(args[0])) {
            File temp = java.nio.file.Files.createTempDirectory("nma-ws-list").toFile();
            temp.deleteOnExit();
            List<WorkspaceChart> charts = extractCharts(new File(args[1]), temp);
            if (charts.isEmpty()) {
                System.out.println("No exported NMA chart in " + args[1]);
                return;
            }
            System.out.printf("%-22s %-7s %-6s %-10s %-8s %s%n",
                    "STRUCTURE", "TUNNEL", "TYPE", "MODES", "SPHERES", "MODE SET (as displayed)");
            for (WorkspaceChart chart : charts) {
                ParsedChart parsed = parseDat(chart.datFile);
                // The same header int means different things per kind: for an SNMV it
                // is the MODE COUNT, for a CNMV the number of mode COMBINATIONS. The
                // SNMV number is the one that exposes a wrong-variant export — 14
                // modes means the chart was computed at mode range 20, since the six
                // trivial modes are dropped.
                String modes = (parsed.type == ChartType.SNMV)
                        ? String.valueOf(parsed.modeCombinationCount)
                        : parsed.modeCombinationCount + " comb";
                System.out.printf("%-22s %-7d %-6s %-10s %-8d %s%n",
                        chart.structureDir, chart.tunnelIndex, parsed.type, modes,
                        parsed.sphereCount,
                        parsed.modeNumbers.length == 0 ? "-" : parsed.modesAsDisplayed());
            }
            return;
        }
        if (args.length == 2) {
            System.out.println(compare(new File(args[0]), new File(args[1])).report());
        } else if (args.length == 1) {
            File dat = new File(args[0]);
            ParsedChart parsed = parseDat(dat);
            File sphere = new File(dat.getPath() + SPHERE_SUFFIX);
            System.out.println("type=" + parsed.type + " records=" + parsed.itemCount
                    + " combs=" + parsed.modeCombinationCount + " spheres=" + parsed.sphereCount
                    + " modes=" + parsed.modesAsDisplayed());
            ExporterPath id = parseExporterFilename(dat.getName());
            System.out.println("path identity: " + (id == null ? "NOT an exporter filename" : id));
            System.out.println(".dat   CRC32=" + crc32(dat));
            if (sphere.isFile()) {
                System.out.println(".sphere CRC32=" + crc32(sphere));
            }
        } else {
            System.err.println("usage: NMAChartDatComparator <candidate.dat> <golden.dat>");
            System.err.println("   or: NMAChartDatComparator <file.dat>");
            System.err.println("   or: NMAChartDatComparator --list <workspace.cws|dir>");
        }
    }
}
