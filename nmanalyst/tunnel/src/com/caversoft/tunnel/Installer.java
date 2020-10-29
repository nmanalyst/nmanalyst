package com.caversoft.tunnel;

import com.caversoft.caverapi.caver3.api.Caver3;
import com.caversoft.tunnel.color.TunnelColorController;
import org.openide.modules.ModuleInstall;
import org.openide.util.Lookup;

public class Installer extends ModuleInstall {
    
    @Override
    public void restored() {
        // init Caver3
        Caver3.init();
        
        // install tunnel color controller
        Lookup.getDefault().lookup(TunnelColorController.class);
        
        // register tunnel console variables
        TunnelVariables.init();
    }
    
}
