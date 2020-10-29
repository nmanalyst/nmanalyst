package cz.caver.renderer;

import com.caversoft.console.Console;
import cz.caver.renderer.command.CenterCommand;
import cz.caver.renderer.command.ColorCommand;
import cz.caver.renderer.command.HideCommand;
import cz.caver.renderer.command.LabelCommand;
import cz.caver.renderer.command.ObserveCommand;
import cz.caver.renderer.command.SelectCommand;
import cz.caver.renderer.command.ShowCommand;
import cz.caver.renderer.command.UnlabelCommand;
import cz.caver.renderer.command.ZoomCommand;
import cz.caver.renderer.controller.InteractionManager;
import cz.caver.renderer.display.background.BackgroundColorController;
import cz.caver.renderer.util.AutoRotationManager;
import cz.caver.renderer.util.CameraZoomManager;
import cz.caver.renderer.util.HighlightManager;
import org.openide.modules.ModuleInstall;
import org.openide.util.Lookup;

public class Installer extends ModuleInstall {

    @Override
    public void restored() {
        // background color controller is touched
        Lookup.getDefault().lookup(BackgroundColorController.class);

        // commands are registered
        Console console = Lookup.getDefault().lookup(Console.class);
        console.addCommand(new ShowCommand());
        console.addCommand(new HideCommand());
        console.addCommand(new LabelCommand());
        console.addCommand(new UnlabelCommand());
        console.addCommand(new ColorCommand());
        console.addCommand(new ZoomCommand());
        console.addCommand(new CenterCommand());
        console.addCommand(new SelectCommand());
        console.addCommand(new ObserveCommand());
        
        // touch (instantiate) interaction manager
        Lookup.getDefault().lookup(InteractionManager.class);
        
        // register the global instance of AutoRotationManager as rendering preprocessor
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        AutoRotationManager arm = Lookup.getDefault().lookup(AutoRotationManager.class);
        rm.registerPreProcessor(arm);
        
        // register the global instance of CameraZoomManager as rendering preprocessor
        CameraZoomManager czm = Lookup.getDefault().lookup(CameraZoomManager.class);
        rm.registerPreProcessor(czm);
        
        HighlightManager hm = Lookup.getDefault().lookup(HighlightManager.class);
        rm.registerPreProcessor(hm);
    }
    
}
