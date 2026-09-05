/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import com.caversoft.structure.controller.StorableStructure;
import com.caversoft.tunnel.model.StorableTunnel;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.visualization.workspace.old.StorableDataset;
import cz.caver.workspace.annotation.WorkspaceType;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@WorkspaceType(uuid = "b92e7e0a-4e5f-4c6d-9c78-f13cf1b75ae8",
        fieldOrder = {"structure", "datasets", "activeTunnel", "cursorPosition",
            "computationDirectory",
            "nmaSlider", "amplitudeSlider", "chartComboBoxString", "colorByAverageOverlapCheckBoxState",
            "sortByAverageOverlapCheckBoxState", "sortingJToggleButtonState",
            "suggestionResult"})
public class StorableNMAChart {

    @XStreamAlias("structure")
    public StorableStructure structure;

    @XStreamAlias("datasets")
    public Map<StorableTunnel, StorableDataset> datasets = new HashMap<>();

    /**
     * The currently active tunnel stored in controller.
     */
    @XStreamAlias("activeTunnel")
    public Optional<StorableTunnel> activeTunnel = Optional.empty();

    /**
     * The positions of MoleCollar cursor. TODO change to allow multiple values
     * later.
     */
    @XStreamAlias("cursorPosition")
    public double cursorPosition;

    @XStreamAlias("computationDirectory")
    public File computationDirectory;

    @XStreamAlias("nmaSlider")
    public int nmaSlider;

    @XStreamAlias("amplitudeSlider")
    public float amplitudeSlider;

    @XStreamAlias("chartComboBoxString")
    public String chartComboBoxString;

    @XStreamAlias("colorByAverageOverlapCheckBoxState")
    public boolean colorByAverageOverlapCheckBoxState;

    @XStreamAlias("sortByAverageOverlapCheckBoxState")
    public boolean sortByAverageOverlapCheckBoxState;

    @XStreamAlias("sortingJToggleButtonState")
    public boolean sortingJToggleButtonState;

    /**
     * The average-overlap ranking the three flags above select, or null when
     * the ranking was never run. Appended last so that a workspace written
     * before this field existed still reads back — it simply arrives null.
     */
    @XStreamAlias("suggestionResult")
    public StorableSuggestionResult suggestionResult;

    public StorableNMAChart() {
        // For deserialization
    }

}
