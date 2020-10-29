package com.caversoft.configuration;

import org.openide.modules.ModuleInstall;
import org.openide.util.Lookup;

public class Installer extends ModuleInstall {

    Configuration configuration = Lookup.getDefault().lookup(Configuration.class);

    @Override
    public void restored() {
        // config is automatically created and loaded using Configuration.java
    }

    @Override
    public void close() {
        configuration.toFile();
    }

}
