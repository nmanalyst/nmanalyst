package cz.caver.nma.gui.correlation;

import java.awt.*;
import java.awt.geom.*;
import java.util.logging.Logger;

/**
 * Comprehensive debugging helper for CorrelationPlot coordinate issues
 */
public class CorrelationPlotDebugger {

    private static final Logger LOG = Logger.getLogger(CorrelationPlotDebugger.class.getName());

    private final Graphics2D g2d;
    private final Font originalFont;
    private final Stroke originalStroke;
    private final Paint originalPaint;

    public CorrelationPlotDebugger(Graphics2D g2d) {
        this.g2d = g2d;
        this.originalFont = g2d.getFont();
        this.originalStroke = g2d.getStroke();
        this.originalPaint = g2d.getPaint();
    }

    /**
     * Draw comprehensive coordinate system debug visualization
     */
    public void drawCoordinateSystemDebug(Rectangle2D dataArea, Rectangle2D fullArea,
            double lastYAxisX, double lastXAxisY,
            int totalResidues, String label) {
        // Save graphics state
        AffineTransform savedTransform = g2d.getTransform();
        Shape savedClip = g2d.getClip();

        // Draw data area bounds
        g2d.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                0f, new float[]{5f, 5f}, 0f));
        g2d.setColor(new Color(0, 255, 0, 100));
        g2d.draw(dataArea);

        // Draw full area bounds
        g2d.setColor(new Color(255, 0, 0, 100));
        g2d.draw(fullArea);

        // Draw axis positions
        g2d.setStroke(new BasicStroke(3f));
        g2d.setColor(new Color(255, 0, 255, 200));

        // Y-axis line
        g2d.drawLine((int) lastYAxisX, (int) fullArea.getMinY(),
                (int) lastYAxisX, (int) fullArea.getMaxY());

        // X-axis line
        g2d.drawLine((int) fullArea.getMinX(), (int) lastXAxisY,
                (int) fullArea.getMaxX(), (int) lastXAxisY);

        // Label the lines
        g2d.setFont(new Font("Arial", Font.BOLD, 12));
        g2d.setColor(Color.MAGENTA);
        g2d.drawString("Y-axis: " + lastYAxisX, (float) lastYAxisX + 5, (float) fullArea.getCenterY());
        g2d.drawString("X-axis: " + lastXAxisY, (float) fullArea.getCenterX(), (float) lastXAxisY - 5);

        // Draw coordinate origin markers
        g2d.setColor(Color.BLUE);
        g2d.fillOval((int) dataArea.getMinX() - 5, (int) dataArea.getMaxY() - 5, 10, 10);
        g2d.drawString("(0,0)", (float) dataArea.getMinX() + 10, (float) dataArea.getMaxY() + 15);

        g2d.fillOval((int) dataArea.getMaxX() - 5, (int) dataArea.getMinY() - 5, 10, 10);
        g2d.drawString("(" + totalResidues + "," + totalResidues + ")",
                (float) dataArea.getMaxX() - 50, (float) dataArea.getMinY() - 10);

        // Draw label
        g2d.setColor(Color.BLACK);
        g2d.setFont(new Font("Arial", Font.BOLD, 14));
        g2d.drawString(label, (float) fullArea.getCenterX() - 50,
                (float) fullArea.getMinY() - 5);

        // Log coordinate details
        LOG.info("=== COORDINATE DEBUG: " + label + " ===");
        LOG.info("DataArea: " + formatRect(dataArea));
        LOG.info("FullArea: " + formatRect(fullArea));
        LOG.info("LastYAxisX: " + lastYAxisX + ", LastXAxisY: " + lastXAxisY);
        LOG.info("Transform: " + g2d.getTransform());
        LOG.info("Clip: " + g2d.getClip());

        // Restore graphics state
        g2d.setTransform(savedTransform);
        g2d.setClip(savedClip);
        g2d.setStroke(originalStroke);
        g2d.setPaint(originalPaint);
        g2d.setFont(originalFont);
    }

    /**
     * Draw selection debug visualization
     */
    public void drawSelectionDebug(double x1, double y1, double x2, double y2,
            int index1Start, int index1End,
            int index2Start, int index2End,
            double spaceX, double spaceY,
            Rectangle2D dataArea) {
        g2d.setStroke(new BasicStroke(1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                0f, new float[]{2f, 2f}, 0f));

        // Draw calculated points
        g2d.setColor(new Color(255, 165, 0, 200)); // Orange
        drawCross(x1, y1, "Start(" + index1Start + "," + index2Start + ")");
        drawCross(x2, y2, "End(" + index1End + "," + index2End + ")");

        // Draw expected positions based on indices
        double expectedX1 = dataArea.getMinX() + index1Start * spaceX;
        double expectedY1 = dataArea.getMaxY() - index2Start * spaceY;
        double expectedX2 = dataArea.getMinX() + (index1End + 1) * spaceX;
        double expectedY2 = dataArea.getMaxY() - (index2End + 1) * spaceY;

        g2d.setColor(new Color(0, 255, 255, 200)); // Cyan
        drawCross(expectedX1, expectedY1, "Expected Start");
        drawCross(expectedX2, expectedY2, "Expected End");

        // Draw connection lines
        g2d.setColor(new Color(255, 0, 0, 100));
        g2d.drawLine((int) x1, (int) y1, (int) expectedX1, (int) expectedY1);
        g2d.drawLine((int) x2, (int) y2, (int) expectedX2, (int) expectedY2);

        LOG.info("=== SELECTION POSITION DEBUG ===");
        LOG.info("Actual: (" + x1 + "," + y1 + ") to (" + x2 + "," + y2 + ")");
        LOG.info("Expected: (" + expectedX1 + "," + expectedY1 + ") to ("
                + expectedX2 + "," + expectedY2 + ")");
        LOG.info("Difference: X1=" + (x1 - expectedX1) + ", Y1=" + (y1 - expectedY1)
                + ", X2=" + (x2 - expectedX2) + ", Y2=" + (y2 - expectedY2));
    }

    /**
     * Draw buffer coordinate debug
     */
    public void drawBufferCoordinateDebug(Rectangle2D bufferArea, double scaleX, double scaleY,
            AffineTransform bufferTransform) {
        g2d.setColor(new Color(128, 0, 128, 100)); // Purple
        g2d.setStroke(new BasicStroke(2f));

        // Draw buffer bounds
        g2d.draw(bufferArea);

        // Draw scale info
        g2d.setFont(new Font("Arial", Font.PLAIN, 10));
        g2d.setColor(java.awt.Color.PINK);
        String scaleInfo = String.format("Scale: %.3fx%.3f", scaleX, scaleY);
        g2d.drawString(scaleInfo, (float) bufferArea.getCenterX() - 40,
                (float) bufferArea.getMinY() - 20);

        // Draw transform info
        String transformInfo = "Transform: " + formatTransform(bufferTransform);
        g2d.drawString(transformInfo, (float) bufferArea.getMinX(),
                (float) bufferArea.getMinY() - 5);

        LOG.info("=== BUFFER COORDINATE DEBUG ===");
        LOG.info("Buffer area: " + formatRect(bufferArea));
        LOG.info("Scale factors: X=" + scaleX + ", Y=" + scaleY);
        LOG.info("Buffer transform: " + formatTransform(bufferTransform));
    }

    /**
     * Draw residue position markers
     */
    public void drawResidueMarkers(double x, double y, String residueName,
            int index, Color color) {
        g2d.setColor(color);
        g2d.fillOval((int) x - 3, (int) y - 3, 6, 6);
        g2d.setFont(new Font("Arial", Font.PLAIN, 9));
        g2d.drawString(residueName + "[" + index + "]", (float) x + 5, (float) y - 5);
    }

    /**
     * Draw axis debug info
     */
    public void drawAxisDebug(String axisName, Rectangle2D axisRect,
            double position, boolean isVertical) {
        g2d.setColor(new Color(255, 215, 0, 150)); // Gold
        g2d.setStroke(new BasicStroke(1f));
        g2d.draw(axisRect);

        g2d.setFont(new Font("Arial", Font.BOLD, 10));
        g2d.setColor(Color.ORANGE);

        String info = axisName + " pos=" + String.format("%.1f", position);
        if (isVertical) {
            // Rotate text for vertical axis
            AffineTransform saved = g2d.getTransform();
            g2d.rotate(-Math.PI / 2, axisRect.getCenterX(), axisRect.getCenterY());
            g2d.drawString(info, (float) axisRect.getCenterX() - 30,
                    (float) axisRect.getCenterY() + 3);
            g2d.setTransform(saved);
        } else {
            g2d.drawString(info, (float) axisRect.getCenterX() - 30,
                    (float) axisRect.getCenterY());
        }

        LOG.info(axisName + " Debug: rect=" + formatRect(axisRect)
                + ", position=" + position);
    }

    // Helper methods
    private void drawCross(double x, double y, String label) {
        int size = 5;
        g2d.drawLine((int) x - size, (int) y, (int) x + size, (int) y);
        g2d.drawLine((int) x, (int) y - size, (int) x, (int) y + size);
        if (label != null) {
            g2d.setFont(new Font("Arial", Font.PLAIN, 9));
            g2d.drawString(label, (float) x + size + 2, (float) y - size);
        }
    }

    private String formatRect(Rectangle2D rect) {
        return String.format("[x=%.1f,y=%.1f,w=%.1f,h=%.1f]",
                rect.getX(), rect.getY(),
                rect.getWidth(), rect.getHeight());
    }

    private String formatTransform(AffineTransform t) {
        return String.format("[[%.3f,%.3f,%.3f],[%.3f,%.3f,%.3f]]",
                t.getScaleX(), t.getShearX(), t.getTranslateX(),
                t.getShearY(), t.getScaleY(), t.getTranslateY());
    }

    /**
     * Restore original graphics state
     */
    public void restore() {
        g2d.setFont(originalFont);
        g2d.setStroke(originalStroke);
        g2d.setPaint(originalPaint);
    }
}
