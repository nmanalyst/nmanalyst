package com.caversoft.loader;

import org.openide.modules.ModuleInstall;
import org.openide.util.Lookup;

/**
 * Initialization of the loader module.
 *
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 * @date $Id$
 */
public class Installer extends ModuleInstall {

    @Override
    public void restored() {
        LoaderController loaderController = Lookup.getDefault().lookup(LoaderController.class);       
    }
}
