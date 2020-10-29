package com.caversoft.color.scale;

import com.caversoft.color.Color;

/**
 *
 * @author <a href="author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class HCLColorScale {
    
    private float[] lch1;
    private float[] lch2;
    private float cpow;
    private float lpow;
    
    public HCLColorScale(Color c1, Color c2, float cpow, float lpow) {
        lch1 = Color.RGBtopolarLUV(c1);
        lch2 = Color.RGBtopolarLUV(c2);
        this.cpow = cpow;
        this.lpow = lpow;
        // modulate c1's hue according to its chroma and c2's hue
        lch1[2] = lch1[2] + (lch2[2] - lch1[2]) * (float) Math.pow((100f - lch1[1]) / 100f, 2.0f);
    }
    
    public Color getColor(float value) {
        return Color.polarLUVtoRGB(
                lch1[0] + (lch2[0] - lch1[0]) * (float) Math.pow(value, lpow),
                lch1[1] + (lch2[1] - lch1[1]) * (float) Math.pow(value, cpow),
                lch1[2] + (lch2[2] - lch1[2]) * value);
    }
    
}
