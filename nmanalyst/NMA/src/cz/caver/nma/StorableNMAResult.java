/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import com.caversoft.structure.Structure;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.nma.model.NMAResult;
import cz.caver.workspace.annotation.WorkspaceType;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 *
 * @author Pierre
 */
@WorkspaceType(uuid = "7b7d6c85-d338-4a92-b41d-990c26014299",
        fieldOrder = {"id", "name", "type", "structure", "storableNmas", "computationDirectory", "filenames"})
public class StorableNMAResult {

    // Possible to have a Storable wrapped in a Storable
    //@XStreamAlias("bindingSite")
    //public StorableSite bindingSite;
    // -------------------------------------------------
    @XStreamAlias("id")
    public int id;

    @XStreamAlias("name")
    public String name;

    @XStreamAlias("type")
    public String type;

    @XStreamAlias("structure")
    public Structure structure;

    @XStreamAlias("storableNmas")
    public StorableNMAs storableNmas;

    @XStreamAlias("computationDirectory")
    public File computationDirectory;

    @XStreamAlias("filenames")
    public Map<Integer, String> filenames = new HashMap<>();

    public StorableNMAResult(NMAResult nmaResult) {
        id = nmaResult.getId();
        name = nmaResult.getName();
        type = nmaResult.getType();
        structure = nmaResult.getStructure();
        computationDirectory = nmaResult.getComputationDirectory();
        filenames = nmaResult.getFilenames();

    }
}
