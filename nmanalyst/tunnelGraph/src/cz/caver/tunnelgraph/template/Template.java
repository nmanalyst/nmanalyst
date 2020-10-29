package cz.caver.tunnelgraph.template;

import com.caversoft.color.Color;
import java.awt.Font;
import java.util.HashSet;
import java.util.Set;
import org.jfree.chart.plot.PlotOrientation;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 * @date $Id$
 */
public class Template {

    private transient Set<TemplateListener> listeners;
    private String name;
    private Font axisFont = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
    private Color axisColor = Color.BLACK;
    private boolean showTickLabels = true;
    private Font tickLabelsFont = new Font(Font.SANS_SERIF, Font.PLAIN, 10);
    private boolean showTickMarks = true;
    private int outlineStroke = 0;
    private Color outlineColor = Color.GRAY;
    private Color backgroundColor = Color.WHITE;
    private PlotOrientation orientation = PlotOrientation.VERTICAL;
    private boolean showLegend = false;
    private boolean showTitle = false;
    private Font titleFont = new Font(Font.SANS_SERIF, Font.BOLD, 10);
    private Color titleColor = Color.BLACK;

    private Template() {
        // no-arg constructor, deserialization
    }
    
    public Template(String name) {
        if (name == null || name.equals("")) {
            throw new IllegalArgumentException("Name cannot be null or empty.");
        }

        this.name = name;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name == null || name.equals("")) {
            throw new IllegalArgumentException("Name cannot be null or empty.");
        }

