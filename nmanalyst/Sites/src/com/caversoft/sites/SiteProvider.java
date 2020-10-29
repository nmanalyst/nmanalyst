package com.caversoft.sites;

import com.caversoft.structure.Structure;
import java.util.List;

/**
 * Implementation of this interface can extend CAVER Analyst by providing more
 * binding sites.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface SiteProvider {
    
    /**
     * Gets sites for the specified structure.
     * 
     * @param structure
     * @return sites
     */
    List<SiteRecord> getSites(Structure structure);
    
}
