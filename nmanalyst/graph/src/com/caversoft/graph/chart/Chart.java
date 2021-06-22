package com.caversoft.graph.chart;

import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.Plot;
import org.jfree.chart.title.LegendTitle;
import org.jfree.chart.title.TextTitle;

/**
 * Modified JFreeChart class to be able to hide title and legend.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class Chart extends JFreeChart {

    private List<LegendTitle> legends = new ArrayList<>();
    //private TextTitle textTitle = null;
    private boolean legendVisible = true;
    //private boolean titleVisible = false;

    public Chart(Plot plot) {
        super(plot);

        legends.add(super.getLegend(0));
    }

    public Chart(String title, Plot plot) {
        super(title, plot);

        legends.add(super.getLegend(0));

//        titleVisible = true;
//        textTitle = super.getTitle();
    }

    public Chart(String title, Font titleFont, Plot plot, boolean createLegend) {
        super(title, titleFont, plot, createLegend);

        legendVisible = createLegend;
        if (createLegend == true) {
            legends.add(super.getLegend());
        }

//        titleVisible = true;
//        textTitle = super.getTitle();
    }

    public void setLegendVisible(boolean flag) {
        if (flag != legendVisible) {
            legendVisible = flag;

            if (legendVisible) {
                for (LegendTitle legend : legends) {
                    super.addLegend(legend);
                }
            } else {
                for (int i = 0; i < legends.size(); i++) {
                    super.removeLegend();
                }
            }
        }
    }

    public boolean isLegendVisible() {
        return legendVisible;
    }

    @Override
    public void addLegend(LegendTitle legend) {
        legends.add(legend);
        if (legendVisible) {
            super.addLegend(legend);
        }
    }

    @Override
    public void removeLegend() {
        legends.remove(legends.size() - 1);
        super.removeLegend();
    }

    public int legends() {
        return legends.size();
    }

//    public void setTitleVisible(boolean flag) {
//        titleVisible = flag;
//
//        if (titleVisible) {
//            super.setTitle(textTitle);
//        } else {
//            super.setTitle((TextTitle) null);
//        }
//    }
//
//    public boolean isTitleVisible() {
//        return titleVisible;
//    }
//
//    @Override
//    public void setTitle(String text) {
//        textTitle.setText(text);
//        if (titleVisible) {
//            super.setTitle(textTitle);
//        }
//
//    }
//
//    @Override
//    public void setTitle(TextTitle title) {
//        textTitle = title;
//        if (titleVisible) {
//            super.setTitle(textTitle);
//        }
//    }
//
//    @Override
//    public TextTitle getTitle() {
//        return textTitle;
//    }
    public void setTitle(String title, boolean visible) {
        if (visible) {
            super.setTitle(new TextTitle(title));
        } else {
            super.setTitle((TextTitle) null);
        }
    }

    public void clearLegends() {
        while (getLegend() != null) {
            super.removeLegend();
        }
        legends = new ArrayList<>();
    }
}
