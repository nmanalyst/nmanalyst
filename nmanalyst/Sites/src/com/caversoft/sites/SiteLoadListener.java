package com.caversoft.sites;

import java.util.EventListener;
import java.util.List;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface SiteLoadListener extends EventListener {
    
    public void sitesLoaded(List<Site> sites);
    
    public void sitesLoadFailed();
    
}