        if (!this.name.equals(name)) {
            this.name = name;
            fireTemplateChanged();
        }
    }

    public Color getAxisColor() {
        return axisColor;
    }

    public void setAxisColor(Color axisColor) {
        if (axisColor == null) {
            throw new IllegalArgumentException("Color cannot be null.");
        }

        if (!this.axisColor.equals(axisColor)) {
            this.axisColor = axisColor;
            fireTemplateChanged();
        }
    }

    public Font getAxisFont() {
        return axisFont;
    }

    public void setAxisFont(Font axisFont) {
        if (axisFont == null) {
            throw new IllegalArgumentException("Font cannot be null.");
        }

        if (!this.axisFont.equals(axisFont)) {
            this.axisFont = axisFont;
            fireTemplateChanged();
        }
    }

    public Color getBackgroundColor() {
        return backgroundColor;
    }

    public void setBackgroundColor(Color backgroundColor) {
        if (backgroundColor == null) {
            throw new IllegalArgumentException("Color cannot be null.");
        }

        if (!this.backgroundColor.equals(backgroundColor)) {
            this.backgroundColor = backgroundColor;
            fireTemplateChanged();
        }
    }

    public PlotOrientation getOrientation() {
        return orientation;
    }

    public void setOrientation(PlotOrientation orientation) {
        if (orientation == null) {
            throw new IllegalArgumentException("Orientation cannot be null.");
        }

        if (!this.orientation.equals(orientation)) {
            this.orientation = orientation;
            fireTemplateChanged();
        }
    }

    public Color getOutlineColor() {
        return outlineColor;
    }

    public void setOutlineColor(Color outlineColor) {
        if (outlineColor == null) {
            throw new IllegalArgumentException("Color cannot be null.");
        }

        if (!this.outlineColor.equals(outlineColor)) {
            this.outlineColor = outlineColor;
            fireTemplateChanged();
        }
    }

    public int getOutlineStroke() {
        return outlineStroke;
    }

    public void setOutlineStroke(int outlineStroke) {
        if (this.outlineStroke != outlineStroke) {
            this.outlineStroke = outlineStroke;
            fireTemplateChanged();
        }
    }

    public boolean isShowLegend() {
        return showLegend;
    }

    public void setShowLegend(boolean showLegend) {
        if (this.showLegend != showLegend) {
            this.showLegend = showLegend;
            fireTemplateChanged();
        }
    }

    public boolean isShowTickLabels() {
        return showTickLabels;
    }

    public void setShowTickLabels(boolean showTickLabels) {
        if (this.showTickLabels != showTickLabels) {
            this.showTickLabels = showTickLabels;
            fireTemplateChanged();
        }
    }

    public boolean isShowTickMarks() {
        return showTickMarks;
    }

    public void setShowTickMarks(boolean showTickMarks) {
        if (this.showTickMarks != showTickMarks) {
            this.showTickMarks = showTickMarks;
            fireTemplateChanged();
        }
    }

    public boolean isShowTitle() {
        return showTitle;
    }

    public void setShowTitle(boolean showTitle) {
        if (this.showTitle != showTitle) {
            this.showTitle = showTitle;
            fireTemplateChanged();
        }
    }

    public Font getTickLabelsFont() {
        return tickLabelsFont;
    }

    public void setTickLabelsFont(Font tickLabelsFont) {
        if (tickLabelsFont == null) {
            throw new IllegalArgumentException("Font cannot be null.");
        }


        if (!this.tickLabelsFont.equals(tickLabelsFont)) {
            this.tickLabelsFont = tickLabelsFont;
            fireTemplateChanged();
        }
    }

    public Color getTitleColor() {
        return titleColor;
    }

    public void setTitleColor(Color titleColor) {
        if (titleColor == null) {
            throw new IllegalArgumentException("Color cannot be null.");
        }

        if (!this.titleColor.equals(titleColor)) {
            this.titleColor = titleColor;
            fireTemplateChanged();
        }
    }

    public Font getTitleFont() {
        return titleFont;
    }

    public void setTitleFont(Font titleFont) {
        if (titleFont == null) {
            throw new IllegalArgumentException("Font cannot be null.");
        }

        if (!this.titleFont.equals(titleFont)) {
            this.titleFont = titleFont;
            fireTemplateChanged();
        }
    }

    //clone without listeners
    public Template clone(String name) {
        if (name == null || name.equals("")) {
            throw new IllegalArgumentException("Name cannot be null or empty.");
        }

        Template clone = new Template(name);
        setTemplate(clone, this);

        return clone;
    }

    public void restoreSettings(Template templatePattern) {
        setTemplate(this, templatePattern);
    }

    private void setTemplate(Template templateToBeSet, Template templatePattern) {
        templateToBeSet.setAxisFont(templatePattern.axisFont);
        templateToBeSet.setAxisColor(templatePattern.axisColor);
        templateToBeSet.setShowTickLabels(templatePattern.showTickLabels);
        templateToBeSet.setTickLabelsFont(templatePattern.tickLabelsFont);
        templateToBeSet.setShowTickMarks(templatePattern.showTickMarks);

        templateToBeSet.setOutlineStroke(templatePattern.outlineStroke);
        templateToBeSet.setOutlineColor(templatePattern.outlineColor);
        templateToBeSet.setBackgroundColor(templatePattern.backgroundColor);
        templateToBeSet.setOrientation(templatePattern.orientation);

        templateToBeSet.setShowLegend(templatePattern.showLegend);
        templateToBeSet.setShowTitle(templatePattern.showTitle);
        templateToBeSet.setTitleFont(templatePattern.titleFont);
        templateToBeSet.setTitleColor(templatePattern.titleColor);
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }

        if (!(obj instanceof Template)) {
            return false;
        }

        Template templateToCompare = (Template) obj;

        return name.equals(templateToCompare.name);
    }

    @Override
    public int hashCode() {
        return name.hashCode();
    }

    @Override
    public String toString() {
        return name;
    }

    public void addListener(TemplateListener listener) {
        if (listener == null) {
            throw new IllegalArgumentException("Listener cannot be null.");
        }

        if (listeners == null) {
            listeners = new HashSet<>();
        }

        if (!listeners.add(listener)) {
            throw new IllegalArgumentException("Lister cannot be added. STemplate already contains given listener.");
        }
    }

    public void removeListener(TemplateListener listener) {
        if (listener == null) {
            throw new IllegalArgumentException("Listener cannot be null.");
        }

        if (!listeners.remove(listener)) {
            throw new IllegalArgumentException("Lister cannot be removed. Template does't contain given listener.");
        }
    }

    private void fireTemplateChanged() {
        TemplateEvent evt = new TemplateEvent(this);

        if (listeners != null) {
            for (TemplateListener listener : listeners) {
                listener.templateChanged(evt);
            }
        }
    }
    
}
