package cz.caver.asymmetric.search;

import java.util.Arrays;

/**
 * The HEALPix pixelization of the sphere in its RING numbering at Nside 16: 3,072 pixels of equal area, one float
 * value per pixel, and the disc query the lining-residue search makes. Written from the published formulas (Gorski et
 * al. 2005, The Astrophysical Journal 622, 759, section 4). The sphere has 4 Nside - 1 rings of pixel centres,
 * numbered i = 1 .. 4 Nside - 1 from the north pole; pixels are numbered ring by ring from the north, eastward within
 * a ring, and pixel j = 1 .. n of ring i has its centre at
 * <ul>
 * <li>north polar cap, i &lt; Nside: n = 4i, z = 1 - i<sup>2</sup> / (3 Nside<sup>2</sup>), phi = pi / (2i) (j - 1/2);
 * <li>equatorial belt, Nside &lt;= i &lt;= 3 Nside: n = 4 Nside, z = 4/3 - 2i / (3 Nside),
 * phi = pi / (2 Nside) (j - 1 + s/2), s = (i - Nside + 1) mod 2 (the rings of s = 0 numbered from their centre at
 * phi = 0);
 * <li>south polar cap, i &gt; 3 Nside: with i' = 4 Nside - i, n = 4i', z = -(1 - i'<sup>2</sup> / (3 Nside<sup>2</sup>)),
 * phi = pi / (2i') (j - 1/2).
 * </ul>
 * The trigonometry uses StrictMath, so the centres are the same bits on every machine.
 *
 * @author Pierre Bedoucha
 */
public final class RingPixelMap {

    /** The resolution parameter: each base pixel is divided into Nside by Nside pixels. */
    public static final int NSIDE = 16;
    /** The number of pixels, 12 Nside<sup>2</sup>. */
    public static final int NPIX = 12 * NSIDE * NSIDE;
    private static final int RINGS = 4 * NSIDE - 1;

    /** The unit vectors of the pixel centres, by pixel number. */
    private static final double[] X = new double[NPIX];
    private static final double[] Y = new double[NPIX];
    private static final double[] Z = new double[NPIX];
    /**
     * For each ring (0-based): its first pixel (RING_START[RINGS] is NPIX), z, sine of the colatitude, the
     * phi step between its centres and the offset of its first centre (phi_j = step (j - offset), j from 1).
     */
    private static final int[] RING_START = new int[RINGS + 1];
    private static final double[] RING_Z = new double[RINGS];
    private static final double[] RING_SIN = new double[RINGS];
    private static final double[] RING_STEP = new double[RINGS];
    private static final double[] RING_OFFSET = new double[RINGS];
    /** Each thread's buffer for a query's pixels, before they are copied out at their number. */
    private static final ThreadLocal<int[]> FOUND = ThreadLocal.withInitial(() -> new int[NPIX]);
    /** The radius of the cone filter's discs, 60 degrees. */
    public static final double CONE_RADIUS = 60 * Math.PI / 180;

    static {
        double nside = NSIDE;
        int pixel = 0;
        for (int i = 1; i <= RINGS; i++) {
            int count;
            double z;
            double step;
            double offset;
            if (i < NSIDE || i > 3 * NSIDE) {
                int k = i < NSIDE ? i : 4 * NSIDE - i;
                count = 4 * k;
                z = 1.0 - (double) k * k / (3.0 * nside * nside);
                if (i > 3 * NSIDE) {
                    z = -z;
                }
                step = Math.PI / (2.0 * k);
                offset = 0.5;
            } else {
                count = 4 * NSIDE;
                z = 4.0 / 3.0 - 2.0 * i / (3.0 * nside);
                step = Math.PI / (2.0 * nside);
                // s = (i - Nside + 1) mod 2: a ring of s = 1 is shifted half a pixel, as the caps' rings are; a ring of
                // s = 0 has a centre at phi = 0, and its numbering starts there
                offset = (i - NSIDE + 1) % 2 == 1 ? 0.5 : 1.0;
            }
            RING_START[i - 1] = pixel;
            double sinTheta = StrictMath.sqrt((1.0 - z) * (1.0 + z));
            RING_Z[i - 1] = z;
            RING_SIN[i - 1] = sinTheta;
            RING_STEP[i - 1] = step;
            RING_OFFSET[i - 1] = offset;
            for (int j = 1; j <= count; j++) {
                double phi = step * (j - offset);
                X[pixel] = sinTheta * StrictMath.cos(phi);
                Y[pixel] = sinTheta * StrictMath.sin(phi);
                Z[pixel] = z;
                pixel++;
            }
        }
        RING_START[RINGS] = pixel;
    }

    private final float[] data = new float[NPIX];

    /** The number of pixels, 3,072. */
    public int size() {
        return NPIX;
    }

    public float get(int pixel) {
        return data[pixel];
    }

    public void set(int pixel, float value) {
        data[pixel] = value;
    }

    /** Sets every pixel to the value. */
    public void fill(float value) {
        Arrays.fill(data, value);
    }

    /** The values, by pixel number: the map's own array, not a copy. */
    public float[] getData() {
        return data;
    }

