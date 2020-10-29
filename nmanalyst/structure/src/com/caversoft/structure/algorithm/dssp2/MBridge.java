package com.caversoft.structure.algorithm.dssp2;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
class MBridge implements Comparable<MBridge> {

    MBridgeType type;
    int sheet, ladder;
    Set<MBridge> link = new HashSet<>();
    Deque<Integer> i = new ArrayDeque<>(), j = new ArrayDeque<>();
    String chainI, chainJ;

    @Override
    public int compareTo(MBridge o) {
        // return chainI < b.chainI or (chainI == b.chainI and i.front() < b.i.front());
        int result = chainI.compareTo(o.chainI);
        if (result == 0) {
            result = Integer.compare(i.getFirst(), o.i.getFirst());
        }
        return result;
    }

}
