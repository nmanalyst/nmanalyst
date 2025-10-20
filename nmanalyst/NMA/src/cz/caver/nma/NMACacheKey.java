/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import com.caversoft.structure.Structure;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 *
 * @author Pierre
 */
/**
 * Cache key for normal mode and fluctuation computations. Uniquely identifies a
 * computation by structure + chains + atom count.
 */
public class NMACacheKey {

    private final Structure structure;
    private final List<String> chainIds;
    private final int atomCount;
    private final int hashCode;

    public NMACacheKey(Structure structure, List<String> chainIds) {
        this.structure = structure;
        this.chainIds = new ArrayList<>(chainIds);
        Collections.sort(this.chainIds); // Ensure consistent order
        this.atomCount = calculateAtomCount(structure, chainIds);
        this.hashCode = Objects.hash(structure, this.chainIds, atomCount);
    }

    private int calculateAtomCount(Structure structure, List<String> chainIds) {
        return structure.getChains().stream()
                .filter(chain -> chainIds.contains(chain.getIdentifier()))
                .mapToInt(chain -> chain.getResidues().size())
                .sum();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof NMACacheKey)) {
            return false;
        }
        NMACacheKey that = (NMACacheKey) o;
        return atomCount == that.atomCount
                && Objects.equals(structure, that.structure)
                && Objects.equals(chainIds, that.chainIds);
    }

    @Override
    public int hashCode() {
        return hashCode;
    }

    @Override
    public String toString() {
        return structure.getName() + "_chains:" + String.join(",", chainIds) + "_atoms:" + atomCount;
    }

    public Structure getStructure() {
        return structure;
    }

    public List<String> getChainIds() {
        return new ArrayList<>(chainIds);
    }
}
