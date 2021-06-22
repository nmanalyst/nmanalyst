package com.caversoft.graph.gui;

import javax.swing.JSplitPane;

/**
 * Collapsable split pane for tunnel graph purposes.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class GraphSplitPane extends JSplitPane {

    private final int COLLAPSED_DIVIDER_LOCATION = 30;
    /**
     * Last opened divider location.
     */
    private int lastOpenedDividerLocation;

    public GraphSplitPane() {
        super();
        lastOpenedDividerLocation = this.getDividerLocation();
    }

    public void open() {
        setDividerLocation(lastOpenedDividerLocation);
        updateUI();
    }

    public void collapse() {
        lastOpenedDividerLocation = getDividerLocation();
        setDividerLocation(COLLAPSED_DIVIDER_LOCATION);
        updateUI();
    }

    public boolean isOpened() {
        return getDividerLocation() > COLLAPSED_DIVIDER_LOCATION;
    }
}
