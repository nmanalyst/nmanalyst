package cz.caver.bioprodict;

import cz.caver.bioprodict.web.Comm3dm;
import org.openide.modules.ModuleInstall;

public class Installer extends ModuleInstall {

    @Override
    public void restored() {
        // licence logic
        Comm3dm.LICENCE = BioprodictHelper.readLicence();
    }
}
