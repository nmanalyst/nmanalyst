package cz.caver.visualization.tunnel.molecollar.gui;

import com.caversoft.color.Color;
import cz.caver.visualization.gui.AbstractVisPlot;
import cz.caver.visualization.newAPI.properties.PropertyID;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.shapes.AbstractDataItemShape;
import cz.caver.visualization.shapes.ClosedCurveShape;
import cz.caver.visualization.tunnel.aam.data.TunnelLiningResidueDataset;
import cz.caver.visualization.tunnel.molecollar.MoleCollarDataItem;
import cz.caver.visualization.tunnel.molecollar.MoleCollarDataset;
import cz.caver.visualization.tunnel.molecollar.shapes.ResidueGroupShape;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.data.Range;
import org.jfree.ui.RectangleEdge;

/**
 * The class for plotting data in the form of MoleCollar visualization.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class MoleCollarPlot extends AbstractVisPlot<MoleCollarDataset> {

    /**
     * The scale for contours.
     *
     * AJ: It seems that this is static by accident as well as
     * MAX_RESIDUE_HEIGHT. Othewise, I think it is a bad design idea to make
     * things static unless really necessary or approriate (constants). The
     * static here assumes that there will be only one MoleCollarPlot instance
     * which will be drawn at a time. Nowadays, this seems to ok as all the
     * drawing is done on EDT. However, MoleCollarPlot is not a GUI component as
     * it is (only) a Plot and therefore there is no need to use EDT when
     * drawing it to image. It seems to me as a really micro-micro-optimization
     * which I would rather not do at cost of possible issues, or just
     * limitation of use, in the future.
     */
    private static double CONTOUR_SCALE = 1;
    /**
     * The maximum height of a property bar.
     */
    public static double MAX_RESIDUE_HEIGHT = 50;
    /**
     * The minimum height when the residues are still drawn.
     */
    private final static int MIN_RESIDUE_HEIGHT = 5;
    /**
     * The gap between properties on each level.
     */
    private static final int LEVEL_GAP = 10;
    /**
     * The width of rendered bars.
     */
    public static final int BARS_WIDTH = 20;
    /**
     * The width of the label layer;
     */
    private static final int LABEL_LAYER = 50;
    /**
     * The list of properties to display.
     */
    ArrayList<GenericProperty> properties = new ArrayList<>();
    /**
     * The property used for coloring the contours.
     */
    private GenericProperty contoursColoringProperty = PropertyController_OLD.getDefault().getProperty(PropertyID.AREA);
    /**
     * The flag determining whether to draw the property circles or not.
     */
    private boolean showCircles = false;

    /**
     * The optimized angle (in radians) for each residue computed across all
     * visible keyframes.
     */
    // private final Map<TunnelLiningResidueDataItem, AffineTransform> transformations = new HashMap<>();
    /**
     * The optimized shift for each residue position in order to prevent
     * overlaps.
     */
    //private final Map<TunnelLiningResidueDataItem, Float> positions = new HashMap<>();
    /**
     * Constructs a new plot for a specified dataset.
     *
     * @param dataset the dataset to be rendered; can be {@code null}
     */
    public MoleCollarPlot(MoleCollarDataset dataset) {
        super(dataset, true);
        setNoDataMessage("Compute some data using horizontal slider in Residue Graph visualization.");

        // properties to display
        properties.add(PropertyController_OLD.getDefault().getProperty(PropertyID.HYDROPHOBICITY));
        properties.add(PropertyController_OLD.getDefault().getProperty(PropertyID.CHARGE));
    }

    /**
     * Returns a scale which is used to draw contours (structure space - unit Å)
     * as a graphics (image space - unit px).
     *
     * @return contour scale
     */
    public double getContourScale() {
        return CONTOUR_SCALE;
    }

    /**
     * Sets a flag determining whether to show property circles.
     *
     * @param showCircles the new value of the flag
     */
    public void showCircles(boolean showCircles) {
        this.showCircles = showCircles;
        fireChangeEvent();
    }

    /**
     * Sets a new contour coloring property.
     *
     * @param coloringProperty the new coloring property
     */
    public void setContourColoringProperty(GenericProperty coloringProperty) {
        this.contoursColoringProperty = coloringProperty;
        fireChangeEvent();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void draw(Graphics2D g2d, Rectangle2D area) {
        int MARGIN = 5;
        int LEGEND_WIDTH = 60;
        int LEGEND_MARGIN = 10;
        double MAX_SIZE = Math.min(area.getWidth() - LEGEND_WIDTH * 2, area.getHeight());

        double CONTOUR_BARS_RATIO = 0.5;
        // Computes the contour scale to be 50% of the width/height normalized to the dataset max bounding diameter.
        CONTOUR_SCALE = (CONTOUR_BARS_RATIO * MAX_SIZE) / (dataset.getMaxExcircleRadius() * 2);
        // Computes the bar height in order to fit the rest of the space.
        MAX_RESIDUE_HEIGHT = ((((1f - CONTOUR_BARS_RATIO) * MAX_SIZE) / 2) - ((properties.size()) * LEVEL_GAP) - LABEL_LAYER) / properties.size();

        Rectangle2D contourArea = new Rectangle.Double(
                area.getX() + MARGIN + LEGEND_WIDTH,
                area.getY() + MARGIN,
                area.getWidth() - LEGEND_WIDTH * 2 - 2 * MARGIN,
                area.getHeight() - 2 * MARGIN);

        drawContours(g2d, contourArea);
        drawResidues(g2d, contourArea);

        // Renders contour legend.
        Rectangle2D legendArea = new Rectangle.Double(
                contourArea.getX() - LEGEND_WIDTH,
                contourArea.getY() + LEGEND_MARGIN,
                LEGEND_WIDTH,
                contourArea.getHeight() - LEGEND_MARGIN * 2);
        contoursColoringProperty.drawLegend(g2d, RectangleEdge.LEFT, legendArea, dataset);

        // Renders residue properties legends.
        if (dataset.getTunnelLiningResidueDataset().hasVisibleItems() && MAX_RESIDUE_HEIGHT > MIN_RESIDUE_HEIGHT) {
            double legendHeight = area.getHeight() / properties.size() - LEGEND_MARGIN * properties.size();
            int index = 0;
            for (GenericProperty property : properties) {
                Rectangle2D propertyLegendArea = new Rectangle.Double(
                        contourArea.getMaxX(),
                        contourArea.getY() + index * (legendHeight + LEGEND_MARGIN) + LEGEND_MARGIN,
                        LEGEND_WIDTH,
                        legendHeight);

                property.drawLegend(g2d, RectangleEdge.LEFT, propertyLegendArea, dataset.getTunnelLiningResidueDataset());
                index++;
            }
        }
    }

    /**
     * Draws contours into a given Graphics2D context inside a specified drawing
     * area.
     *
     * @param g2d the Graphics2D context in which to draw
     * @param area the area allocated for drawing
     */
    private void drawContours(Graphics2D g2d, Rectangle2D area) {
        //TODO
        float contourTransparency = 0;

        // Draws the property circles.
        if (showCircles && MAX_RESIDUE_HEIGHT > MIN_RESIDUE_HEIGHT) {
            AffineTransform transform = g2d.getTransform();
            g2d.translate(area.getCenterX(), area.getCenterY());

            // Property circles
            for (int i = 0; i <= properties.size(); i++) {
                double level = getLevelShift(i) * 2 - LEVEL_GAP;
                g2d.setPaint(Color.black);
                g2d.draw(new Ellipse2D.Double(-level / 2, -level / 2, level, level));
            }

            // Axes
            double scaledMaxRadius = dataset.getMaxExcircleRadius() * CONTOUR_SCALE;
            Rectangle2D axisArea = new Rectangle2D.Double(-scaledMaxRadius, -scaledMaxRadius, scaledMaxRadius, scaledMaxRadius);

            NumberAxis axis = new NumberAxis();
            axis.setRange(new Range(0.000001f, dataset.getMaxExcircleRadius())); // the small offset is there to avoid rendering 0.0

            // Up
            axis.draw(g2d, 0, axisArea, axisArea, RectangleEdge.RIGHT, null);
            // Left
            axis.setInverted(true);
            axis.draw(g2d, 0, axisArea, axisArea, RectangleEdge.TOP, null);
            // Right
            g2d.translate(axisArea.getWidth(), 0);
            axis.setInverted(false);
            axis.draw(g2d, 0, axisArea, axisArea, RectangleEdge.BOTTOM, null);
            // Bottom
            g2d.translate(-axisArea.getWidth(), axisArea.getHeight());
            axis.setInverted(true);
            axis.draw(g2d, 0, axisArea, axisArea, RectangleEdge.LEFT, null);

            g2d.setTransform(transform);

        }

        // Draws the contours.
        g2d.setStroke(new BasicStroke(0.025f + 0.075f * contourTransparency));
        for (MoleCollarDataItem dataItem : dataset.getDataItems()) {
            if (dataItem.isVisible()) {
                ClosedCurveShape contour = new ClosedCurveShape(dataItem, dataItem.getColor(contoursColoringProperty, dataset).toColor(), dataItem.getPoints(), CONTOUR_SCALE, false);
                contour.translate(area.getCenterX(), area.getCenterY());
                //contour.scale(CONTOUR_SCALE, CONTOUR_SCALE);
                contour.draw(g2d);
                registerDataItemShape(contour);
            }
        }
    }

    /**
     * Draws residues and respective properties into a given Graphics2D context
     * inside a specified drawing area.
     *
     * @param g2d the Graphics2D context in which to draw
     * @param area the area allocated for drawing
     */
    private void drawResidues(Graphics2D g2d, Rectangle2D area) {
        List<ResidueGroupShape> groups = computeAverageResidueAngle(dataset.getTunnelLiningResidueDataset());
        groups = solveOverlaps(groups, g2d, area);

        for (ResidueGroupShape group : groups) {
            int propertyIndex = 0;
            for (GenericProperty property : properties) {
                List<AbstractDataItemShape> shapes = group.drawAtPropertyLevel(
                        g2d,
                        area,
                        property,
                        dataset.getMaxExcircleRadius() * CONTOUR_SCALE,
                        getLevelShift(propertyIndex),
                        propertyIndex == 0,
                        dataset);
                propertyIndex++;

                registerDataItemShapes(shapes);
            }
        }
    }

    /**
     * Solves overlaps between a given set of residue groups and returns a set
     * of merged groups without any overlaps.
     *
     * @return the merged groups
     */
    private List<ResidueGroupShape> solveOverlaps(List<ResidueGroupShape> groups, Graphics2D g2d, Rectangle2D area) {
        List<ResidueGroupShape> result = new ArrayList<>();
        List<ResidueGroupShape> toSolve = new ArrayList<>();
        Set<ResidueGroupShape> intersections = new HashSet<>();
        toSolve.addAll(groups);

        while (!toSolve.isEmpty()) {
            ResidueGroupShape pivot = toSolve.iterator().next();
            toSolve.remove(pivot);

            // indetifies all intersections
            intersections.clear();
            for (ResidueGroupShape group : toSolve) {
                if (pivot.intersects(group, getLevelShift(0), g2d, area)) {
                    intersections.add(group);
                }
            }

            ResidueGroupShape toMerge = null;
            double minDiff = Double.MAX_VALUE;
            for (ResidueGroupShape group : intersections) {
                double diff = Math.abs(pivot.getAngle() - group.getAngle()) % (2 * Math.PI);
                if (diff < minDiff) {
                    minDiff = diff;
                    toMerge = group;
                }
            }

            if (toMerge != null) {
                toSolve.remove(toMerge);
                result.remove(pivot);

                pivot.merge(toMerge);
                toSolve.add(pivot);
                toSolve.addAll(result);
                result.clear();

            } else {
                result.add(pivot);
            }
        }
        return result;
    }

    /**
     * Returns a distance from center of the visualization for a specified
     * property level.
     *
     * @param level the property level
     * @return the starting distance from center
     */
    private double getLevelShift(int level) {
        double result = dataset.getMaxExcircleRadius() * CONTOUR_SCALE + LABEL_LAYER;
        for (int i = level; i > 0; i--) {
            result += MAX_RESIDUE_HEIGHT + LEVEL_GAP;
        }
        return result;
    }

    /**
     * Computes average residue angles over time for residue from a given
     * dataset.
     *
     * @param residuesDataset the residue dataset
     */
    private List<ResidueGroupShape> computeAverageResidueAngle(TunnelLiningResidueDataset residuesDataset) {

        final List<ResidueGroupShape> groups = new ArrayList<>();
        // simple average algorithm - should be replaced in future by working optimization
        residuesDataset.getDataItems().forEach((residue) -> {
            double average = 0;
            for (double angle : residue.getAngles().values()) {
                average += angle;
            }
            average /= residue.getAngles().size();
            groups.add(new ResidueGroupShape(residue, average));
        });
        return groups;
    }

    /**
     * Draw the plot and returns the result as a buffered image.
     *
     * @return the buffered image
     */
    public BufferedImage paintImage() {
        // Sets the resolutions to 1000x1000;
        Rectangle2D area = new Rectangle2D.Double(0, 0, 800, 800);

        BufferedImage image = new BufferedImage((int) area.getWidth(), (int) area.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = image.createGraphics();

        AffineTransform at = g2d.getTransform();
        Composite c = g2d.getComposite();
        Stroke s = g2d.getStroke();

        g2d.setColor(java.awt.Color.yellow);
        g2d.fillRect(0, 0, (int) area.getWidth(), (int) area.getHeight());
        g2d.setColor(java.awt.Color.red);
        g2d.fillRect(0, 0, 500, 500);
        g2d.setColor(java.awt.Color.black);
        g2d.fillRect(0, 0, 250, 250);

        draw(g2d, area);

        g2d.setTransform(at);
        g2d.setStroke(s);

        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.CLEAR));
        g2d.fillRect(0, 0, image.getWidth(), image.getHeight());
        g2d.setComposite(c);

        draw(g2d, area);

        g2d.dispose();

        return image;
    }

}
/*Set<TunnelLiningResidueDataItem> residuesToProcess = new HashSet<>();
        residuesToProcess.addAll(residuesDataset.getDataItems());

        // Computes and handles overlaps.
        Set<ResidueGroupShape> toSolve = new HashSet<>();
        residuesDataset.getDataItems().forEach(
                residue -> {
                    ResidueGroupShape group = new ResidueGroupShape(residue);
                    toSolve.add(group);
                });

        while (!toSolve.isEmpty()) {
            ResidueGroupShape group = toSolve.iterator().next();
            toSolve.remove(group); // simulates stack

            Rectangle2D referenceShape = new Rectangle2D.Double(-(BARS_WIDTH / 2), -MAX_RESIDUE_HEIGHT, BARS_WIDTH, MAX_RESIDUE_HEIGHT);

            for (TunnelLiningResidueDataItem r2 : residuesDataset.getDataItems()) {
                Rectangle2D shape = new Rectangle2D.Double(-(BARS_WIDTH / 2), -MAX_RESIDUE_HEIGHT, BARS_WIDTH, MAX_RESIDUE_HEIGHT);
                if (referenceShape.intersects(shape)) {
                    break;
                }
            }

            positions.put(residue, 0.f);
            angles.put(residue, angles.get(residue));
        }
    }*/
