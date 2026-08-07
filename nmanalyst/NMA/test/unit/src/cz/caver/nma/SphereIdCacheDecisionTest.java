package cz.caver.nma;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Unit test for {@link NMADataItem#canUseCachedSphereId}, the predicate deciding
 * whether an item's cached SPHERE_ID may be trusted or whether resolution must
 * run.
 *
 * <p>WHY THIS PREDICATE EXISTS. SPHERE_ID is the matrix ROW KEY, so it is read
 * twice per item every time a lookup table is built and twice per item on every
 * draw. Resolving it dynamically costs four controller lookups plus a linear scan
 * over every sphere in the tunnel, which measured 23 seconds for 11,840 items and
 * made 896-cell draws take 6-7 seconds while 11,840-cell draws took 930 ms once
 * the values were cached.</p>
 *
 * <p>The cache alone is not safe, which is the point of the tunnel id. An item
 * records the index it was computed at AND the tunnel it was computed against, so
 * the reader can check rather than infer. Without the second value the lookup has
 * to consult current state and guess whether the cached index still means
 * anything — reconstruction, and the reason the answer could be wrong in four
 * ways (tunnel mismatch, duplicate spheres, dynamic-structure fallback, snapshot
 * drift).</p>
 *
 * <p>Pure ints in, boolean out: no controller, no property registry, no platform.
 * This is deliberately the WHOLE fast-path decision, so that asserting it here is
 * equivalent to asserting the slow path was not taken.</p>
 *
 * @author pierreb
 */
public class SphereIdCacheDecisionTest {

    private static final int TUNNEL_A = 42;
    private static final int TUNNEL_B = 43;
    private static final int UNKNOWN = -1;

    /** The whole point: same tunnel, valid index, use the cached value. */
    @Test
    public void cachedIdIsUsedWhenTheTunnelMatches() {
        assertTrue(NMADataItem.canUseCachedSphereId(0, TUNNEL_A, TUNNEL_A));
        assertTrue(NMADataItem.canUseCachedSphereId(63, TUNNEL_A, TUNNEL_A));
    }

    /**
     * A different tunnel means the index is about a different sphere list, so it
     * must not be trusted however valid it looks. This is the case the plain
     * {@code sphereId >= 0} check got wrong: it returned a stale index that was
     * plausible and silently about the wrong tunnel.
     */
    @Test
    public void cachedIdIsRefusedWhenTheTunnelDiffers() {
        assertFalse(NMADataItem.canUseCachedSphereId(0, TUNNEL_A, TUNNEL_B));
        assertFalse(NMADataItem.canUseCachedSphereId(63, TUNNEL_A, TUNNEL_B));
    }

    /** No index recorded: nothing to use. */
    @Test
    public void unsetIdIsRefused() {
        assertFalse(NMADataItem.canUseCachedSphereId(UNKNOWN, TUNNEL_A, TUNNEL_A));
    }

    /**
     * Unknown provenance is refused in either direction. An item deserialized from
     * a workspace written before the tunnel id was recorded has -1 there; it may
     * hold a perfectly good index, but nothing proves which tunnel it belongs to,
     * so it resolves rather than guesses.
     */
    @Test
    public void unknownProvenanceIsRefused() {
        assertFalse("item does not know what it was computed against",
                NMADataItem.canUseCachedSphereId(7, UNKNOWN, TUNNEL_A));
        assertFalse("caller does not know the current tunnel",
                NMADataItem.canUseCachedSphereId(7, TUNNEL_A, UNKNOWN));
        assertFalse(NMADataItem.canUseCachedSphereId(7, UNKNOWN, UNKNOWN));
    }
}
