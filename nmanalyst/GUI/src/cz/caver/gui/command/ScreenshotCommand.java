package cz.caver.gui.command;

import com.caversoft.color.Color;
import com.caversoft.configuration.Configuration;
import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.CommandHelper;
import com.caversoft.console.command.Syntax.RE;
import com.caversoft.core.utilities.file.FileUtilities;
import cz.caver.controller.settings.SettingsController;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import java.io.File;
import org.openide.util.Lookup;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author Jan Byška <author07@nmanalyst.invalid>
 */
public class ScreenshotCommand extends AbstractCommand {
    
    private SettingsController settingsController = Lookup.getDefault().lookup(SettingsController.class);
    private RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
    private Configuration configuration = Lookup.getDefault().lookup(Configuration.class);

    public ScreenshotCommand() {
       command = "screenshot";
       description = "Takes a screenshot.";
       syntax.option("width", RE.INTEGER, "screenshot width").parameter(true, RE.PATH).build();
       // examples
       addExample("screenshot screen.png", "takes screenshot");
       addExample("screenshot -width 2000 screen.png", "takes screenshot, image is scaled according to width");
    }

    @Override
    public String getDescripiton() {
        return "takes a screenshot";
    }

    @Override
    public void execute() {
        String[] params = CommandHelper.splitInputLine(parameters);

        // visualisation window dimensions are determined
        TopComponent tc = WindowManager.getDefault().findTopComponent("VisualizationTopComponent");
        int width = tc.getSize().width;
        int height = tc.getSize().height;
        
        String filename = params[0];
        if (params.length == 3) {
            // width is set
            int customWidth = Integer.parseInt(params[1]);
            float scale = customWidth / (float) width;
            width = customWidth;
            height = Math.round(scale * height);
            filename = params[2];
        }
        
        File file = CommandHelper.createFile(filename);
        if (!FileUtilities.canWrite(file)) {
            setError("cannot write to the file");
        }
        
        File dir = file.getParentFile();
        configuration.setParameter(Configuration.PARAM_SCREENSHOT_DIRECTORY, dir.getAbsolutePath());
        
        renderManager.requestScreenshot(file, width, height, false,
                (Color) configuration.getParameter("BACKGROUND_COLOR"));
        
        RenderingRefresher.requestRefresh();
    }
    
}
