package cz.caver.nma.model;

import com.caversoft.caverapi.caver3.api.IncompleteDataException;
import com.caversoft.structure.Structure;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Class representing the result of the nma computation. Contains the set of
 * resulting nmas Philosophy:
 * <p>
 * NMAResult -> NMA
 * <p>
 * Such design can capture clustering, tracking and also dynamic nmas.
 *
 * @author Petr Beneš <author17@nmanalyst.invalid>
 * @author Ondřej Strnad <author07@nmanalyst.invalid>
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @author Matúš Kotry <author16@nmanalyst.invalid>
 */
public class NMAResult implements Comparable<NMAResult> {

    /**
     * Unique ID.
     */
    private int id;
    /**
     * Channel name.
     */
    private String name;
    /**
     * Related structure.
     */
    private String type;
    //TODO ControlalbleStructure
    private final Structure structure;
    /**
     * Included nmas. Each nma represents a cluster evolving in time.
     */
    private NMAs nmas;
    /**
     * Caver3 computation settings.
     */
    private String compnmaConfigData = null;
    /**
     * Computation directory of current results.
     */
    private File computationDirectory = null;
    /**
     * Externally pointed config.txt.
     */
    private File externalConfigFile = null;
    private Map<Integer, String> filenames = new HashMap<>();
    private List<String> computedForChainList = new ArrayList<>();

    private Boolean isComputed =  Boolean.FALSE;
    /**
     * NMA result constructor.
     */
    public NMAResult(int id, Structure structure) throws IncompleteDataException {
        this.id = id;
        this.structure = structure;
        this.name = "SET#" + id;
    }

    public File getExternalConfigFile() {
        return externalConfigFile;
    }

    public void setExternalConfigFile(File externalConfigFile) {
        this.externalConfigFile = externalConfigFile;
    }

    public void addFilename(int snapId, String filename) {
        filenames.put(snapId, filename);
    }

    public Map<Integer, String> getFilenames() {
        return filenames;
    }

    /**
     * Finds the index of filename. Since Caver 3 produces filenames "aaa.pdb0"
     * when no number character is presented in original filename such a fix is
     * necessary.
     *
     * @param name
     * @return
     */
    public int findFilename(String name) {
        for (int i = 0; i < filenames.size(); i++) {
            String filename = filenames.get(i);

            if (name.startsWith(filename)) {
                return i;
            }
        }

        return -1;
    }

    public void setFilenames(Map<Integer, String> filenames) {
        this.filenames = filenames;
    }

    public void setComputationDirectory(File directory) {
        computationDirectory = directory;
    }

    public File getComputationDirectory() {
        return computationDirectory;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    //TODO ControlalbleStructure
    public Structure getStructure() {
        return structure;
    }

    /**
     * Returns the number of nmas currently present in the result.
     *
     * @return nma count
     */
    public int getNMACount() {
        return nmas.size();
    }

    public NMAs getNMAs() {
        return nmas;
    }

    public void setNMAs(NMAs nmas) {
        this.nmas = nmas;
    }

    public void setCaver3ConfigData(String data) {
        compnmaConfigData = data;
    }

    public List<String> getComputedForChainList() {
        return computedForChainList;
    }

    public void setComputedForChainList(List<String> computedForChainList) {
        this.computedForChainList = computedForChainList;
    }

    /**
     * Retrieves a tunnel by its id.
     *
     * @param id
     * @return
     */
    public NMA getNMAByInternalId(int internalId) {
        return nmas.getNMAList().stream()
                .filter(t -> t.getInternalId() == internalId)
                .findAny()
                .orElse(null);
    }

    /**
     * Removes nma from list.
     *
     * @param nma nma to be removed
     */
    public void removeNMA(NMA nma) {
        nmas.getNMAList().remove(nma);
    }

    public Boolean getIsComputed() {
        return isComputed;
    }

    public void setIsComputed(Boolean isComputed) {
        this.isComputed = isComputed;
    }
    
    @Override
    public String toString() {
        return name;
    }

    @Override
    public int hashCode() {
        int hash = 5;
        hash = 89 * hash + this.id;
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

        final NMAResult other = (NMAResult) obj;
        if (!this.structure.equals(other.structure)) {
            return false;
        }
        return this.id == other.id;

    }

    @Override
    public int compareTo(NMAResult o) {
        return Integer.compare(id, o.id);
    }

}
