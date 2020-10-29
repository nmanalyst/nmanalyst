package cz.caver.controller.settings;

/**
 * Interface representing a component which is able to listen and react to the
 * application's settings changes.
 */
public interface SettingsListener {

    /**
     * Implements reaction on the visualisation window's background color
     * change.
     *
     * @param e event
     */
    public void settingsChanged(SettingsEvent e);
    
    /**
     * Implements reaction on colors change.
     */
    //void colorsChanged();
}
