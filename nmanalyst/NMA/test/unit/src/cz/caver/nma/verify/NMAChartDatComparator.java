package cz.caver.nma.verify;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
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

    /** The four quantitative value columns parsed from a {@code .dat} file. */
    public static final class ParsedChart {

        public final ChartType type;
        public final int itemCount;
        public final double[] overlap;
        public final double[] radius;
        public final double[] radiusChange;
        public final double[] fluctuation;

        ParsedChart(ChartType type, double[] overlap, double[] radius,
                double[] radiusChange, double[] fluctuation) {
            this.type = type;
            this.itemCount = overlap.length;
            this.overlap = overlap;
            this.radius = radius;
            this.radiusChange = radiusChange;
            this.fluctuation = fluctuation;
        }
    }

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
        public final long candidateDatCrc;
        public final long goldenDatCrc;
        public final long candidateSphereCrc;
        public final long goldenSphereCrc;

        ComparisonResult(ChartType candidateType, ChartType goldenType,
                boolean recordCountMatches, int candidateItemCount, int goldenItemCount,
                ColumnResult overlap, ColumnResult radius, ColumnResult radiusChange,
                ColumnResult fluctuation, SphereResult sphere,
                long candidateDatCrc, long goldenDatCrc,
                long candidateSphereCrc, long goldenSphereCrc) {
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

        /** @return true when the geometry file is bit-identical. */
        public boolean sphereBitIdentical() {
            return sphere.bitIdentical;
        }

        public String report() {
            StringBuilder sb = new StringBuilder();
            sb.append("NMA chart comparison\n");
            sb.append("  type: candidate=").append(candidateType)
                    .append(" golden=").append(goldenType).append('\n');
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
            return sb.toString();
        }
    }

    private NMAChartDatComparator() {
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
            if (type == ChartType.CNMV) {
                phaseCount = dis.readInt();
                for (int i = 0; i < phaseCount; i++) {
                    dis.readInt();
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

            return new ParsedChart(type, overlap, radius, radiusChange, fluctuation);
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

        File candidateSphere = new File(candidateDat.getPath() + ".sphere");
        File goldenSphere = new File(goldenDat.getPath() + ".sphere");

        ColumnResult overlap = compareColumn("overlap", cand.overlap, gold.overlap);
        ColumnResult radius = compareColumn("radius", cand.radius, gold.radius);
        ColumnResult radiusChange = compareColumn("radiusChange", cand.radiusChange, gold.radiusChange);
        ColumnResult fluctuation = compareColumn("fluctuation", cand.fluctuation, gold.fluctuation);
        SphereResult sphere = compareSpheres(candidateSphere, goldenSphere);

        return new ComparisonResult(cand.type, gold.type,
                cand.itemCount == gold.itemCount, cand.itemCount, gold.itemCount,
                overlap, radius, radiusChange, fluctuation, sphere,
                crc32(candidateDat), crc32(goldenDat),
                crc32(candidateSphere), crc32(goldenSphere));
    }

    /**
     * Standalone localizer. With two {@code .dat} paths, prints the full
     * per-column comparison. With one, prints that file's item count and CRCs.
     *
     * @param args {@code candidate.dat golden.dat}, or a single {@code file.dat}
     * @throws IOException on read error
     */
    public static void main(String[] args) throws IOException {
        if (args.length == 2) {
            System.out.println(compare(new File(args[0]), new File(args[1])).report());
        } else if (args.length == 1) {
            File dat = new File(args[0]);
            ParsedChart parsed = parseDat(dat);
            File sphere = new File(dat.getPath() + ".sphere");
            System.out.println("type=" + parsed.type + " records=" + parsed.itemCount);
            System.out.println(".dat   CRC32=" + crc32(dat));
            if (sphere.isFile()) {
                System.out.println(".sphere CRC32=" + crc32(sphere));
            }
        } else {
            System.err.println("usage: NMAChartDatComparator <candidate.dat> <golden.dat>");
            System.err.println("   or: NMAChartDatComparator <file.dat>");
        }
    }
}
