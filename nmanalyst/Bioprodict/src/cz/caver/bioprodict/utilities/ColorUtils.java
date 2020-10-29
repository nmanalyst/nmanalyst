/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.bioprodict.utilities;

import java.awt.Color;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @see http://stackoverflow.com/questions/4414673/android-color-between-two-colors-based-on-percentage
 */
public class ColorUtils {

    private static class Yuv {
        public float y;
        public float u;
        public float v;

        public Yuv(Color c) {
            int r = c.getRed();
            int g = c.getGreen();
            int b = c.getBlue();
            this.y = 0.299f * r + 0.587f * g + 0.114f * b;
            this.u = (b - y) * 0.493f;
            this.v = (r - y) * 0.877f;
        }
    }

    public static Color interpolateColor(Color color0, Color color1, float p) {
        Yuv c0 = new Yuv(color0);
        Yuv c1 = new Yuv(color1);
        float y = ave(c0.y, c1.y, p);
        float u = ave(c0.u, c1.u, p);
        float v = ave(c0.v, c1.v, p);

        int b = (int) Math.max(0, y + u / 0.493f);
        int r = (int) Math.max(0, y + v / 0.877f);
        int g = (int) Math.max(0, 1.7f * y - 0.509f * r - 0.194f * b);

        return new Color(r, g, b);
    }

    private static float ave(float src, float dst, float p) {
        return src + Math.round(p * (dst - src));
    }
}
