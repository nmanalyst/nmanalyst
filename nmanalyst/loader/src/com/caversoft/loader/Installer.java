package com.caversoft.loader;

import org.openide.modules.ModuleInstall;
import org.openide.util.Lookup;

/**
 * Initialization of the loader module.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class Installer extends ModuleInstall {

    @Override
    public void restored() {
        LoaderController loaderController = Lookup.getDefault().lookup(LoaderController.class);       
    }
}
