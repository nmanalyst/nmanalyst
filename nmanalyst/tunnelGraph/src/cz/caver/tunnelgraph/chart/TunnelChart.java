package cz.caver.tunnelgraph.chart;

import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.Plot;
import org.jfree.chart.title.LegendTitle;
import org.jfree.chart.title.TextTitle;

/**
 * JFreeChart class modified to be able to chart hide title and legend.
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public class TunnelChart extends JFreeChart {

    private List<LegendTitle> legends = new ArrayList<>();
    private TextTitle textTitle = null;
    private boolean isLegendVisible = true;
    private boolean isTitleVisible = false;

    public TunnelChart(Plot plot) {
        super(plot);

        legends.add(super.getLegend(0));
    }

    public TunnelChart(String title, Plot plot) {
        super(title, plot);

        legends.add(super.getLegend(0));

        isTitleVisible = true;
        textTitle = super.getTitle();
    }

    public TunnelChart(String title, Font titleFont, Plot plot, boolean createLegend) {
        super(title, titleFont, plot, createLegend);

        isLegendVisible = createLegend;
        if (createLegend == true) {
            legends.add(super.getLegend());
        }

        isTitleVisible = true;
        textTitle = super.getTitle();
    }

    public void setLegendVisible(boolean flag) {
        if (flag != isLegendVisible) {
            isLegendVisible = flag;

            if (isLegendVisible) {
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
        return isLegendVisible;
    }

    @Override
    public void addLegend(LegendTitle legend) {
        legends.add(legend);
        if (isLegendVisible) {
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

    public void setTitleVisible(boolean flag) {
        isTitleVisible = flag;

        if (isTitleVisible) {
            super.setTitle(textTitle);
        } else {
            super.setTitle((TextTitle) null);
        }
    }

    public boolean isTitleVisible() {
        return isTitleVisible;
    }

    @Override
    public void setTitle(String text) {
        textTitle.setText(text);
        if (isTitleVisible) {
            super.setTitle(textTitle);
        }

    }

    @Override
    public void setTitle(TextTitle title) {
        textTitle = title;
        if (isTitleVisible) {
            super.setTitle(textTitle);
        }
    }

    @Override
    public TextTitle getTitle() {
        return textTitle;
    }

    public void clearLegends() {
        while (getLegend() != null) {
            super.removeLegend();
        }
        legends = new ArrayList<>();
    }
}
