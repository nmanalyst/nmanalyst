package com.caversoft.color.gui;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColorScheme;
import com.caversoft.color.ColorSchemeListener;
import com.caversoft.color.ColorSchemeManager;
import com.caversoft.color.Colorable;
import com.caversoft.color.UserColorSchemeException;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.color.strategy.ColoringStrategyParameter;
import com.caversoft.core.gui.dialog.AbstractDialog;
import com.caversoft.core.gui.dialog.Dialogs;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 * Coloring panel base class.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public abstract class ColoringPanel extends JPanel {

    protected final ColorSchemeManager schemeManager = Lookup.getDefault().lookup(ColorSchemeManager.class);
    protected ColorController colorController;
    /**
     * Position among other coloring panels.
     */
    protected int position;
    /**
     * Currently present elements.
     */
    protected final Map<Integer, String> presentElements = new LinkedHashMap<>();
    /**
     * Component to display currently present elements and their colors.
     */
    protected JPanel coloredElementsPanel;
    protected boolean keepColorChanges = false;
    protected boolean reactToEvents = false;

    public ColoringPanel(ColorController controller, int position) {
        this.colorController = controller;
        this.position = position;

        ColorSchemeListener listener = new ColorSchemeListener() {
            @Override
            public void colorSchemeAdded(String schemeName) {
                setKeepColorChanges(true);
                refreshColorSchemes(true);
                setKeepColorChanges(false);
            }

            @Override
            public void colorSchemeRemoved(String schemeName) {
                setKeepColorChanges(true);
                refreshColorSchemes(true);
                setKeepColorChanges(false);
            }
        };

        schemeManager.addListener(listener);
    }

    public int getPosition() {
        return position;
    }

    /**
     * Gets unique present elements of currently active colorable.
     *
     * @return
     */
    protected Map<Integer, String> getPresentElements() {
        return presentElements;
    }

    protected void refreshPresentElements() {
        if (SwingUtilities.isEventDispatchThread()) {
            // Existing code
            Colorable colorable = colorController.getActiveColorable();
            if (colorable == null) {
                return;
            }
            ColoringStrategy cs = getCurrentColoringStrategy();
            Comparator<Integer> c = cs.getElementComparator();

            // sort color elements using custom comparator
            Map<Integer, String> sortedElements = new TreeMap<>(c);
            for (ColorProfile profile : colorController.getActiveColorProfiles()) {
                // combine all possible present elements, see AtomElementColoringStrategy
                sortedElements.putAll(cs.getPresentElements(colorable, profile));
            }
            presentElements.clear();
            presentElements.putAll(sortedElements);
        } else {
            SwingUtilities.invokeLater(() -> refreshPresentElements());
        }

    }

    /**
     * Forces color labels redisplay after some change happened.
     */
    protected void refreshColorLabels() {
        if (SwingUtilities.isEventDispatchThread()) {
            coloredElementsPanel.removeAll();

            Colorable colorable = colorController.getActiveColorable();
            if (colorable == null) {
                coloredElementsPanel.revalidate();
                coloredElementsPanel.repaint();
                return;
            }

            refreshPresentElements();

            ColoringStrategy cs = getCurrentColoringStrategy();

            presentElements.forEach((id, name) -> {
                coloredElementsPanel.add(new ColorPanel(
                        id, name, cs.getElementDescription(id, colorable), getColor(id), colorController));
            });

            coloredElementsPanel.revalidate();
            coloredElementsPanel.repaint();
        } else {
            SwingUtilities.invokeLater(() -> refreshColorLabels());
        }
    }

    protected void setKeepColorChanges(boolean keepColorChanges) {
        this.keepColorChanges = keepColorChanges;
    }

    protected boolean keepColorChanges() {
        return keepColorChanges;
    }

    /**
     * Enables / disables all GUI.
     *
     * @param enabled
     */
    protected abstract void setGUIEnabled(boolean enabled);

    /**
     * Gets currently active coloringStragety.
     *
     * @return
     */
    public abstract ColoringStrategy getCurrentColoringStrategy();

    /**
     * Loads active coloring strategy from a profile.
     *
     * @param profile color profile
     */
    protected abstract void loadGUIFromProfile(ColorProfile profile);

    /**
     * Gets currently active color scheme.
     *
     * @return
     */
    protected abstract ColorScheme getCurrentColorScheme();

    protected abstract void refreshColorSchemes(boolean withReaction);

    /**
     * Returns name of currently displayed colorable entity.
     *
     * @return colorable name
     */
    protected abstract String getColorableName();

    protected boolean anyCurrentColorAmbigious(ColoringStrategy strategy) {
        return getPresentElements().keySet().stream()
                .anyMatch(id -> getColor(id, strategy) == null);
    }

    /**
     * Gets color for element with given ID. Has to resolve different colors
     * when multiple entities are present.
     *
     * @param elementId id of colored element
     *
     * @return color of element with given if all colors are the same or
     * {@code null}.
     */
    protected Color getColor(int elementId) {
        ColoringStrategy strategy = getCurrentColoringStrategy();
        if (strategy == null) {
            return null;
        }
        return getColor(elementId, strategy);
    }

    /**
     * Gets color for element with given ID. Has to resolve different colors
     * when multiple entities are present.
     *
     * @param elementId id of colored element
     * @param strategy
     *
     * @return color of element with given if all colors are the same or
     * {@code null}.
     */
    protected Color getColor(int elementId, ColoringStrategy strategy) {
        // Check not only colorController and its profiles, but also the strategy
        if (colorController == null
                || colorController.getActiveColorProfiles() == null
                || strategy == null) {
            return null;
        }

        List<Color> presentElementColors = new ArrayList<>();
        for (ColorProfile profile : colorController.getActiveColorProfiles()) {
            // Only retrieve colors if the element is present
            if (presentElements.containsKey(elementId)) {
                presentElementColors.add(strategy.getElementColor(elementId, profile));
            }
        }

        // check whether all colors are the same
        if (presentElementColors.isEmpty()) {
            // if no color for such element is present
            return null;
        } else {
            // comparing colors of same elements from different rendering strategies
            for (int i = 1; i < presentElementColors.size(); i++) {
                if (!presentElementColors.get(0).equals(presentElementColors.get(i))) {
                    // if difference is found, null is returned
                    return null;
                }
            }
            return presentElementColors.get(0);
        }
    }

    protected Object getParameter(ColoringStrategy strategy, ColoringStrategyParameter<?> parameter) {
        // parameters of strategy are gathered
        List<Object> parameters = new ArrayList<>();
        for (ColorProfile cp : colorController.getActiveColorProfiles()) {
            parameters.add(strategy.getParameter(parameter, cp));
        }
        // check whether all colors are same
        if (parameters.isEmpty()) {
            // if no parameter is present
            return null;
        } else {
            boolean same = parameters.stream()
                    .distinct()
                    .limit(2)
                    .count() <= 1;
            if (!same) {
                // if difference is found, null is returned
                return null;
            }
            return parameters.get(0);
        }
    }

    protected void activateColorable(Colorable colorable) {
        if (SwingUtilities.isEventDispatchThread()) {
            presentElements.clear();
            // color profile is activated
            colorController.setActiveColorable(colorable);
            if (colorable != null) {
                // present element types for current coloring strategy are refreshed
                refreshPresentElements();
                refreshColorableName();
            }
        } else {
            SwingUtilities.invokeLater(() -> activateColorable(colorable));
        }
    }

    /**
     * Performs save of scheme and returns name of newly created color scheme or
     * null when save failed. This method checks for color scheme type, so it is
     * not possible to overwrite built-in scheme.
     *
     * @param strategy coloring strategy
     *
     * @return name of newly created color scheme
     */
    protected String saveCurrentScheme(ColoringStrategy strategy) {
        // check color profiles for ambigious colors
        if (anyCurrentColorAmbigious(strategy)) {
            JOptionPane.showMessageDialog(null,
                    "Cannot save color scheme with ambigious colors.",
                    "Coloring", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }

        ColorSaveDialog csd = new ColorSaveDialog(schemeManager.getColorSchemes(strategy));
        csd.setVisible(true);

        if (csd.getReturnStatus() == AbstractDialog.RET_OK) {
            // notify all currently active profiles that we have saved scheme changes
            for (ColorProfile profile : colorController.getActiveColorProfiles()) {
                profile.setSchemeChanged(false);
            }

            Colorable colorable = colorController.getActiveColorable();
            ColorProfile profile = colorController.getActiveColorProfiles().stream()
                    .findAny().get();

            Map<Integer, Color> colors = strategy.exportColors(colorable, profile);

            try {
                schemeManager.saveUserColorScheme(strategy, csd.getSchemeName(), colors);
                return csd.getSchemeName();
            } catch (UserColorSchemeException ex) {
                Dialogs.showMessageDialog(ex.getMessage(), JOptionPane.ERROR_MESSAGE);
            }
        }
        // error saving color scheme, probably system name
        return null;
    }

    /**
     * Performs save of current scheme and returns name of newly created color
     * scheme or null when save failed. This method checks for color scheme
     * type, so it is not possible to overwrite built-in scheme.
     *
     * @return name of newly created color scheme
     */
    protected String saveCurrentScheme() {
        return saveCurrentScheme(getCurrentColoringStrategy());
    }

    /**
     * Performs deletion of current scheme and returns true when it was
     * successful. When not, it shows error dialog and returns false. This
     * method checks for color scheme type, so it is not possible to overwrite
     * built-in scheme.
     *
     * @return
     */
    protected boolean deleteCurrentScheme() {
        try {
            final ColorScheme scheme = getCurrentColorScheme();
            int deleteReturnCode = JOptionPane.showConfirmDialog(WindowManager.getDefault().getMainWindow(),
                    "Do you really wish to delete color scheme \"" + scheme.getName() + "\"?",
                    "Delete color scheme",
                    JOptionPane.YES_NO_OPTION);

            if (deleteReturnCode == JOptionPane.YES_OPTION) {
                schemeManager.removeUserColorScheme(getCurrentColorScheme());
                return true;
            }
        } catch (UserColorSchemeException ex) {
            Dialogs.showMessageDialog(ex.getMessage(), JOptionPane.ERROR_MESSAGE);
        }
        return false;
    }

    protected void refreshColorableName() {
        WindowManager.getDefault().invokeWhenUIReady(() -> {
            ColorTopComponent ctc = (ColorTopComponent) WindowManager.getDefault().findTopComponent(ColorTopComponent.ID);
            ctc.refreshTitle(this);
        });
    }

}
