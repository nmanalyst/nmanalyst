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

@WorkspaceType(uuid = "06346663-913d-4e09-87a0-64f64677d22a",
        fieldOrder = {"structure", "datasets", "activeTunnel", "cursorPosition",
            "computationDirectory", "chartComboBoxString", "amplitude"})
public class StorableCombineNMAChart {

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

    @XStreamAlias("chartComboBoxString")
    public String chartComboBoxString;
    
    @XStreamAlias("amplitude")
    public float amplitude;
    
    public StorableCombineNMAChart() {
        // For deserialization
    }

}
