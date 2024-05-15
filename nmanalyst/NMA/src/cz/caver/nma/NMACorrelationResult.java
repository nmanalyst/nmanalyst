/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import java.io.File;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 *
 * @author Pierre
 */
public class NMACorrelationResult implements NMAResultBase, Comparable<NMACorrelationResult>, Serializable {

    /**
     * Unique ID.
     */
    final private int internalId;
    private final Structure structure;

    /**
     * Computation directory of current results.
     */
    private File computationDirectory = null;

    private Map<Residue, Map<Residue, Double>> corrMapByStructFromCorrRes = new HashMap<>();

    public NMACorrelationResult(int id, Structure structure) {
        this.internalId = id;
        this.structure = structure;
    }

    public Map<Residue, Map<Residue, Double>> getCorrMapByStructFromCorrRes() {
        return corrMapByStructFromCorrRes;
    }

    public void setCorrMapByStructFromCorrRes(Map<Residue, Map<Residue, Double>> corrMapByStructFromCorrRes) {
        this.corrMapByStructFromCorrRes = corrMapByStructFromCorrRes;
    }

    /**
     * Converts the corrMapByStruct to a 2D double array.
     *
     * @return 2D array representation of the cross-correlation matrix.
     */
    public double[][] toMatrix() {
        int numResidues = structure.getResidues().stream().filter(
        r -> r.isAminoAcid() && !r.isSolvent()
        ).collect(Collectors.toList()).size();
        double[][] matrix = new double[numResidues][numResidues];

        // Fill the matrix with correlation values
        for (Map.Entry<Residue, Map<Residue, Double>> entry1 : corrMapByStructFromCorrRes.entrySet()) {
            Residue residue1 = entry1.getKey();
            int index1 = residue1.getId();

            for (Map.Entry<Residue, Double> entry2 : entry1.getValue().entrySet()) {
                Residue residue2 = entry2.getKey();
                int index2 = residue2.getId();
                matrix[index1][index2] = entry2.getValue();
            }
        }

        return matrix;
    }

    public int getInternalId() {
        return internalId;
    }

    @Override
    public void setComputationDirectory(File directory) {
        computationDirectory = directory;
    }

    @Override
    public File getComputationDirectory() {
        return computationDirectory;
    }

    //TODO ControlalbleStructure
    @Override
    public Structure getStructure() {
        return structure;
    }

    @Override
    public int hashCode() {
        int hash = 5;
        hash = 89 * hash + this.internalId;
        return hash;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }

        final NMACorrelationResult other = (NMACorrelationResult) obj;
        if (!this.structure.equals(other.structure)) {
            return false;
        }
        return this.internalId == other.internalId;

    }

    @Override
    public int compareTo(NMACorrelationResult o) {
        return Integer.compare(internalId, o.internalId);
    }

}
