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
    /** For each ring (0-based), its first pixel and its colatitude; RING_START[RINGS] is NPIX. */
    private static final int[] RING_START = new int[RINGS + 1];
    private static final double[] RING_THETA = new double[RINGS];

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
            RING_THETA[i - 1] = StrictMath.acos(z);
            double sinTheta = StrictMath.sqrt((1.0 - z) * (1.0 + z));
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
     * the test is made on the vectors themselves. Only the rings whose colatitude lies within the radius of the
     * direction's are tested.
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
        double theta = StrictMath.acos(Math.max(-1.0, Math.min(1.0, uz)));
        // a ring's centres are no nearer the direction than the difference of colatitudes; the margin keeps a ring
        // whose difference rounds to just over the radius, the dot product deciding
        double reach = radius + 1e-9;
        int[] found = new int[NPIX];
        int n = 0;
        for (int ring = 0; ring < RINGS; ring++) {
            if (Math.abs(RING_THETA[ring] - theta) > reach) {
                continue;
            }
            for (int p = RING_START[ring]; p < RING_START[ring + 1]; p++) {
                if (X[p] * ux + Y[p] * uy + Z[p] * uz >= cosRadius) {
                    found[n++] = p;
                }
            }
        }
        return Arrays.copyOf(found, n);
    }
}
