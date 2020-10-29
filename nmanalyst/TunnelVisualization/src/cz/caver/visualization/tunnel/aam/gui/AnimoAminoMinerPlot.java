package cz.caver.visualization.tunnel.aam.gui;

import com.caversoft.color.Color;
import com.caversoft.core.math.Interpolation;
import cz.caver.visualization.newAPI.DefaultColors;
import cz.caver.visualization.gui.AbstractVisPlot;
import cz.caver.visualization.shapes.PolygonalChainShape;
import cz.caver.visualization.shapes.RectangularDataItemShape;
import cz.caver.visualization.tunnel.aam.AnimoAminoMinerController;
import cz.caver.visualization.tunnel.aam.data.AnimoAminoMinerDataItem;
import cz.caver.visualization.tunnel.aam.data.AnimoAminoMinerDataset;
import cz.caver.visualization.tunnel.aam.data.TunnelLiningResidueDataItem;
import cz.caver.visualization.tunnel.aam.data.TunnelLiningResidueDataset;
import cz.caver.visualization.tunnel.properties.AAMPropertyID;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.Rectangle;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.vecmath.Vector2f;
import org.jfree.chart.axis.AxisSpace;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.plot.Pannable;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.plot.PlotRenderingInfo;
import org.jfree.chart.plot.Zoomable;
import org.jfree.data.Range;
import org.jfree.ui.RectangleEdge;
import cz.caver.visualization.properties.CategoricalProperty_OLD;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.newAPI.properties.PropertyID;

