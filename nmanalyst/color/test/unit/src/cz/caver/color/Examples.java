package cz.caver.color;

import com.caversoft.color.Color;
import com.caversoft.color.scale.HCLColorScale;
import java.awt.Dimension;
import java.awt.GridLayout;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import org.junit.Test;

/**
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class Examples {
    
    @Test
    public void divergeHCL() {
        int n = 7;
        Color[] colors = Color.divergeHCL(n, 340, 128, 45, 35, 95, 0.7f);
        for (int i = 0; i < n; i++) {
            System.out.printf("Color #%d: %.3f %.3f %.3f\n", i + 1,
                    colors[i].getR(), colors[i].getG(), colors[i].getB());
        }
    }
    
    @Test
    public void hclColorScale() {
        Color c1 = new Color(0.021f, 0.343f, 0.502f);
        Color c2 = new Color(0.977f, 0.977f, 0.977f);
        Color c3 = new Color(0.448f, 0.289f, 0.070f);
//        Color c1 = Color.polarLUVtoRGB(35f, 45f, 240f);
//        Color c2 = Color.polarLUVtoRGB(98f, 0f, 142.5f);
//        Color c3 = Color.polarLUVtoRGB(35f, 45f, 45f);
        
        HCLColorScale hydrophobic = new HCLColorScale(c2, c3, 0.9f, 0.9f);
        HCLColorScale hydrophilic = new HCLColorScale(c2, c1, 0.9f, 0.9f);
        
        int n = 25;
        JPanel p = new JPanel(new GridLayout(n, 2));
        for (int i = 0; i < n / 2; i++) {
            JPanel linear = new JPanel();
            JPanel hcl = new JPanel();
            float ratio = 1f - i / (float) (n / 2);
            linear.setBackground(Color.interpolate(c2, c1, ratio).toColor());
            hcl.setBackground(hydrophilic.getColor(ratio).toColor());
            p.add(linear);
            p.add(hcl);
//            float[] lch = Color.RGBtopolarLUV(Color.interpolate(c2, c1, ratio));
            float[] lch = Color.RGBtopolarLUV(hydrophilic.getColor(ratio));
            System.out.printf("%.3f %.3f %.3f\n", lch[0], lch[1], lch[2]);
        }
        
        if (n % 2 > 0) {
            JPanel mean1 = new JPanel();
            JPanel mean2 = new JPanel();
            mean1.setBackground(c2.toColor());
            mean2.setBackground(c2.toColor());
            p.add(mean1);
            p.add(mean2);
            float[] lch = Color.RGBtopolarLUV(c2);
            System.out.printf("%.3f %.3f %.3f\n", lch[0], lch[1], lch[2]);
        }
        
        int offset = (n + 1) / 2;
        for (int i = offset; i < n; i++) {
            JPanel linear = new JPanel();
            JPanel hcl = new JPanel();
            float ratio = (i - offset + 1) / (float) (n / 2);
            linear.setBackground(Color.interpolate(c2, c3, ratio).toColor());
            hcl.setBackground(hydrophobic.getColor(ratio).toColor());
            p.add(linear);
            p.add(hcl);
//            float[] lch = Color.RGBtopolarLUV(Color.interpolate(c2, c3, ratio));
            float[] lch = Color.RGBtopolarLUV(hydrophobic.getColor(ratio));
            System.out.printf("%.3f %.3f %.3f\n", lch[0], lch[1], lch[2]);
        }
        
        p.setPreferredSize(new Dimension(200, 400));
        
        JOptionPane.showMessageDialog(null, p);
    }
    
    @Test
    public void blue() {
        float[] lch = Color.RGBtopolarLUV(Color.BLUE);
        Color rgb = Color.polarLUVtoRGB(lch[0], lch[1], lch[2]);
        System.out.printf("CIELCH: %.3f %.3f %.3f\n", lch[0], lch[1], lch[2]);
        System.out.printf("RGB: %.3f %.3f %.3f\n", rgb.getR(), rgb.getG(), rgb.getB());
    }
    
}
