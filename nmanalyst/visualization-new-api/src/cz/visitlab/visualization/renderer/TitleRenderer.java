package cz.visitlab.visualization.renderer;

import com.caversoft.color.Color;
import cz.visitlab.visualization.gui.Cursor;
import cz.visitlab.visualization.gui.RenderArea;
import cz.visitlab.visualization.gui.RenderState;
import java.awt.Font;
import java.awt.Graphics2D;
import lombok.NonNull;
import org.jfree.text.TextUtilities;
import org.jfree.ui.TextAnchor;

/**
 * The renderer responsible for painting the visualization background.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class TitleRenderer extends AbstractRenderer {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The default font for the tick labels.
     */
    public static final Font DEFAULT_TITLE_LABEL_FONT = new Font("SansSerif", Font.PLAIN, 15);
    /**
     * The title to render.
     */
    protected String title = "Chart Title";

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link BackgroundRenderer} with a default name.
     */
    public TitleRenderer() {
        super("Title Renderer");

        color.set(Color.BLACK);
        color.setName("Title Color");
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Sets a new title that will be rendered using this renderer.
     *
     * @param title the title to render
     */
    public void setTitle(String title) {
        this.title = title;
    }

//==============================================================================
// AbstractRenderer / IRenderer / ICanvasPainter
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public void paint(@NonNull Graphics2D g2d, @NonNull RenderArea area, @NonNull RenderState state, @NonNull Cursor cursor) {
        g2d.setFont(DEFAULT_TITLE_LABEL_FONT);
        g2d.setColor(color.get().toColor());

        TextAnchor anchor = TextAnchor.CENTER;
        double angle = 0;
        int labelX = area.getCenterXInt();
        int labelY = area.getCenterYInt();

        TextUtilities.drawRotatedString(title, g2d, labelX, labelY, anchor, angle, anchor);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RenderArea getMinimumRequiredArea(@NonNull Graphics2D g2d, @NonNull RenderState state) {
        RenderArea area = super.getMinimumRequiredArea(g2d, state);
        area.ensureAtLeast(20, g2d.getFontMetrics(DEFAULT_TITLE_LABEL_FONT).getHeight() + 10 /* offset from both sides*/);
        return area;
    }
}