    /** Replaces every value by the given ones, by pixel number. */
    public void setData(float[] values) {
        if (values.length != NPIX) {
            throw new IllegalArgumentException(values.length + " values for " + NPIX + " pixels");
        }
        System.arraycopy(values, 0, data, 0, NPIX);
    }

    /** The unit vector of a pixel's centre, as {x, y, z}. */
    public static double[] centre(int pixel) {
        return new double[]{X[pixel], Y[pixel], Z[pixel]};
    }

    /**
     * The pixels whose centres lie within the angular radius of the direction, in ascending order. The direction need
     * not be a unit vector; it is normalised. A centre c is kept when c . u &gt;= cos(radius), u the unit direction, so
     * the test is made on the vectors themselves. On each ring only the centres within the disc's phi window are
     * tested, widened by a pixel on each side, and a ring the disc cannot reach is skipped: the dot product decides,
     * the window only skips centres that cannot pass.
     *
     * @param radius the angular radius in radians, 0 to pi
     * @return the pixel numbers, ascending; empty for a zero direction
     */
    public static int[] queryDisc(double x, double y, double z, double radius) {
        double length = StrictMath.sqrt(x * x + y * y + z * z);
        if (!(length > 0.0)) {
            return new int[0];
        }
        double ux = x / length;
        double uy = y / length;
        double uz = z / length;
        double cosRadius = StrictMath.cos(radius);
        double sinU = StrictMath.sqrt(ux * ux + uy * uy);
        double phi = StrictMath.atan2(uy, ux);
        if (phi < 0) {
            phi += 2 * Math.PI;
        }
        int[] found = FOUND.get();
        int n = 0;
        for (int ring = 0; ring < RINGS; ring++) {
            int first = RING_START[ring];
            int count = RING_START[ring + 1] - first;
            // on the ring, c . u = z_r u_z + sin_r sin_u cos(dphi) >= cos(radius) bounds |dphi| by acos of bound; a
            // bound over 1 leaves no centre of the ring in the disc (the margin keeps a ring whose bound rounds just
            // over 1, the dot product deciding)
            double bound;
            if (sinU > 1e-12) {
                bound = (cosRadius - RING_Z[ring] * uz) / (RING_SIN[ring] * sinU);
            } else {
                bound = RING_Z[ring] * uz >= cosRadius - 1e-9 ? -2.0 : 2.0;
            }
            if (bound > 1.0 + 1e-9) {
                continue;
            }
            if (bound <= -1.0) {
                n = scan(first, 0, count - 1, ux, uy, uz, cosRadius, found, n);
                continue;
            }
            // acos(bound), from above without a trigonometric call: acos(b) = 2 asin(sqrt((1 - b) / 2)), and
            // asin(x) <= (pi / 2) x on [0, 1], so acos(b) <= pi sqrt((1 - b) / 2); a wider window only tests more
            double window = Math.PI * Math.sqrt(Math.max(0.0, (1.0 - bound) / 2.0));
            double step = RING_STEP[ring];
            // the 0-based indices k (phi = step (k + 1 - offset)) within the window, a pixel wider on each side
            int lo = (int) Math.floor((phi - window) / step + RING_OFFSET[ring]) - 2;
            int hi = (int) Math.ceil((phi + window) / step + RING_OFFSET[ring]);
            if (hi - lo + 1 >= count) {
                n = scan(first, 0, count - 1, ux, uy, uz, cosRadius, found, n);
            } else if (lo < 0) {
                n = scan(first, 0, hi, ux, uy, uz, cosRadius, found, n);
                n = scan(first, lo + count, count - 1, ux, uy, uz, cosRadius, found, n);
            } else if (hi >= count) {
                n = scan(first, 0, hi - count, ux, uy, uz, cosRadius, found, n);
                n = scan(first, lo, count - 1, ux, uy, uz, cosRadius, found, n);
            } else {
                n = scan(first, lo, hi, ux, uy, uz, cosRadius, found, n);
            }
        }
        return Arrays.copyOf(found, n);
    }

    /** Tests the ring's centres from index from to index to, ascending, and appends those within the disc. */
    private static int scan(int first, int from, int to, double ux, double uy, double uz, double cosRadius,
            int[] found, int n) {
        for (int p = first + from; p <= first + to; p++) {
            if (X[p] * ux + Y[p] * uy + Z[p] * uz >= cosRadius) {
                found[n++] = p;
            }
        }
        return n;
    }

    /**
     * The pixels within 60 degrees of a pixel's centre, ascending: the cone filter's disc, the same as
     * {@code queryDisc} on the centre at {@link #CONE_RADIUS}. The 3,072 sets are computed once, when first needed;
     * the array returned is shared and must not be changed.
     */
    public static short[] cone(int pixel) {
        return Cones.TABLE[pixel];
    }

    /** The cone filter's discs around every centre, built when first used. */
    private static final class Cones {

        static final short[][] TABLE = new short[NPIX][];

        static {
            for (int p = 0; p < NPIX; p++) {
                int[] disc = queryDisc(X[p], Y[p], Z[p], CONE_RADIUS);
                short[] pixels = new short[disc.length];
                for (int i = 0; i < disc.length; i++) {
                    pixels[i] = (short) disc[i];
                }
                TABLE[p] = pixels;
            }
        }
    }
}
