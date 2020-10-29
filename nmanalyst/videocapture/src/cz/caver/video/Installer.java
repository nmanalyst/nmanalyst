package cz.caver.video;

import cz.caver.renderer.RenderManager;
import org.openide.modules.ModuleInstall;
import org.openide.util.Lookup;

public class Installer extends ModuleInstall {

    @Override
    public void restored() {
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        rm.registerPostProcessor(Lookup.getDefault().lookup(VideoCapture.class));
    }
}
