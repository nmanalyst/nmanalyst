package com.caversoft.sites.gui;

import com.caversoft.sites.Site;
import com.caversoft.sites.SiteController;
import com.caversoft.sites.SiteLoadListener;
import com.caversoft.structure.Structure;
import java.util.List;
import java.util.concurrent.Future;
import org.openide.util.Lookup;

/**
 * Wrapper for common tasks that are related to sites and that require GUI
 * interaction.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class SiteFunctions {
    
    private static final SiteController sc = Lookup.getDefault().lookup(SiteController.class);
    
    public static void addSite(Structure structure, Site site) {
        addSite(structure, site, null);
    }
    
    public static void addSite(Structure structure, Site site, final SiteLoadListener l) {
        // AJ: Disabled in version 2.0
//        final ProgressHandle ph = ProgressHandleFactory.createHandle("Loading UniProt sites");
//        ph.start();

        // start the add
        sc.addSite(structure, site, new SiteLoadListener() {
            @Override
            public void sitesLoaded(List<Site> sites) {
//                ph.finish();
                if (l != null) {
                    l.sitesLoaded(sites);
                }
            }

            @Override
            public void sitesLoadFailed() {
                // never happens, see SiteController#getOrLoadSites
            }
        });
    }
    
    public static void getOrLoadSites(Structure structure) {
        getOrLoadSites(structure, null);
    }
    
    public static Future<List<Site>> getOrLoadSites(Structure structure, final SiteLoadListener l) {
        // AJ: Disabled in version 2.0
//        final ProgressHandle ph = ProgressHandleFactory.createHandle("Loading UniProt sites");
//        ph.start();
        
        // start the load
        final Future<List<Site>> sites = sc.getOrLoadSites(structure, new SiteLoadListener() {
            @Override
            public void sitesLoaded(List<Site> sites) {
//                ph.finish();
                if (l != null) {
                    l.sitesLoaded(sites);
                }
            }

            @Override
            public void sitesLoadFailed() {
                // never happens, see SiteController#getOrLoadSites
            }
        });
        
        return sites;
    }
    
}
