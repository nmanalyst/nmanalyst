package com.caversoft.sites;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;

/**
 * Origin of structure's site's of interest data.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
@WorkspaceType(uuid = "6d0322b0-96b1-44c0-a371-4a46bae1c93f")
public enum SiteSource {

    @XStreamAlias("PDB")
    PDB("PDB"),
    
    @XStreamAlias("CSA")
    CSA("CSA"),
    
    @XStreamAlias("LIGASITE")
    LIGASITE("LigASite"),  
    
    @XStreamAlias("UNIPROT")
    UNIPROT("Uniprot"),   
    
    @XStreamAlias("CUSTOM")
    CUSTOM("Custom"),
    
    @XStreamAlias("FPOCKET")
    FPOCKET("Fpocket");  
    
    /**
     * Description of the site of interest.
     */
    private final String decriprion;

    private SiteSource(String description) {
        this.decriprion = description;
    }

    @Override
    public String toString() {
        return decriprion;
    }
}
