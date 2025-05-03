package cz.caver.nma.util;

import com.caversoft.log.Log;
import com.caversoft.tunnel.model.Tunnel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
     * Thread-local storage for tracking sphere indices per tunnel per thread.
     * This prevents state contamination between threads accessing the same
     * tunnels.
     */
    private static final ThreadLocal<Map<Tunnel, Integer>> threadLocalIndexTrackers = ThreadLocal.withInitial(HashMap::new);

    /**
     * Finds the index of the closest matching sphere in a list.
     *
     * @param activeTunnel The tunnel context for matching
     * @param targetSphere The sphere to find
     * @param sphereList The list of spheres to search in
     * @param positionTolerance Tolerance for x,y,z coordinates
     * @param radiusTolerance Tolerance for w component/radius
     * @return The index of the closest matching sphere, or -1 if no match
     * within tolerance
     */
    public static int findSphereIndex(Tunnel activeTunnel, Vector4f targetSphere, List<Vector4f> sphereList,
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

        // Adding a last resort solution for matching spheres in the case of dynamical structure
        if (activeTunnel != null && activeTunnel.getStructure() != null && activeTunnel.getStructure().isDynamic()) {
            // If we couldn't find a match with position/radius tolerance,
            // and we're dealing with a dynamic structure, use thread-local index-based matching
            if (closestIndex == -1) {
                /* LOG.info("Using last resort index-based matching for dynamic structure: " + Thread.currentThread().getName());*/

                // Get the next available index within bounds, now with auto-reset functionality
                int nextAvailableIndex = getNextAvailableIndex(activeTunnel, sphereList.size());

                /*LOG.info("Matched sphere using last resort index: " + nextAvailableIndex
                + " for tunnel: " + activeTunnel + " in thread: " + Thread.currentThread().getName());*/
                closestIndex = nextAvailableIndex;
            }
        }

        return closestIndex;
    }

    /**
     * Gets the next available index for the given tunnel in the current thread
     * context and increments the counter. This ensures deterministic,
     * sequential matching for dynamic structures while preventing thread
     * contamination.
     *
     * @param tunnel The tunnel to get the next index for
     * @return The next available index for this tunnel in this thread
     */
    private static int getNextAvailableIndex(Tunnel tunnel, int sphereListSize) {
        if (tunnel == null) {
            return -1;
        }

        // Get the thread-local map for this thread
        Map<Tunnel, Integer> indexTracker = threadLocalIndexTrackers.get();

        // Get the current index or start at 0 if not tracked yet
        int currentIndex = indexTracker.getOrDefault(tunnel, 0);

        // Check if we've reached the end of the list and need to reset
        if (currentIndex >= sphereListSize) {
            LOG.info("Resetting index counter for tunnel: " + tunnel
                    + " in thread: " + Thread.currentThread().getName()
                    + " as index " + currentIndex + " reached list size " + sphereListSize);
            currentIndex = 0;
        }

        // Increment for next call
        indexTracker.put(tunnel, currentIndex + 1);

        return currentIndex;
    }

    /**
     * Resets the index tracker for a specific tunnel in the current thread.
     * Should be called when starting a new loading session.
     *
     * @param tunnel The tunnel to reset the index tracking for
     */
    public static void resetIndexTracking(Tunnel tunnel) {
        if (tunnel != null) {
            Map<Tunnel, Integer> indexTracker = threadLocalIndexTrackers.get();
            indexTracker.remove(tunnel);
            LOG.info("Reset index tracking for tunnel: " + tunnel
                    + " in thread: " + Thread.currentThread().getName());
        }
    }

    /**
     * Resets all index tracking for the current thread. Should be called when
     * starting a completely new workspace or when a thread completes its
     * processing.
     */
    public static void resetAllIndexTracking() {
        Map<Tunnel, Integer> indexTracker = threadLocalIndexTrackers.get();
        indexTracker.clear();
        LOG.info("Reset all index tracking in thread: " + Thread.currentThread().getName());
    }

    /**
     * Cleans up ThreadLocal resources. Should be called when the application is
     * shutting down to prevent memory leaks.
     */
    public static void cleanupThreadLocalResources() {
        threadLocalIndexTrackers.remove();
        LOG.info("Cleaned up ThreadLocal resources for thread: " + Thread.currentThread().getName());
    }

    /**
     * Finds the index of the closest matching sphere using default tolerance
     * values.
     */
    public static int findSphereIndex(Tunnel activeTunnel, Vector4f targetSphere, List<Vector4f> sphereList) {
        return findSphereIndex(activeTunnel, targetSphere, sphereList,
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
