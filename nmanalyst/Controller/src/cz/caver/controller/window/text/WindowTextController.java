/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.controller.window.text;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.openide.util.lookup.ServiceProvider;

/**
 *
 * @author Ondrej Strnad
 */
@ServiceProvider(service = WindowTextController.class)
public class WindowTextController {

    private Map<String, WindowTextObject> textObjects = new HashMap<>();
    private Map<WindowTextObject, Date> lastUpdates = new HashMap<>();

    public void addTextObject(String name, String text, int x, int y) {
        this.addTextObject(name, text, x, y, 0);
    }

    /**
     * 
     * @param name
     * @param text
     * @param x
     * @param y
     * @param visibilityDuration 0 - visible, x - visible for given time in seconds
     */
    public void addTextObject(String name, String text, int x, int y, int visibilityDuration) {
        WindowTextObject obj;

        if (this.textObjects.containsKey(name)) {
            obj = this.textObjects.get(name);
        } else {
            obj = new WindowTextObject(name);
            obj.setVisisbilityDuration(visibilityDuration);
            textObjects.put(name, obj);
        }

        obj.setText(text);
        obj.setPosition(x, y);
    }

    public void updateTextObject(String name, String text) {
        WindowTextObject obj = this.textObjects.get(name);

        if (obj != null) {
            if (obj.getVisibilityDuration() > 0) {
                lastUpdates.put(obj, new Date());
            }

            obj.setText(text);
        }
    }

    public WindowTextObject getTextObject(String name) {
        return this.textObjects.get(name);
    }

    /**
     * Gets only objects which were updated within last 'visibilityDuration'
     * seconds.
     *
     * @return
     */
    public Collection<WindowTextObject> getVisibleTextObjects() {
        List<WindowTextObject> objects = new ArrayList<>();

        Calendar cal = Calendar.getInstance();
        for (WindowTextObject obj : this.textObjects.values()) {
            if (obj.getVisibilityDuration() > 0 && this.lastUpdates.containsKey(obj)) {
                Date lud = this.lastUpdates.get(obj);

                cal.setTime(new Date());
                cal.add(Calendar.SECOND, -obj.getVisibilityDuration());

                // object was updated within last 'visibilityDuration' seconds
                if (lud.after(cal.getTime())) {
                    objects.add(obj);
                }
            } else {
                objects.add(obj);
            }
        }

        return objects;
    }

    public Collection<WindowTextObject> getTextObjects() {
        return this.textObjects.values();
    }

    public void removeTextObject(String name) {
        if (this.textObjects.containsKey(name)) {
            this.textObjects.remove(name);
        }
    }
}
