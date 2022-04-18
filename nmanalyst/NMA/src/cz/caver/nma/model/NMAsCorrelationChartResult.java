/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.model;

/**
 *
 * @author Pierre
 */
import com.caversoft.structure.Structure;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;

/**
 *
 * @author pierreb
 */
public class NMAsCorrelationChartResult implements Comparable<NMAsCorrelationChartResult> {

    private NMAs nmas;
    private Structure structure;
    /**
     * Unique ID.
     */
    final private int internalId;
    private List<HashMap<NMA, Float>> out;
    /**
     * Counter for generating of unique ID's.
     */
    private static int idCounter = 0;

    public NMAsCorrelationChartResult(NMAs nmas, Structure structure) {
        this.internalId = ++idCounter;
        this.nmas = nmas;
        this.structure = structure;
        this.out = new ArrayList<>();
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof NMAsCorrelationChartResult)) {
            return false;
        }
        NMAsCorrelationChartResult other = (NMAsCorrelationChartResult) obj;
        return nmas.equals(other.getNmas()) && structure.equals(other.getStructure());
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 79 * hash + internalId;
        //hash = 79 * hash + Objects.hashCode(this.name);
        return hash;
    }

    @Override
    public int compareTo(NMAsCorrelationChartResult o) {
        return Comparator
                .comparing(NMAsCorrelationChartResult::getInternalId)
                .thenComparing(NMAsCorrelationChartResult::getNmas)
                .compare(this, o);
    }

    public int getInternalId() {
        return internalId;
    }

    public NMAs getNmas() {
        return nmas;
    }

    public void setNmas(NMAs nmas) {
        this.nmas = nmas;
    }

    public Structure getStructure() {
        return structure;
    }

    public void setStructure(Structure structure) {
        this.structure = structure;
    }

    public List<HashMap<NMA, Float>> getOut() {
        return out;
    }

    public void setOut(List<HashMap<NMA, Float>> out) {
        this.out = out;
    }
}
