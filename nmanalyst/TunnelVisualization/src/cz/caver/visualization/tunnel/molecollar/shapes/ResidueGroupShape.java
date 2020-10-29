package cz.caver.visualization.tunnel.molecollar.shapes;

import com.caversoft.color.Color;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.shapes.AbstractDataItemShape;
import cz.caver.visualization.shapes.RectangularDataItemShape;
import cz.caver.visualization.tunnel.aam.data.TunnelLiningResidueDataItem;
import cz.caver.visualization.tunnel.molecollar.MoleCollarDataset;
import static cz.caver.visualization.tunnel.molecollar.gui.MoleCollarPlot.BARS_WIDTH;
import static cz.caver.visualization.tunnel.molecollar.gui.MoleCollarPlot.MAX_RESIDUE_HEIGHT;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jfree.chart.axis.Axis;

/**
 * The wrapper class that handles a grouping of individual MoleCollar residues.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ResidueGroupShape {

    /**
     * The whole group angle in radians.
     */
    private double angle;
    /**
     * The list of residues in this shape group with their respective
     * translations.
     */
    private final Map<TunnelLiningResidueDataItem, Double> residues = new HashMap<>();

    /**
     * Constructs a residue group for a single residue.
     *
     * @param residue the residue
     * @param angle the initial angle
     */
    public ResidueGroupShape(TunnelLiningResidueDataItem residue, double angle) {
        residues.put(residue, 0.0);

        // + PI ensures a correct trnaslation from molecule space to 2D space - controller assumes y = (0,1), while Java2D has y = (0,-1)
        this.angle = angle + Math.PI;
        while (this.angle > 2 * Math.PI) {
            this.angle -= 2 * Math.PI;
        }
    }

    /**
     * Merges a given residue groups into this one.
     *
     * @param other the other residue group
     */
    public void merge(ResidueGroupShape other) {
        residues.putAll(other.residues);
        angle = (angle + other.angle) / 2f; // TODO optmize this over the individual residues set
        updatePositions();
    }

    /**
     * Updates the translation for all residues in this group.
     */
    private void updatePositions() {
        int center = residues.size() / 2;

        int i = 0;
        for (TunnelLiningResidueDataItem residue : residues.keySet()) {
            double shift = Math.abs(center - i);
            if (center > i) {
                shift *= -1;
            }
            if (residues.size() % 2 == 0) {
                shift += 0.5f;
            }
            residues.put(residue, shift);
            i++;
        }
    }

    /**
     * Returns an angle of this group.
     *
     * @return the angle
     */
    public double getAngle() {
        return angle;
    }

    /**
     * Tests whether this group overlaps another one.
     *
     * @param other the other group
     * @param firstResidueLevel the first residue level (used to determine the
     * overlaps on the lowest distance)
     *
     * @return {@code true} if the areas overlaps; {@code false} otherwise
     */
    public boolean intersects(ResidueGroupShape other, double firstResidueLevel, Graphics2D g2d, Rectangle2D area) {

        for (TunnelLiningResidueDataItem residue : residues.keySet()) {
            RectangularDataItemShape residueShape = getOutlineShape(residue, firstResidueLevel);
            residueShape.setTransform(getTransformation(residue, firstResidueLevel, area));
            Area residueArea = new Area(residueShape.getArea());

            for (TunnelLiningResidueDataItem otherResidue : other.residues.keySet()) {

                if (!residue.equals(otherResidue)) {
                    RectangularDataItemShape otherResidueShape = getOutlineShape(residue, firstResidueLevel);
                    otherResidueShape.setTransform(other.getTransformation(otherResidue, firstResidueLevel, area));
                    Area otherResidueArea = new Area(otherResidueShape.getArea());

                    otherResidueArea.intersect(residueArea);
                    if (!otherResidueArea.isEmpty()) {
                        //g2d.fill(otherResidueArea);
                        return true;
                    }
                }
            }
        }

        return false;
    }

    /**
     * Renders this residue group into a specified {@code Graphics2D} context.
     *
     * @param g2d the context in which the shape should be rendered
     * @return the list of items to register
     */
    public List<AbstractDataItemShape> drawAtPropertyLevel(Graphics2D g2d, Rectangle2D area, GenericProperty property, double textLevel, double residueLevel, boolean drawLabels, MoleCollarDataset dataset) {
        List<AbstractDataItemShape> shapes = new ArrayList<>();
        for (TunnelLiningResidueDataItem residue : residues.keySet()) {
            // Draw the residue name.
            // TODO: move the text to the shape as well so user can click at it.

            if (drawLabels) {
                g2d.setFont(Axis.DEFAULT_AXIS_LABEL_FONT); // Font hast to be set here so we can obtain correct metrics
                int MAKE_IT_LOOK_GOOD_SHIFT = 10; // Because it looks good like that (solves overlaps with axes).
                String string = residue.getName();
                double text_x, text_y;
                double text_angle;
                if (angle < Math.PI) {
                    text_x = 5; // TODO residue.getShift()
                    text_y = g2d.getFontMetrics().stringWidth(string) + MAKE_IT_LOOK_GOOD_SHIFT;
                    text_angle = -Math.PI / 2;
                } else {
                    text_x = -5;
                    text_y = MAKE_IT_LOOK_GOOD_SHIFT;
                    text_angle = Math.PI / 2;
                }

                AffineTransform textTransformation = getTransformation(residue, textLevel, area);
                AffineTransform storedTransform = g2d.getTransform();

                g2d.setTransform(textTransformation);
                g2d.translate(text_x, text_y);
                g2d.rotate(text_angle);
                g2d.setColor(java.awt.Color.black);
                g2d.drawString(string, 0, 0); // 5 for offset
                g2d.setTransform(storedTransform);
            }

            // Draw the shapes
            AffineTransform transformation = getTransformation(residue, residueLevel, area);
            double scaled = MAX_RESIDUE_HEIGHT * Math.min(1, residue.getAngles().size() / (double) dataset.size());

            RectangularDataItemShape outlineShape = getOutlineShape(residue, residueLevel);
            outlineShape.setRenderingStyle(false, true);
            outlineShape.setTransform(transformation);
            outlineShape.draw(g2d);

            Rectangle2D fill = new Rectangle2D.Double(-(BARS_WIDTH / 2), 0, BARS_WIDTH, scaled);
            java.awt.Color color = residue.getColor(property, dataset.getTunnelLiningResidueDataset()).toColor();
            RectangularDataItemShape fillShape = new RectangularDataItemShape(residue, fill, color, false);
            fillShape.setTransform(transformation);
            fillShape.draw(g2d);
            // We add only outline, as it is enough for interactions.
            shapes.add(outlineShape);
        }
        return shapes;
    }

    /**
     * Computes a transformation for the residue data item shape.
     *
     * @param residue the residue data item
     * @param area the plot area; can be {@code null} - if {@code null} the
     * shift to center of the visualization is omitted.
     *
     * @return the transformation
     */
    protected AffineTransform getTransformation(TunnelLiningResidueDataItem residue, double residueLevel, Rectangle2D area) {
        AffineTransform transformation = new AffineTransform();
        transformation.setToIdentity();

        if (area != null) {
            transformation.translate(area.getCenterX(), area.getCenterY());
        }

        transformation.rotate(angle);
        transformation.rotate(-residues.get(residue) * 0.15); // the translation inside a group
        transformation.translate(0, residueLevel);
        return transformation;
    }

    /**
     * Computes an outline shape for the residue data item.
     *
     * @param residue the residue data item
     * @param residueLevel the property level, i.e., the circle radius
     *
     * @return the data item shape
     */
    private RectangularDataItemShape getOutlineShape(TunnelLiningResidueDataItem residue, double residueLevel) {
        return new RectangularDataItemShape(
                residue,
                new Rectangle2D.Double(-(BARS_WIDTH / 2), /*-MAX_RESIDUE_HEIGHT*/ 0, BARS_WIDTH, MAX_RESIDUE_HEIGHT),
                Color.black, true
        );
    }
}
