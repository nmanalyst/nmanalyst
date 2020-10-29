package com.caversoft.structure;

import com.caversoft.structure.color.StructureColorController;
import org.openide.modules.ModuleInstall;
import org.openide.util.Lookup;

public class Installer extends ModuleInstall {

    @Override
    public void restored() {
        // touch structure color controller
        Lookup.getDefault().lookup(StructureColorController.class);
    }
    
}
