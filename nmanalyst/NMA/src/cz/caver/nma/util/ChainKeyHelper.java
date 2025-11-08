/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.util;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Thread-safe utility class for generating consistent chain-based cache keys.
 * Ensures that chain lists are sorted alphabetically and immutable to provide
 * consistent cache key generation regardless of the original order of chains.
 *
 * @author Pierre
 */
public class ChainKeyHelper {

    /**
     * Private constructor to prevent instantiation of utility class.
     */
    private ChainKeyHelper() {
        throw new AssertionError("Utility class should not be instantiated");
    }

    /**
     * Creates a sorted, immutable copy of the provided chain list. This ensures
     * thread safety and consistent ordering for cache key generation.
     *
     * @param chains The chain identifiers to process
     * @return An unmodifiable, sorted list of chain identifiers
     */
    public static List<String> createSortedImmutableChainList(List<String> chains) {
        if (chains == null || chains.isEmpty()) {
            return Collections.emptyList();
        }

        // Create defensive copy and remove any null/empty entries
        List<String> filtered = chains.stream()
                .filter(chain -> chain != null && !chain.trim().isEmpty())
                .map(String::trim)
                .collect(Collectors.toList());

        if (filtered.isEmpty()) {
            return Collections.emptyList();
        }

        // Sort alphabetically for consistency
        Collections.sort(filtered);

        // Return immutable list to prevent modification
        return Collections.unmodifiableList(filtered);
    }

    /**
     * Generates a cache key suffix from a list of chain identifiers. Chains are
     * sorted alphabetically and joined with underscores.
     *
     * Examples: - ["A"] → "A" - ["B", "A"] → "A_B" - ["C", "A", "B"] → "A_B_C"
     * - [] or null → ""
     *
     * @param chains The chain identifiers to include in the key
     * @return A string key suffix representing the sorted chains, or empty
     * string if no chains
     */
    public static String getSortedChainKey(List<String> chains) {
        if (chains == null || chains.isEmpty()) {
            return "";
        }

        // Create sorted, immutable copy
        List<String> sortedChains = createSortedImmutableChainList(chains);

        if (sortedChains.isEmpty()) {
            return "";
        }

        // Join with underscore separator
        return String.join("_", sortedChains);
    }

    /**
     * Generates a cache key suffix with a leading underscore separator. Useful
     * for appending to existing cache keys.
     *
     * Examples: - ["A"] → "_A" - ["B", "A"] → "_A_B" - [] or null → ""
     *
     * @param chains The chain identifiers to include in the key
     * @return A string key suffix with leading underscore, or empty string if
     * no chains
     */
    public static String getSortedChainKeySuffix(List<String> chains) {
        String chainKey = getSortedChainKey(chains);

        if (chainKey.isEmpty()) {
            return "";
        }

        return "_" + chainKey;
    }

    /**
     * Compares two chain lists for equality, ignoring order. This is useful for
     * determining if two computations used the same chains.
     *
     * @param chains1 First chain list
     * @param chains2 Second chain list
     * @return true if both lists contain the same chains (regardless of order)
     */
    public static boolean chainsEqual(List<String> chains1, List<String> chains2) {
        // Handle null cases
        if (chains1 == null && chains2 == null) {
            return true;
        }
        if (chains1 == null || chains2 == null) {
            return false;
        }

        // Create sorted versions and compare
        List<String> sorted1 = createSortedImmutableChainList(chains1);
        List<String> sorted2 = createSortedImmutableChainList(chains2);

        return sorted1.equals(sorted2);
    }

    /**
     * Generates a hash code for a chain list that is consistent regardless of
     * order.
     *
     * @param chains The chain list to hash
     * @return A hash code based on the sorted chain list
     */
    public static int chainsHashCode(List<String> chains) {
        if (chains == null || chains.isEmpty()) {
            return 0;
        }

        List<String> sorted = createSortedImmutableChainList(chains);
        return sorted.hashCode();
    }
}
