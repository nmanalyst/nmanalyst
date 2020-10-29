package com.caversoft.tunnel.model;

import com.caversoft.sites.StorableSite;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = "ad8494ae-018d-430e-a1ea-5eb4f279d3c4",
        fieldOrder = { "bindingSite", "includedItems", "name", "tunnels", "caver3ConfigData", "computationDirectory",
            "externalConfigFile", "filenames", "loadedFrames" })
public class StorableTunnelResult {
    
    @XStreamAlias("bindingSite")
    public StorableSite bindingSite;
    
    @XStreamAlias("includedItems")
    public Set<String> includedItems;
    
    @XStreamAlias("name")
    public String name;
    
    @XStreamAlias("tunnels")
    public List<StorableTunnel> tunnels;
    
    @XStreamAlias("caver3ConfigData")
    public String caver3ConfigData;
    
    @XStreamAlias("computationDirectory")
    public File computationDirectory;
    
    @XStreamAlias("externalConfigFile")
    public File externalConfigFile;
    
    @XStreamAlias("filenames")
    public Map<Integer, String> filenames;
    
    @XStreamAlias("loadedFrames")
    public Set<Integer> loadedFrames;
    
    public StorableTunnelResult() {
        // For deserialization
    }
    
    public StorableTunnelResult(TunnelResult result) {
        includedItems = result.getIncludedItems();
        name = result.getName();
        tunnels = new ArrayList<>();
        caver3ConfigData = result.getCaver3SettingsData();
        computationDirectory = result.getComputationDirectory();
        externalConfigFile = result.getExternalConfigFile();
        filenames = result.getFilenames();
        loadedFrames = result.getLoadedFrames();
    }
    
}
