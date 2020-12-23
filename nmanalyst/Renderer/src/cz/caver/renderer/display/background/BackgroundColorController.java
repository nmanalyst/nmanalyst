package cz.caver.renderer.display.background;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.gui.ColorTopComponent;
import com.caversoft.color.gui.ColoringPanel;
import com.caversoft.console.variables.Variable;
import com.caversoft.console.variables.VariableListener;
import com.caversoft.console.variables.VariablesEngine;
import com.caversoft.console.variables.VariablesList;
import com.caversoft.console.variables.types.ColorVariable;
import cz.caver.controller.settings.StorableSettings;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.Priority;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.WorkspaceListener;
import cz.caver.workspace.annotation.WorkspaceMember;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;
import org.openide.windows.WindowManager;

/**
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
@ServiceProvider(service = BackgroundColorController.class)
@WorkspaceMember(uuid = "58d1e6a9-05d0-46b4-ab56-4731d269a876", priority = Priority.HIGH)
public final class BackgroundColorController extends ColorController implements WorkspaceListener, VariableListener {

    public static final String CONFIGURATION_PARAM_BACKGROUND_COLOR = "BACKGROUND_COLOR";
    
    public BackgroundColorController() {
        // backround color parameter is set
        if (configuration.getParameter(CONFIGURATION_PARAM_BACKGROUND_COLOR) == null) {
            configuration.introduceParameter(CONFIGURATION_PARAM_BACKGROUND_COLOR, Color.BLACK);
        }
        init();
    }

    private void init() {
        // background coloring panel is registered
        registerGlobalSettingsColoringPanel(new GlobalColoringPanel(this));

        VariablesEngine engine = Lookup.getDefault().lookup(VariablesEngine.class);
        engine.addListener(this);
    }

    public Color getColor() {
        return (Color) configuration.getParameter(CONFIGURATION_PARAM_BACKGROUND_COLOR);
    }
    
    @Override
    public void setColor(int elementId, Color color) {
        configuration.setParameter(CONFIGURATION_PARAM_BACKGROUND_COLOR, color);
    }

    @Override
    public Object save(SaveContext context) throws Exception {
        StorableSettings settings = new StorableSettings();
        settings.backgroundColor = (Color) configuration.getParameter(CONFIGURATION_PARAM_BACKGROUND_COLOR);
        return settings;
    }

    @Override
    public void load(Object data, LoadContext context) throws Exception {
        StorableSettings settings = (StorableSettings) data;
        configuration.setParameter(CONFIGURATION_PARAM_BACKGROUND_COLOR, settings.backgroundColor);
    }

    @Override
    public void variableChanged(Variable<?> variable) {
        switch (variable.getName()) {
            case VariablesList.BACKGROUND_COLOR:
                ColorVariable c = (ColorVariable) variable;
                configuration.setParameter(CONFIGURATION_PARAM_BACKGROUND_COLOR, c.getColor());
                break;
        }
    }

    @Override
    public void variableUpdateRequest(Variable<?> variable) {
        switch (variable.getName()) {
            case VariablesList.BACKGROUND_COLOR:
                ColorVariable c = (ColorVariable) variable;
                c.setColor((Color) configuration.getParameter(CONFIGURATION_PARAM_BACKGROUND_COLOR));
                break;
        }
    }

    /**
     * Adds a custom coloring panel to the coloring window.
     *
     * @param panel
     */
    private void registerGlobalSettingsColoringPanel(final ColoringPanel panel) {
        WindowManager.getDefault().invokeWhenUIReady(new Runnable() {
            @Override
            public void run() {
                ColorTopComponent ctc = (ColorTopComponent) WindowManager.getDefault().findTopComponent("ColorTopComponent");
                ctc.registerGlobalSettingsColoringPanel(panel);
            }
        });
    }
    
}