/**
 * The class for plotting data in the form of AnimoAminoMiner visualization.
 * <p>
 * TODO use nested plots?
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AnimoAminoMinerPlot extends AbstractVisPlot<AnimoAminoMinerDataset> implements Zoomable, Pannable {

    /**
     * The default font for residue names.
     */
    private static final Font FONT_RESIDUE_NAMES = new Font("Arial", Font.BOLD, 11);
    /**
     * The property used for coloring the graph.
     */
    private GenericProperty graphColoringProperty = PropertyController_OLD.getDefault().getProperty(AAMPropertyID.RESIDUE_INFLUENCE);
    /**
     * The property used for coloring residues.
     */
    private GenericProperty residuesColoringProperty = PropertyController_OLD.getDefault().getProperty(PropertyID.HYDROPHOBICITY);
    /**
     * The flag determining whether or not the coarse residue shape should be
     * used.
     */
    private boolean useCoarseShape = true;
    /**
     * The domain axis.
     */
    private final NumberAxis domainAxis = new NumberAxis();
    /**
     * The range axis.
     */
    private final NumberAxis rangeAxis = new NumberAxis();
    /**
     * The orientation of domain axis.
     */
    private final RectangleEdge domainAxisOrientation = RectangleEdge.BOTTOM;
    /**
     * The orientation of range axis.
     */
    private final RectangleEdge rangeAxisOrientation = RectangleEdge.LEFT;
    /**
     * The area within which the tunnel profile plot is being drawn.
     */
    private final Rectangle2D tunnelProfileArea = new Rectangle2D.Double();
    /**
     * The area within which the residue plot is being drawn.
     */
    private final Rectangle2D residuesPlotArea = new Rectangle2D.Double();
    /**
     * The area within which all the cursors are being drawn.
     */
    private final Rectangle2D cursorsPlotArea = new Rectangle2D.Double();
    /**
     * The precomputed graph shapes.
     */
    private final Map<AnimoAminoMinerDataItem, PolygonalChainShape> graphShapes = new HashMap<>();
    /**
     * The ghost cursor GUI.
     */
    private final GraphCursor ghostCursor = new GraphCursor(0);
    /**
     * The lookup table for residue vertical position for rendering ghost
     * cursor.
     */
    private final Map<TunnelLiningResidueDataItem, Double> residuePositions = new HashMap<>();
    /**
     * The height of a single keyframe shape.
     */
    private double singleKeyframeHeight;
    /**
     * The heights of a single residue shape.
     */
    private double singleResidueHeight;
    /**
     * The residue panning offset.
     */
    private double residuePanningOffset = 0;
    /**
     * The precomputed number of bins for coarse shape.
     */
    private int binCount = 100;

    /**
     * Constructs a new AnimoAminoMiner plot for a specified dataset.
     * <p>
     * In registers this plot as a listener to the tunnel lining residue dataset
     * obtained from the dataset.
     *
     * @param dataset the dataset to be rendered; can be {@code null}
     */
    public AnimoAminoMinerPlot(AnimoAminoMinerDataset dataset) {
        super(dataset);

        // Uses "active" to set color for ghost cursor UI element.
        ghostCursor.setActive(true);
    }

    /**
     * {@inheritDoc }
     * <p>
     * In addition it registers this plot as a listener to the tunnel lining
     * residue dataset.
     */
    @Override
    public void setDataset(AnimoAminoMinerDataset dataset) {
        if (this.dataset != null) {
            this.dataset.getTunnelLiningResidueDataset().removeChangeListener(this);
        }
        super.setDataset(dataset);
        if (graphShapes != null) {
            // can be called in constructor
            graphShapes.clear();
        }
        if (dataset != null) {
            dataset.getTunnelLiningResidueDataset().addChangeListener(this);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void draw(Graphics2D g2d, Rectangle2D area) {
        // Sets axes.
        QuantitativeProperty_OLD<IDataItem_OLD> tunnelLengthProperty = (QuantitativeProperty_OLD) PropertyController_OLD.getDefault().getProperty(AAMPropertyID.TUNNEL_LENGTH);
        domainAxis.setRange(0, dataset.getPropertyValuesRange(PropertyController_OLD.getDefault().getIdentifier(tunnelLengthProperty), true).getUpperBound());
        QuantitativeProperty_OLD<IDataItem_OLD> maxRadiusProperty = (QuantitativeProperty_OLD) PropertyController_OLD.getDefault().getProperty(AAMPropertyID.TUNNEL_MAXRADIUS);
        rangeAxis.setRange(0, dataset.getPropertyValuesRange(PropertyController_OLD.getDefault().getIdentifier(maxRadiusProperty), true).getUpperBound());

        // Set a formater for axes - maximum of one fraction digit is allowed.
        DecimalFormat formater = new DecimalFormat();
        formater.setMaximumFractionDigits(1);
        formater.setMinimumFractionDigits(1);
        rangeAxis.setNumberFormatOverride(formater);
        domainAxis.setNumberFormatOverride(formater);

        // Margins
        int LEFT_MARGIN = 25; // this margin helps with space for residue labels
        int RIGHT_MARGIN = 5;
        int BOTTOM_MARGIN = 5;
        int LEGEND_MARGIN = 10;

        // Computes the legend space.
        float LEGEND_WIDTH;
        if (graphColoringProperty instanceof CategoricalProperty_OLD || residuesColoringProperty instanceof CategoricalProperty_OLD) {
            LEGEND_WIDTH = 100;
        } else {
            LEGEND_WIDTH = 65;
        }

        // Computes tunnel profile plot area
        Rectangle2D newTunnelProfileArea = integerise(new Rectangle2D.Double(
                area.getX() + LEFT_MARGIN,
                area.getY(),
                area.getWidth() - LEFT_MARGIN - RIGHT_MARGIN - LEGEND_WIDTH,
                area.getHeight() / 2.5f
        ));
        if (!tunnelProfileArea.equals(newTunnelProfileArea)) {
            tunnelProfileArea.setRect(newTunnelProfileArea);
            // Refreshes the shapes if the size of the area changed.
            graphShapes.clear();
        }

        // Computes residue plot area
        residuesPlotArea.setRect(
                tunnelProfileArea.getX(),
                area.getY() + tunnelProfileArea.getHeight(),
                tunnelProfileArea.getWidth(),
                area.getHeight() - tunnelProfileArea.getHeight() - BOTTOM_MARGIN
        );
        residuesPlotArea.setRect(integerise(residuesPlotArea));

        // Legends
        Rectangle2D topLegendArea = new Rectangle.Double(
                tunnelProfileArea.getMaxX(),
                tunnelProfileArea.getMinY() + LEGEND_MARGIN,
                LEGEND_WIDTH,
                tunnelProfileArea.getHeight() - 2 * LEGEND_MARGIN);

        graphColoringProperty.drawLegend(g2d, RectangleEdge.RIGHT, topLegendArea, dataset);

        if (dataset.getTunnelLiningResidueDataset().hasVisibleItems()) {
            Rectangle2D lowerLegendArea = new Rectangle.Double(
                    residuesPlotArea.getMaxX() + LEGEND_MARGIN,
                    residuesPlotArea.getMinY() + LEGEND_MARGIN,
                    LEGEND_WIDTH - LEGEND_MARGIN,
                    residuesPlotArea.getHeight() - 2 * LEGEND_MARGIN);

            TunnelLiningResidueDataset tunnelLiningResidueDataset = dataset.getTunnelLiningResidueDataset();
            residuesColoringProperty.drawLegend(g2d, RectangleEdge.RIGHT, lowerLegendArea, tunnelLiningResidueDataset);
        }

        // Computes the heights of actual residue shapes.
        // The minimum keyframe height is 1 and the minimum residue height is 10
        int MINIMUM_RESIDUE_HEIGHT = 10;
        if (!useCoarseShape) {
            singleKeyframeHeight = Math.max(1, residuesPlotArea.getHeight() / (dataset.getTunnelLiningResidueDataset().getVisibleSize() * dataset.size()));
            singleResidueHeight = Math.max(MINIMUM_RESIDUE_HEIGHT, singleKeyframeHeight * dataset.size());
        } else {
            if (dataset.getTunnelLiningResidueDataset().getVisibleSize() == 0) {
                singleResidueHeight = MINIMUM_RESIDUE_HEIGHT;
            } else {
                singleResidueHeight = Math.max(MINIMUM_RESIDUE_HEIGHT, residuesPlotArea.getHeight() / dataset.getTunnelLiningResidueDataset().getVisibleSize());
            }
        }

        // Updates panning based on the current boundaries
        double actuallResidueAreaHeight = dataset.getTunnelLiningResidueDataset().getVisibleSize() * singleResidueHeight;
        residuePanningOffset = Math.min(0, Math.max(-actuallResidueAreaHeight + residuesPlotArea.getHeight(), residuePanningOffset));
        drawGraph(g2d, tunnelProfileArea);

        // Cliping for paaing
        g2d.clip(new Rectangle2D.Double(area.getMinX(), residuesPlotArea.getY(), area.getWidth(), residuesPlotArea.getHeight() + 1)); // +1 for rounding erros

        g2d.translate(0, residuePanningOffset);
        drawResidues(g2d, residuesPlotArea);
        g2d.translate(0, -residuePanningOffset);

        // Cursors
        AnimoAminoMinerController.getDefault().getCursors().stream().forEach((cursor) -> {
            cursor.draw(g2d, domainAxis, cursorsPlotArea);
        });

        if (ghostCursor.getValue() > 0 && selectionShape == null) {

            CategoricalProperty_OLD<IDataItem_OLD> tunnelIDProperty = (CategoricalProperty_OLD) PropertyController_OLD.getDefault().getProperty(AAMPropertyID.TUNNEL_ID);
            if (dataset.getPropertyCategoricalValues(tunnelIDProperty, true).size() == 1) {
                ghostCursor.draw(g2d, domainAxis, cursorsPlotArea);

                // TODO: this is computationaly heavy (and unncecesary complex) but 
                //       ensures having the same residues displayed as will be later 
                //       used when computing MC.
                Map<Integer, Set<TunnelLiningResidueDataItem>> residuesByKeyframe = new HashMap<>();
                AnimoAminoMinerController.getDefault().getCursorIntersections(ghostCursor, new HashMap<>(), residuesByKeyframe);
                Set<TunnelLiningResidueDataItem> uniqueResidues = new HashSet<>();
                residuesByKeyframe.keySet().stream().forEach((keyframe) -> {
                    uniqueResidues.addAll(residuesByKeyframe.get(keyframe));
                });
                // Draw the residue names
                int x = (int) ghostCursor.getPosition(domainAxis, cursorsPlotArea);
                int gapBetweenCursorAndString = 5;
                uniqueResidues.stream().forEach((residue) -> {
                    if (residuePositions.get(residue) != null) {
                        String name = residue.getName();
                        double fontVerticalOffset = g2d.getFontMetrics().getStringBounds(name, g2d).getHeight() / 2.f + residuePanningOffset;
                        g2d.drawString(name, x + gapBetweenCursorAndString, Math.round(residuePositions.get(residue) + fontVerticalOffset) - 1); // -1 because it looks better
                    }
                });
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected String getToolTipText() {
        return "Scroll residue list horizontaly: Shift + Left Mouse Button"
                + "<BR>"
                + super.getToolTipText();

    }

    /**
     * Renders the tunnel profile plot.
     *
     * @param g2d the Graphics2D context in which to paint
     * @param area the area assigned for drawing the tunnel profile plot
     */
    private void drawGraph(Graphics2D g2d, Rectangle2D area) {
        // Reserves space for axes.
        AxisSpace axisSpace = new AxisSpace();
        axisSpace = domainAxis.reserveSpace(g2d, this, area, domainAxisOrientation, axisSpace);
        axisSpace = rangeAxis.reserveSpace(g2d, this, area, rangeAxisOrientation, axisSpace);

        // Reserves also some space on top for "active site" and "surface" labels.
        axisSpace.ensureAtLeast(g2d.getFontMetrics().getAscent(), RectangleEdge.TOP);
        Rectangle2D dataArea = axisSpace.shrink(area, null);

        // Draws domain axis.
        g2d.translate(0, dataArea.getY() + dataArea.getHeight());
        domainAxis.draw(g2d, 0, area, dataArea, RectangleEdge.BOTTOM, null);

        // Draws the "active site" and "surface" labels.
        g2d.setColor(DefaultColors.FOREGROUND_COLOR.toColor());
        g2d.drawString("\u2190 active site", (int) dataArea.getX() + 10, (int) -dataArea.getHeight());
        String string = "surface \u2192";
        g2d.drawString(string,
                (int) (area.getX() + area.getWidth() - g2d.getFontMetrics().stringWidth(string)) - 10,
                (int) -dataArea.getHeight());

        // Draws the range axis.
        g2d.translate(dataArea.getX(), -dataArea.getY() - dataArea.getHeight());
        rangeAxis.draw(g2d, 0, area, dataArea, RectangleEdge.LEFT, null);

        // Completely restores the translation.
        g2d.translate(-dataArea.getX(), 0);

        // Computes the curve shapes.
        for (AnimoAminoMinerDataItem dataItem : dataset.getDataItems()) {
            if (dataItem.isVisible()) {
                if (dataItem.getSpheresCount() < 4) {
                    throw new UnsupportedOperationException("TODO: Implement drawing method for small tunnels.");
                }

                // Precomputes the bin size;
                int count = dataItem.getSpheresCount() - 2;
                if (count < binCount) {
                    binCount = count;
                }

                if (!graphShapes.containsKey(dataItem)) {
                    // Initial settings
                    Vector2f prev = new Vector2f(
                            (float) domainAxis.valueToJava2D(dataItem.getDistance(0), dataArea, domainAxisOrientation),
                            (float) rangeAxis.valueToJava2D(dataItem.getRadius(0), dataArea, rangeAxisOrientation));
                    Vector2f start = new Vector2f(
                            (float) domainAxis.valueToJava2D(dataItem.getDistance(0), dataArea, domainAxisOrientation),
                            (float) rangeAxis.valueToJava2D(dataItem.getRadius(0), dataArea, rangeAxisOrientation));
                    Vector2f end = new Vector2f(
                            (float) domainAxis.valueToJava2D(dataItem.getDistance(1), dataArea, domainAxisOrientation),
                            (float) rangeAxis.valueToJava2D(dataItem.getRadius(1), dataArea, rangeAxisOrientation));
                    Vector2f next = new Vector2f(
                            (float) domainAxis.valueToJava2D(dataItem.getDistance(2), dataArea, domainAxisOrientation),
                            (float) rangeAxis.valueToJava2D(dataItem.getRadius(2), dataArea, rangeAxisOrientation));

                    // The current endSphereIndex is 1 so we start from 2
                    LinkedHashMap<Line2D, java.awt.Color> segments = new LinkedHashMap<>();
                    for (int nextSphereIndex = 2; nextSphereIndex <= dataItem.getSpheresCount(); nextSphereIndex++) { // we need to go one more behind the end point (i.e., <=)
                        Line2D.Float line;
                        int LINES = 1;
                        Vector2f s1, s2 = Interpolation.hermitInterpolate(start, end, prev, next, 0, 0.1f);
                        for (float t = 1; t <= LINES; t++) {
                            s1 = s2;
                            s2 = Interpolation.hermitInterpolate(start, end, prev, next, t / LINES, 0.1f);
                            line = new Line2D.Float(s1.x + 1, s1.y, s2.x, s2.y); // one pixel shift to avoid blending
                            segments.put(line, dataItem.getColor(graphColoringProperty, dataset).add(0, 0, 0, -0.7f).toColor());
                        }

                        // Shifts the interpolation to the left.
                        int validSphereIndex = (int) Math.min(dataItem.getSpheresCount() - 1, nextSphereIndex + 1);
                        prev.set(start.x, start.y);
                        start.set(end.x, end.y);
                        end.set(next.x, next.y);
                        next.set(
                                (float) domainAxis.valueToJava2D(dataItem.getDistance(validSphereIndex), dataArea, domainAxisOrientation),
                                (float) rangeAxis.valueToJava2D(dataItem.getRadius(validSphereIndex), dataArea, rangeAxisOrientation));
                    }
                    PolygonalChainShape curveShape = new PolygonalChainShape(dataItem, segments, false);

                    graphShapes.put(dataItem, curveShape);
                }

                // Renders the curge shape.
                graphShapes.get(dataItem).draw(g2d);
                registerDataItemShape(graphShapes.get(dataItem));
            }
        }
    }

    /**
     * Renders the residue surrounding the tunnel.
     *
     * @param g2d the Graphics2D context in which to paint
     * @param area the area assigned for drawing the residue plot
     */
    private void drawResidues(Graphics2D g2d, Rectangle2D area) {
        // Reserves space for range axis.
        AxisSpace axisSpace = new AxisSpace();
        axisSpace = rangeAxis.reserveSpace(g2d, this, area, rangeAxisOrientation, axisSpace);
        Rectangle2D dataArea = integerise(axisSpace.shrink(area, null));

        cursorsPlotArea.setRect(dataArea);

        int residueIndex = 0;
        TunnelLiningResidueDataset residueDataset = dataset.getTunnelLiningResidueDataset();
        for (TunnelLiningResidueDataItem residue : residueDataset.getDataItems()) {
            if (residue.isVisible()) {
                // Computes the actuall area for drawing a single residue.
                double y = residueIndex * singleResidueHeight + dataArea.getY();
                Rectangle2D residueBoundingArea = new Rectangle2D.Double(
                        dataArea.getX(),
                        y,
                        dataArea.getWidth(),
                        singleResidueHeight);
                residuePositions.put(residue, residueBoundingArea.getCenterY());

                g2d.setColor(Color.GRAY.toColor());
                g2d.draw(residueBoundingArea);

                // Draws the residue names.
                g2d.setColor(DefaultColors.FOREGROUND_COLOR.toColor());
                g2d.setFont(FONT_RESIDUE_NAMES);
                FontMetrics fm = g2d.getFontMetrics();
                g2d.drawString(residue.getName(), (int) dataArea.getX() - fm.stringWidth(residue.getName()) - 2, (int) (residueBoundingArea.getY() + singleResidueHeight / 2f + fm.getAscent() / 2f));

                // Draws the residue shapes.
                Color color = residue.getColor(residuesColoringProperty, residueDataset);

                List<RectangularDataItemShape> residueShapes = useCoarseShape
                        ? getCoarseResidueShapes(residue, residueBoundingArea, color)
                        : getDetailResidueShapes(residue, residueBoundingArea, color);

                residueShapes.stream().forEach(shape -> {
                    shape.translate(0, residuePanningOffset);
                    shape.draw(g2d);
                    registerDataItemShape(shape);
                });

                // Draws names at the begining of the residue
                //if (showName || !cursorName) {
                //if (controller.getAbstractTunnel(IVAController.getActiveTunnel()).isSelected(residue)) {
                //    g2d.setColor(SELECTED_RESIDUE_TEXT_COLOR);
                //} else {
                //float x = getPixelsFromIndex(
                //        (CodeUtils.checkInstance(residue, RGraphResidue.class, "residue"))
                //                .getFirstIndex(), true) + (getPixelsFromIndex(
                //                (CodeUtils.checkInstance(residue, RGraphResidue.class, "residue"))
                //.getLastIndex(), true) - getPixelsFromIndex(((CodeUtils.checkInstance(residue, RGraphResidue.class, "residue"))).getFirstIndex(), true)) / 2;
                double x = 0;

                boolean cursorName = false;
                boolean showName = true;

                residueIndex++;
            }
        }
    }

    /**
     * Computes a list of shapes that can represent a given residue inside a
     * given area in full detail.
     *
     * @param residue the residue
     * @param residueBoundingArea the bounding area for drawing
     * @return the list of shapes
     */
    private List<RectangularDataItemShape> getDetailResidueShapes(TunnelLiningResidueDataItem residue, Rectangle2D residueBoundingArea, Color color) {
        List<RectangularDataItemShape> residueShapes = new ArrayList<>();
        for (AnimoAminoMinerDataItem dataItem : dataset.getDataItems()) {
            if (dataItem.isVisible() && dataItem.containsResidueDataItem(residue)) {
                List<Integer> indices = dataItem.getSphereIndices(residue);
                int startSphereIndex = indices.get(0);
                int endSphereIndex = indices.get(0);
                for (int i = 0; i < indices.size(); i++) {

                    // The interval will continue with the next index as well.
                    if (i + 1 < indices.size() && endSphereIndex + 1 == indices.get(i + 1)) {
                        endSphereIndex = indices.get(i + 1);
                        continue;
                    }

                    // Extension of intervals so they star and end in the middle between two spheres.
                    double startDistance = dataItem.getDistance(startSphereIndex);
                    if (startSphereIndex > 0) {
                        double difference = dataItem.getDistance(startSphereIndex) - dataItem.getDistance(startSphereIndex - 1);
                        startDistance -= difference / 2f;
                    }
                    double endDistance = dataItem.getDistance(endSphereIndex);
                    if (endSphereIndex + 1 < dataItem.getSpheresCount()) {
                        double difference = dataItem.getDistance(endSphereIndex + 1) - dataItem.getDistance(endSphereIndex);
                        endDistance += difference / 2f;
                    }

                    // AnimoAminoMinerResidueShape shape = getResidueShape(dataItem.getKeyframe(), indexYAxis, startIndex, lastIndex, residue);
                    double start = domainAxis.valueToJava2D(startDistance, residueBoundingArea, domainAxisOrientation);
                    double end = domainAxis.valueToJava2D(endDistance, residueBoundingArea, domainAxisOrientation);
                    //double maxKeyframe = dataset.getPropertyValuesRange((QuantitativeProperty_OLD) PropertyController.getInstance().getProperty(PropertyID.TIME), false).getUpperBound();
                    //double singleKeyframeHeight = residueBoundingArea.getHeight() / (maxKeyframe + 1); // +1 as we need to count also 0

                    Range keyframeRange = dataset.getPropertyValuesRange(PropertyID.TIME, false);
                    double offsetY = (dataItem.getKeyframe() - keyframeRange.getLowerBound()) * singleKeyframeHeight;

                    RectangularDataItemShape shape = new RectangularDataItemShape(
                            residue,
                            new Rectangle2D.Double(start, residueBoundingArea.getY() + offsetY, end - start, singleKeyframeHeight),
                            color.toColor(), true);
                    residueShapes.add(shape);

                    // The interval was rendered so reset a new start and end index.
                    if (i + 1 < indices.size()) {
                        startSphereIndex = indices.get(i + 1);
                        endSphereIndex = indices.get(i + 1);
                    }
                }
            }
        }
        return residueShapes;
    }

    /**
     * Computes a list of shapes that can represent a given residue inside a
     * given area.
     *
     * @param residue the residue
     * @param singleResidueArea the bounding area for drawing
     * @param binCount the number of bins for gradient
     * @return the list of shapes
     */
    private List<RectangularDataItemShape> getCoarseResidueShapes(TunnelLiningResidueDataItem residue, Rectangle2D residueBoundingArea, Color color) {
        List<RectangularDataItemShape> residueShapes = new ArrayList<>();

        float[] alphas = new float[binCount];
        double alphaGrowth = 1.f / dataset.getVisibleSize();

        double range = domainAxis.getRange().getUpperBound() - domainAxis.getRange().getLowerBound();
        double java2DStepSize = range / binCount;

        // Finds the alpha for each bin.
        for (AnimoAminoMinerDataItem dataItem : dataset.getDataItems()) {
            if (dataItem.isVisible() && dataItem.containsResidueDataItem(residue)) {
                List<Integer> indices = dataItem.getSphereIndices(residue);
                for (int index : indices) {
                    double distance = dataItem.getDistance(index);
                    int binIndex = (int) Math.min(Math.floor(distance / java2DStepSize), binCount - 1);
                    alphas[binIndex] += alphaGrowth;
                }
            }
        }

        java.awt.Color[] colors = new java.awt.Color[binCount];
        float[] fractions = new float[binCount];
        for (int i = 0; i < alphas.length; i++) {
            colors[i] = new java.awt.Color(color.getR(), color.getG(), color.getB(), Math.min(alphas[i], 1));
            fractions[i] = ((float) i) / ((float) binCount);
        }

        // Create a linear gradient object
        Point2D start = new Point2D.Double(residueBoundingArea.getMinX(), residueBoundingArea.getMinY());
        Point2D end = new Point2D.Double(residueBoundingArea.getMaxX(), residueBoundingArea.getMaxY());
        LinearGradientPaint gradient = new LinearGradientPaint(start, end, fractions, colors);

        // Create a shape covering the whole area.
        RectangularDataItemShape shape = new RectangularDataItemShape(
                residue,
                new Rectangle2D.Double(residueBoundingArea.getX(), residueBoundingArea.getY(), residueBoundingArea.getWidth(), residueBoundingArea.getHeight()),
                gradient, true);
        residueShapes.add(shape);

        return residueShapes;
    }

    /**
     * Sets a new graph coloring property.
     *
     * @param coloringProperty the new coloring property
     */
    public void setGraphColoringProperty(GenericProperty coloringProperty) {
        this.graphColoringProperty = coloringProperty;
        graphShapes.clear();
        fireChangeEvent();
    }

    /**
     * Sets a new residue coloring property.
     *
     * @param coloringProperty the new coloring property
     */
    public void setResidueColoringProperty(GenericProperty coloringProperty) {
        this.residuesColoringProperty = coloringProperty;
        fireChangeEvent();
    }

    /**
     * Sets a new value for flag determining whether a coarse residue shape
     * should be used.
     *
     * @param useCoarseShape the new value
     */
    public void setUseCoarseShape(boolean useCoarseShape) {
        this.useCoarseShape = useCoarseShape;
        fireChangeEvent();
    }

    /**
     * Returns the domain axis.
     *
     * @return the domain axis
     */
    public NumberAxis getDomainAxis() {
        return domainAxis;
    }

    /**
     * Returns the range axis.
     *
     * @return the range axis
     */
    public NumberAxis getRangeAxis() {
        return rangeAxis;
    }

    /**
     * Returns the area within which the tunnel profile plot is being drawn.
     *
     * @return the area
     */
    public Rectangle2D getTunnelProfileArea() {
        return tunnelProfileArea;
    }

    /**
     * Returns the area within which the residues plot is being drawn.
     *
     * @return the area
     */
    public Rectangle2D getResiduesPlotArea() {
        return residuesPlotArea;
    }

    /**
     * Returns the area within which all cursors are being drawn.
     */
    public Rectangle2D getCursorsPlotArea() {
        return cursorsPlotArea;
    }

    /**
     * Returns an instance of the ghost cursor.
     *
     * @return the instance of the ghost cursor.
     */
    public GraphCursor getGhostCursor() {
        return ghostCursor;
    }

    //////////////// Zoomable Interface Implementation ////////////////
    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isDomainZoomable() {
        return false;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isRangeZoomable() {
        return false;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PlotOrientation getOrientation() {
        return PlotOrientation.VERTICAL;
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void zoomDomainAxes(double factor, PlotRenderingInfo state, Point2D source) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void zoomDomainAxes(double factor, PlotRenderingInfo state, Point2D source, boolean useAnchor) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void zoomDomainAxes(double lowerPercent, double upperPercent, PlotRenderingInfo state, Point2D source) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void zoomRangeAxes(double factor, PlotRenderingInfo state, Point2D source) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void zoomRangeAxes(double factor, PlotRenderingInfo state, Point2D source, boolean useAnchor) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void zoomRangeAxes(double lowerPercent, double upperPercent, PlotRenderingInfo state, Point2D source) {
    }
    //////////////// End of Zoomable Interface Implementation ////////////////

    //////////////// Pannable Interface Implementation ////////////////
    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public boolean isDomainPannable() {
        return false;
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public boolean isRangePannable() {
        return true;
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void panDomainAxes(double percent, PlotRenderingInfo info, Point2D source) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the residue plot will be panned.
     */
    @Override
    public void panRangeAxes(double percent, PlotRenderingInfo info, Point2D source) {
        double actuallResidueAreaHeight = dataset.getTunnelLiningResidueDataset().getVisibleSize() * singleResidueHeight;
        residuePanningOffset += actuallResidueAreaHeight * percent;
    }
    //////////////// End of Pannable Interface Implementation ////////////////
}
