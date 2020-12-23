package com.caversoft.sites;

import java.util.EventListener;

/**
 * Interface representing a component which is able to listen and react to
 * structure site events.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface SiteListener extends EventListener {

    /**
     * Represents a reaction on a site addition.
     *
     * @param site added site
     */
    public void siteAdded(Site site);
    
    /**
     * Represents a reaction on a site removal. Currently the event is never
     * fired.
     *
     * @param site removed site
     */
    public void siteRemoved(Site site);
    
    /**
     * Represents a reaction on a change of current site.
     *
     * @param site new current site
     */
    public void currentSiteChanged(Site site);
    
}
