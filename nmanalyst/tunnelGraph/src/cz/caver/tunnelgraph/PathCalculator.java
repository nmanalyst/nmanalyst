/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.tunnelgraph;

import cz.caver.tunnelgraph.jfreechart.ColorPaintScale;
import cz.caver.tunnelgraph.renderer.TunnelXYBlockRenderer;
import cz.caver.tunnelgraph.series.XYZDataItem;
import cz.caver.tunnelgraph.series.XYZSeries;
import cz.caver.tunnelgraph.series.XYZSeriesCollection;
import java.awt.Color;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
import org.jfree.chart.ChartColor;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.plot.DatasetRenderingOrder;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.LookupPaintScale;
import org.jfree.chart.renderer.xy.XYBlockRenderer;
import org.jfree.chart.title.PaintScaleLegend;
import org.jfree.chart.title.Title;
import org.jfree.ui.RectangleEdge;

/**
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class PathCalculator {

    public void drawLigandPath(XYPlot plot, double treshold, XYZSeries data) {
        int X = (int) data.getMaxX();
        int Y = (int) data.getMaxY();

        // create local copy of data
        XYZDataItem[][] values = new XYZDataItem[X][Y];
        for (XYZDataItem item : data.getItems()) {
            //if (item.getZ().floatValue() > treshold) {
            values[item.getX().intValue() - 1][item.getY().intValue() - 1] = item;
            //}
        }

        // find start points
        List<XYZDataItem> startingPoints = new ArrayList<>();
        for (int j = Y - 1; j >= 0; j--) {
            for (int i = X - 1; i >= 0; i--) {
                if (values[i][j] != null) {
                    if (values[i][j].getZValue() > treshold) {
                        startingPoints.add(values[i][j]);
                    }
                    break;
                }
            }
        }

        XYZSeriesCollection paths = new XYZSeriesCollection();
        XYZSeriesCollection wrongpaths = new XYZSeriesCollection();
        int[][] clusters = new int[X][Y];
        int cluster = 1;
        boolean ending;
        for (XYZDataItem start : startingPoints) {
            // init
            XYZSeries path = new XYZSeries(paths.getSeriesCount() + 1);
            Queue<XYZDataItem> queue = new LinkedList<>();
            queue.add(start);
            ending = true;

            int x, y;
            while (!queue.isEmpty()) {
                XYZDataItem block = queue.poll();
                // shift from [1,1] to [0,0]
                x = (int) block.getXValue() - 1;
                y = (int) block.getYValue() - 1;

                // check solution
                if (x == 0) {
                    ending = true;
                }

                if (clusters[x][y] == 0) {
                    path.add(block);
                    clusters[x][y] = cluster;
                    // right
                    if (x + 1 < X && values[x + 1][y] != null && values[x + 1][y].getZValue() > treshold) {
                        queue.add(values[x + 1][y]);
                    }
                    // left
                    if (x > 0 && values[x - 1][y] != null && values[x - 1][y].getZValue() > treshold) {
                        queue.add(values[x - 1][y]);
                    }
                    // top
                    if (y + 1 > Y && values[x][y + 1] != null && values[x][y + 1].getZValue() > treshold) {
                        queue.add(values[x][y + 1]);
                    }
                }
            }
            // store valid path
            if (ending) {
                cluster++;
                paths.addSeries(path);
            } else {
                wrongpaths.addSeries(path);
            }
        }

        // render path
        XYBlockRenderer renderer = new TunnelXYBlockRenderer();

        renderer.setBlockWidth(1.0);
        renderer.setBlockHeight(1.0);

        // colors
        LookupPaintScale paintsScale = new LookupPaintScale(1, 100, Color.BLACK);

        //paintsScale.add(1, Color.BLUE);
        //paintsScale.add(2, Color.YELLOW);
        //paintsScale.add(3, Color.BLACK);
        renderer.setPaintScale(paintsScale);

        // render path
        plot.setRenderer(1, renderer);
        plot.setDataset(1, paths);
        plot.setDatasetRenderingOrder(DatasetRenderingOrder.FORWARD);
    }

    public XYZSeries filterData(double treshold, XYZSeries data) {
        XYBlockRenderer renderer = new TunnelXYBlockRenderer();
        renderer.setBlockWidth(1.0);
        renderer.setBlockHeight(1.0);

        XYZSeries white = new XYZSeries(1);
        for (XYZDataItem item : data.getItems()) {
            if (item.getZ().floatValue() > treshold) {
                white.add(item);
            }
        }

        return white;
    }

    void markData(JFreeChart chart, XYPlot plot, double treshold, XYZSeries data) {
        double min = Float.POSITIVE_INFINITY, max = Float.NEGATIVE_INFINITY;
        // create local copy of data
        XYZSeries values = new XYZSeries(100);
        for (XYZDataItem item : data.getItems()) {
            if (item.getZ().floatValue() < treshold) {
                values.add(item);
                min = Math.min(min, item.getZValue());
                max = Math.max(max, item.getZValue());
            }
        }

        // render path
        XYBlockRenderer renderer = new TunnelXYBlockRenderer();

        renderer.setBlockWidth(1.0);
        renderer.setBlockHeight(1.0);

        // colors
        if (values.getItemCount() > 0) {
            ColorPaintScale paintsScale = new ColorPaintScale(values.getMinZ(), values.getMaxZ(), new Color(10, 10, 10), new ChartColor(100, 100, 100), new Color(200, 200, 200));

            PaintScaleLegend legend = new PaintScaleLegend(paintsScale, new NumberAxis(""));
            legend.setPosition(RectangleEdge.RIGHT);
            legend.setBackgroundPaint(new Color(240, 240, 240));
            legend.setMargin(50, 0, 50, 0);

            if (chart.getSubtitleCount() > 1) {
                Title title = chart.getSubtitle(1);
                if (title != null) {
                    chart.removeSubtitle(title);
                }
            }
            chart.addSubtitle(1, legend);
            renderer.setPaintScale(paintsScale);
        } else {
            if (chart.getSubtitleCount() > 1) {
                Title title = chart.getSubtitle(1);
                if (title != null) {
                    chart.removeSubtitle(title);
                }
            }
        }

        // render path
        XYZSeriesCollection marked = new XYZSeriesCollection();
        marked.addSeries(values);
        plot.setRenderer(1, renderer);
        plot.setDataset(1, marked);
        plot.setDatasetRenderingOrder(DatasetRenderingOrder.FORWARD);
    }
}
