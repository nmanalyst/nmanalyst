package cz.caver.nma.util;

import com.caversoft.log.Log;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.vecmath.Vector4f;

/**
 * Utility class for matching spheres across different precision levels.
 * Provides methods to find spheres that match spatially within specified
 * tolerance.
 */
public class SphereMatchingUtility {

    private static final Log LOG = new Log(SphereMatchingUtility.class);

    // Default tolerance values
    public static final float DEFAULT_POSITION_TOLERANCE = 0.02f;
    public static final float DEFAULT_RADIUS_TOLERANCE = 0.8f; // Higher tolerance for radius

    /**
     * Finds the index of the closest matching sphere in a list.
     *
     * @param targetSphere The sphere to find
     * @param sphereList The list of spheres to search in
     * @param positionTolerance Tolerance for x,y,z coordinates
     * @param radiusTolerance Tolerance for w component/radius
     * @return The index of the closest matching sphere, or -1 if no match
     * within tolerance
     */
    public static int findSphereIndex(Vector4f targetSphere, List<Vector4f> sphereList,
            float positionTolerance, float radiusTolerance) {
        if (targetSphere == null || sphereList == null || sphereList.isEmpty()) {
            return -1;
        }

        // Try exact match first (fastest)
        int exactIndex = sphereList.indexOf(targetSphere);
        if (exactIndex >= 0) {
            return exactIndex;
        }

        // Square the tolerance for squared distance comparison
        float squaredPositionTolerance = positionTolerance * positionTolerance;

        // No exact match, find closest within tolerance
        Vector4f closestSphere = null;
        int closestIndex = -1;
        double minSquaredDistance = Double.MAX_VALUE;

        for (int i = 0; i < sphereList.size(); i++) {
            Vector4f sphere = sphereList.get(i);

            // Fast check using squared components before full distance calculation
            double dx = Math.abs(targetSphere.x - sphere.x);
            if (dx > positionTolerance) {
                continue;
            }

            double dy = Math.abs(targetSphere.y - sphere.y);
            if (dy > positionTolerance) {
                continue;
            }

            double dz = Math.abs(targetSphere.z - sphere.z);
            if (dz > positionTolerance) {
                continue;
            }

            // Calculate squared distance
            double squaredDistance = calculateSquaredDistance(targetSphere, sphere);
            if (squaredDistance < minSquaredDistance) {
                minSquaredDistance = squaredDistance;
                closestSphere = sphere;
                closestIndex = i;

                // Early exit for very close matches
                if (squaredDistance < 0.000001) {
                    break;
                }
            }
        }

        return closestIndex;
    }

    /**
     * Finds the index of the closest matching sphere using default tolerance
     * values.
     */
    public static int findSphereIndex(Vector4f targetSphere, List<Vector4f> sphereList) {
        return findSphereIndex(targetSphere, sphereList,
                DEFAULT_POSITION_TOLERANCE, DEFAULT_RADIUS_TOLERANCE);
    }

    /**
     * Checks if the positions of two spheres are within the specified
     * tolerance. Only compares x, y, z coordinates (not radius).
     */
    public static boolean isPositionWithinTolerance(Vector4f a, Vector4f b, float tolerance) {
        return Math.abs(a.x - b.x) <= tolerance
                && Math.abs(a.y - b.y) <= tolerance
                && Math.abs(a.z - b.z) <= tolerance;
    }

    /**
     * Checks if the radii of two spheres are within the specified tolerance.
     * Only compares the w component (radius).
     */
    public static boolean isRadiusWithinTolerance(Vector4f a, Vector4f b, float tolerance) {
        return Math.abs(a.w - b.w) <= tolerance;
    }

    /**
     * Calculates the squared Euclidean distance between two spheres. More
     * efficient for comparisons as it avoids the expensive sqrt operation.
     */
    public static double calculateSquaredDistance(Vector4f a, Vector4f b) {
        double dx = a.x - b.x;
        double dy = a.y - b.y;
        double dz = a.z - b.z;
        return dx * dx + dy * dy + dz * dz;
    }

    /**
     * Calculates the Euclidean distance between two spheres based on their
     * centers. Only uses x, y, z coordinates (not radius).
     */
    public static double calculateDistance(Vector4f a, Vector4f b) {
        double dx = a.x - b.x;
        double dy = a.y - b.y;
        double dz = a.z - b.z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /**
     * Logs diagnostic information about potential sphere matches. Useful for
     * troubleshooting matching issues.
     */
    public static void logSphereMatchingDiagnostics(Vector4f targetSphere, List<Vector4f> sphereList) {
        if (targetSphere == null || sphereList == null || sphereList.isEmpty()) {
            LOG.info("Cannot perform sphere matching diagnostics - null or empty data");
            return;
        }

        // Calculate all distances
        List<SphereMatch> matches = new ArrayList<>();
        for (int i = 0; i < sphereList.size(); i++) {
            Vector4f sphere = sphereList.get(i);
            double distance = calculateDistance(targetSphere, sphere);
            matches.add(new SphereMatch(i, sphere, distance));
        }

        // Sort by distance
        matches.sort(Comparator.comparingDouble(SphereMatch::getDistance));

        // Log top matches
        int count = Math.min(3, matches.size());
        LOG.info("Top 3 closest sphere matches:");
        for (int i = 0; i < count; i++) {
            SphereMatch match = matches.get(i);
            LOG.info(String.format("  #%d: Index=%d, Distance=%.6f, Position matches=%b, Radius diff=%.6f",
                    i + 1, match.index, match.distance,
                    isPositionWithinTolerance(targetSphere, match.sphere, DEFAULT_POSITION_TOLERANCE),
                    Math.abs(targetSphere.w - match.sphere.w)));
        }
    }

    /**
     * Helper class for sorting sphere matches by distance.
     */
    private static class SphereMatch {

        final int index;
        final Vector4f sphere;
        final double distance;

        SphereMatch(int index, Vector4f sphere, double distance) {
            this.index = index;
            this.sphere = sphere;
            this.distance = distance;
        }

        double getDistance() {
            return distance;
        }
    }
}