// OLD SOLUTION
/* float ANGLE_LIMIT = 0.3f; //~ 17.2°
        for (TunnelLiningResidueDataItem r1 : residuesDataset.getDataItems()) {
            Set<TunnelLiningResidueDataItem> toMerge = new HashSet<>();
            for (TunnelLiningResidueDataItem r2 : residuesDataset.getDataItems()) {
                if (Math.abs(angles.get(r1) - angles.get(r2)) < ANGLE_LIMIT) {
                    toMerge.add(r2);
                }
            }

            if (toMerge.size() == 1) {
                positions.put(toMerge.iterator().next(), 0f);
            } else {
                // Computes average angle
                float averageAngle = 0;
                for (TunnelLiningResidueDataItem residue : toMerge) {
                    averageAngle += angles.get(residue);
                }
                averageAngle /= toMerge.size();

                int center = toMerge.size() / 2;

                int i = 0;
                for (TunnelLiningResidueDataItem residue : toMerge) {
                    float shift = Math.abs(center - i) * (BARS_WIDTH + 7);
                    if (center > i) {
                        shift *= -1;
                    }
                    if (toMerge.size() % 2 == 0) {
                        shift += (BARS_WIDTH + 7.f) / 2.f;
                    }

                    positions.put(residue, shift);
                    angles.put(residue, averageAngle);
                    i++;
                }
            }
        }*/
