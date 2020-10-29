package com.caversoft.color;

import com.caversoft.configuration.Configuration;
import org.openide.modules.ModuleInstall;
import org.openide.util.Lookup;

public class Installer extends ModuleInstall {

    @Override
    public void restored() {
        // global colors directory
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        configuration.introduceParameter("CAVER_COLORS_DIR", ((String) configuration.getParameter("CAVER_HOME_DIR")) + System.getProperty("file.separator") + "colors");
    }
}
