package com.caversoft.sites;

import org.openide.modules.ModuleInstall;
import org.openide.util.Lookup;

/**
 * This class defines optional custom module lifecycle hooks.
 *
 * @author <a href="mailto:author07@nmanalyst.invalid">Ondřej Strnad</a>
 */
public class Installer extends ModuleInstall {

    /**
     * {@inheritDoc}
     * <p>
     * When invoked it will restore the CSA and LigASite databases.
     */
    @Override
    public void restored() {
        SiteController siteController = Lookup.getDefault().lookup(SiteController.class);

        // copy CSA database to the storage if not exist        
        siteController.restoreCSADatabase(false);

        // copy LigASite database to the storage if not exist
        siteController.restoreLigASiteDatabase(false);
    }
}
