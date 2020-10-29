package com.caversoft.log;

import org.openide.modules.ModuleInstall;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * Log module installer.
 *
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @date $Id$
 */
public class Installer extends ModuleInstall {

    @Override
    public void restored() {
        //TODO when console ready
        //Console console = Lookup.getDefault().lookup(Console.class);
        //console.addCommand(new LogCommand());

        // log window is forced to initialize
        WindowManager.getDefault().invokeWhenUIReady(new Runnable() {
            @Override
            public void run() {
                TopComponent tc = WindowManager.getDefault().findTopComponent("LogTopComponent");
            }
        });
    }
}
