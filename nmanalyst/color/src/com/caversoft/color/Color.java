package com.caversoft.color;

import com.caversoft.core.math.utilities.MathUtilities;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.lang.reflect.Field;
import java.util.Random;
import javax.vecmath.Vector3f;

/**
 * Color definition for CAVER Analyst. The values are specified in the range
 * (0.0 - 1.0). TODO: Why this is not extending the java.awt.Color?
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author07@nmanalyst.invalid">Ondřej Strnad</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@WorkspaceType(uuid = "0915704c-272e-4b23-bf59-6b2b81658fc3", fieldOrder = {"r", "g", "b", "a"})
public final class Color {

    /**
     * The java class black color.
     */
    public static final java.awt.Color black = java.awt.Color.BLACK;
    /**
     * The java class white color.
     */
    public static final java.awt.Color white = java.awt.Color.WHITE;
    /**
     * The java class gray color.
     */
    public static final java.awt.Color gray = java.awt.Color.GRAY;
    /**
     * The java class red color.
     */
    public static final java.awt.Color red = java.awt.Color.RED;
    /**
     * The java class green color.
     */
    public static final java.awt.Color green = java.awt.Color.GREEN;
    /**
     * The java class yellow color.
     */
    public static final java.awt.Color yellow = java.awt.Color.YELLOW;
    /**
     * The default Analyst color - gray.
     */
    public static final Color DEFAULT_COLOR = new Color(0.5f, 0.5f, 0.5f);
    /**
     * The black color.
     */
    public static final Color BLACK = new Color(java.awt.Color.BLACK);
    /**
     * The white color.
     */
    public static final Color WHITE = new Color(java.awt.Color.WHITE);
    /**
     * The gray color.
     */
    public static final Color GRAY = new Color(java.awt.Color.GRAY);
    /**
     * The red color.
     */
    public static final Color RED = new Color(java.awt.Color.RED);
    /**
     * The orange color.
     */
    public static final Color ORANGE = new Color(java.awt.Color.ORANGE);
    /**
     * The green color.
     */
    public static final Color GREEN = new Color(java.awt.Color.GREEN);
    /**
     * The blue color.
     */
    public static final Color BLUE = new Color(java.awt.Color.BLUE);
    /**
     * The yellow color.
     */
    public static final Color YELLOW = new Color(java.awt.Color.YELLOW);
    /**
     * Original CAVER dark blue color.
     */
    public static final java.awt.Color CAVER_DARK_BLUE = new java.awt.Color(34, 83, 120);
    /**
     * Original CAVER light blue color.
     */
    public static final java.awt.Color CAVER_LIGHT_BLUE = new java.awt.Color(103, 161, 181);
    /**
     * Original CAVER orange color.
     */
    public static final java.awt.Color CAVER_ORANGE = new java.awt.Color(249, 127, 0);
    /**
     * The light blue background color used in GUI.
     */
    public static final java.awt.Color LIGHT_BLUE_BACKGROUND = new java.awt.Color(242, 249, 252);
    /**
     * The light blue background color used in GUI.
     */
    public static final java.awt.Color DARK_BLUE_BACKGROUND = new java.awt.Color(215, 233, 242);
    /**
     * The light orange background color used in GUI.
     */
    public static final java.awt.Color LIGHT_ORANGE_BACKGROUND = new java.awt.Color(254, 220, 185);
    /**
     * The light gray color used in GUI.
     */
    public static final java.awt.Color LIGHT_GRAY = new java.awt.Color(240, 240, 240);
    /**
     * The medium gray color used in GUI.
     */
    public static final java.awt.Color MEDIUM_GRAY = new java.awt.Color(210, 210, 210);
    /**
     * The dark gray color used in GUI.
     */
    public static final java.awt.Color DARK_GRAY = new java.awt.Color(112, 112, 112);
    /**
     * The red channel. A float value in the range (0.0 - 1.0).
     */
    @XStreamAlias("r")
    private float r;
    /**
     * The green channel. A float value in the range (0.0 - 1.0).
     */
    @XStreamAlias("g")
    private float g;
    /**
     * The blue channel. A float value in the range (0.0 - 1.0).
     */
    @XStreamAlias("b")
    private float b;
    /**
     * The alpha channel. A float value in the range (0.0 - 1.0).
     */
    @XStreamAlias("a")
    private float a;

    /**
     * Generates random pastel color.
     *
     * @return random pastel color
     */
    public static Color randomPastel() {
        Random random = new Random();

        float hue = random.nextFloat();
        float saturation = random.nextFloat();
        float brightness = 0.7f;

        return Color.getHSBColor(hue, saturation, brightness);
    }

    /**
     * Generates a contrast color.
     * http://stackoverflow.com/questions/1855884/determine-font-color-based-on-background-color
     *
     * @param color background color
     * @return contrast color (black or white)
     */
    public static Color contrast(Color color) {
        // counting the perceptive luminance - human eye favors green color... 
        float a = 1f - (0.299f * color.r + 0.587f * color.g + 0.114f * color.b) / 255f;
        return (a < 0.5f) ? BLACK : WHITE;
    }

    /**
     * Generates a random bright color.
     * http://stackoverflow.com/questions/36665624/how-to-generate-random-bright-color
     *
     * @return random bright color
     */
    public static Color randomBright() {
        final float MIN_BRIGHTNESS = 0.9f;

        Random random = new Random();
        float h = random.nextFloat();
        float s = 1f;
        float b = MIN_BRIGHTNESS + ((1f - MIN_BRIGHTNESS) * random.nextFloat());

        return Color.getHSBColor(h, s, b);
    }

    /**
     * Constructs a random opaque Color.
     */
    public Color() {
        Random rand = new Random();
        setColor(rand.nextFloat(), rand.nextFloat(), rand.nextFloat());
    }

    /**
     * Constructs a Color with values specified by a java.awt.Color object.
     *
     * @param color the java.awt.Color to be converted to Color
     */
    public Color(java.awt.Color color) {
        setColor(color);
    }

    /**
     * Constructs an opaque Color with values by a Vector3f. The vector values
     * should be in the range (0.0 - 1.0).
     *
     * @param color the Vector3f to be converted to Color
     */
    public Color(Vector3f color) {
        setColor(color);
    }

    /**
     * Constructs either opaque or transparent Color with values specified by an
     * array of floats. The array values should be in the range (0.0 - 1.0).
     *
     * @param color the array of floats to be converted to Color
     */
    public Color(float[] color) {
        if (color.length >= 4) {
            setColor(color[0], color[1], color[2], color[3]);
        } else if (color.length >= 3) {
            setColor(color[0], color[1], color[2]);
        } else {
            assert false : "The size of given field has to be either 3 or 4.";
        }
    }

    /**
     * Creates an opaque Color object with the specified red, green, and blue
     * values in the range (0.0 - 1.0).
     *
     * @param r the red channel
     * @param g the green channel
     * @param b the blue channel
     */
    public Color(float r, float g, float b) {
        setColor(r, g, b);
    }

    /**
     * Creates an transparent Color object with the specified red, green, blue
     * and alpha values in the range (0.0 - 1.0).
     *
     * @param r the red channel
     * @param g the green channel
     * @param b the blue channel
     * @param a the alpha channel
     */
    public Color(float r, float g, float b, float a) {
        setColor(r, g, b, a);
    }

    /**
     * Creates an opaque Color object with the specified red, green, and blue
     * values in the range (0 - 255).
     *
     * @param r the red channel
     * @param g the green channel
     * @param b the blue channel
     */
    public Color(int r, int g, int b) {
        setColor(r, g, b);
    }
    
     /**
     * Creates an transparent Color object with the specified red, green, blue
     * and alpha values in the range (0.0 - 1.0).
     *
     * @param r the red channel
     * @param g the green channel
     * @param b the blue channel
     * @param a the alpha channel
     */
    
     /**
     * Creates an transparent Color object with the specified red, green, blue, and alpha
     * values in the range (0 - 255).
     *
     * @param r the red channel
     * @param g the green channel
     * @param b the blue channel
     * @param a the alpha channel
     */
    public Color(int r, int g, int b, int a) {
        setColor(r, g, b, a);
    }

    /**
     * Constructs Color with values specified by another Color object.
     *
     * @param other the Color object to be copied
     */
    public Color(Color other) {
        this.r = other.r;
        this.g = other.g;
        this.b = other.b;
        this.a = other.a;
    }

    /**
     * Constructs Color with values specified by a String parameter.
     *
     * The string can have following formating: HTML like - #rrggbb; byte like -
     * (r|red)=x, (g|green)=y, (b|blue)=z; [float,float,float]; [int,int,int];
     * or use known names.
     *
     * Note that in case that parsing or specified string fails the color with
     * values (-1,-1,-1) might be created.
     *
     * @todo Test if the value (-1,-1,-1) is returned for all possible cases in
     * which parsing fails.
     *
     * @param str the String to be converted to an Color
     *
     * @throws NumberFormatException if {@code str} does not contain a parsable
     * number
     * @throws IllegalArgumentException if {@code str} contains unknown color
     * name
     */
    public Color(String str) throws NumberFormatException, IllegalArgumentException {
        if (str.startsWith("#")) {
            str = str.substring(1);
            setColor(new java.awt.Color(Integer.parseInt(str, 16)));
        } else if (str.contains("=")) {
            int rr = 0;
            int gg = 0;
            int bb = 0;

            String[] comps = str.replace(" ", "").split(",");

            for (String comp : comps) {
                if (comp.startsWith("red=") || comp.startsWith("r=")) {
                    rr = Integer.parseInt(comp.replace("red=", "").replace("r=", ""));
                } else if (comp.startsWith("green=") || comp.startsWith("g=")) {
                    gg = Integer.parseInt(comp.replace("green=", "").replace("g=", ""));
                } else if (comp.startsWith("blue=") || comp.startsWith("b=")) {
                    bb = Integer.parseInt(comp.replace("blue=", "").replace("b=", ""));
                }
            }

            setColor(rr, gg, bb);
        } else if (str.startsWith("[") && str.endsWith("]") && str.contains(",")) {
            str = str.replace("[", "").replace("]", "").replace(" ", "");

            String comps[] = str.split(",");

            int rr, gg, bb;

            if (str.contains(".")) { // floats [0.2,0.6,0]
                rr = (int) (Float.parseFloat(comps[0]) * 255);
                gg = (int) (Float.parseFloat(comps[1]) * 255);
                bb = (int) (Float.parseFloat(comps[2]) * 255);
            } else { // ints [128, 64, 12]
                rr = Integer.parseInt(comps[0]);
                gg = Integer.parseInt(comps[1]);
                bb = Integer.parseInt(comps[2]);
            }

            setColor(rr, gg, bb);
        } else {
            // decode color using reflection 
            try {
                Field field = java.awt.Color.class.getField(str);
                java.awt.Color color = (java.awt.Color) field.get(null);
                setColor(color);
            } catch (NoSuchFieldException | SecurityException | IllegalArgumentException | IllegalAccessException ex) {
                // not defined
                throw new IllegalArgumentException("unknown color name " + str);
            }
        }
    }

    /**
     * Returns the red channel in the range (0.0 - 1.0).
     *
     * @return the red component
     *
     */
    public float getR() {
        return r;
    }

    /**
     * Returns the green channel in the range (0.0 - 1.0).
     *
     * @return the green component
     *
     */
    public float getG() {
        return g;
    }

    /**
     * Returns the blue channel in the range (0.0 - 1.0).
     *
     * @return the blue channel
     */
    public float getB() {
        return b;
    }

    /**
     * Returns the alpha channel in the range (0.0 - 1.0).
     *
     * @return the alpha channel
     */
    public float getA() {
        return a;
    }

    /**
     * Returns the red channel in the range (0 - 255).
     *
     * @return the red channel
     */
    public int getRed() {
        return Math.round(r * 255);
    }

    /**
     * Returns the green channel in the range (0 - 255).
     *
     * @return the green channel
     */
    public int getGreen() {
        return Math.round(g * 255);
    }

    /**
     * Returns the blue channel in the range (0 - 255).
     *
     * @return the blue channel
     */
    public int getBlue() {
        return Math.round(b * 255);
    }

    /**
     * Returns the alpha channel in the range (0 - 255).
     *
     * @return the alpha channel
     */
    public int getAlpha() {
        return Math.round(a * 255);
    }

    /**
     * Changes color to a transparent color with specified red, green, blue and
     * alpha values in the range (0.0 - 1.0).
     *
     * @param r the red channel
     * @param g the green channel
     * @param b the blue channel
     * @param a the alpha channel
     */
    private void setColor(float r, float g, float b, float a) {
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = a;
    }

    /**
     * Changes color to a opaque color with specified red, green and blue values
     * in the range (0.0 - 1.0). Note that the alpha channel will be set to 1.0f
     *
     * @param r the red channel
     * @param g the green channel
     * @param b the blue channel
     */
    private void setColor(float r, float g, float b) {
        setColor(r, g, b, 1f);
    }

    /**
     * Changes color to a transparent color with specified red, green, blue and
     * alpha values in the range (0 - 255).
     *
     * @param r the red channel
     * @param g the green channel
     * @param b the blue channel
     * @param a the alpha channel
     */
    private void setColor(int r, int g, int b, int a) {
        this.r = r / 255f;
        this.g = g / 255f;
        this.b = b / 255f;
        this.a = a / 255f;
    }

    /**
     * Changes color to a opaque color with specified red, green and blue values
     * in the range (0 - 255). Note that the alpha channel will be set to 255
     *
     * @param r the red channel
     * @param g the green channel
     * @param b the blue channel
     */
    private void setColor(int r, int g, int b) {
        setColor(r, g, b, 255);
    }

    /**
     * Changes color to a color with values specified by a java.awtColor object.
     *
     * @param r the red channel
     * @param g the green channel
     * @param b the blue channel
     */
    private void setColor(java.awt.Color color) {
        setColor(color.getRed(), color.getGreen(), color.getBlue(), color.getAlpha());
    }

    /**
     * Changes color to an opaque color with values specified by a Vector3f.
     *
     * @param r the red channel
     * @param g the green channel
     * @param b the blue channel
     */
    private void setColor(Vector3f color) {
        setColor(color.x, color.y, color.z);
    }

    /**
     * Returns a Vector3f representation of this Color.
     *
     * @return the Vector3f representation of this Color
     */
    public Vector3f toVector() {
        return new Vector3f(r, g, b);
    }

    /**
     * Returns an float array representation of this Color. The returned array
     * contains only red, green and blue channels.
     *
     * @return the array representation of this Color
     */
    public float[] toArray() {
        float[] array = new float[3];
        array[0] = r;
        array[1] = r;
        array[2] = r;
        return array;
    }

    /**
     * Returns a java.awt.Color representation of this Color.
     *
     * @return the java.awt.Color representation of this Color
     */
    public java.awt.Color toColor() {
        return new java.awt.Color(r, g, b, a);
    }

    /**
     * Computes an average of two colors specified by parameters.
     *
     * @param c1 the first color
     * @param c2 the second color
     * @return the average of two specified colors
     */
    public static Color average(Color c1, Color c2) {
        return new Color((c1.r + c2.r) / 2, (c1.g + c2.g) / 2, (c1.b + c2.b) / 2);
    }

    /**
     * Computes an interpolation between two specified colors based on given
     * ratio. The ratio should be defined in the range (0.0 - 1.0). If the ratio
     * equals 0 the returned color corresponds to the c1. Similarly if the ratio
     * equals 1 the returned color corresponds to the c2.
     *
     * @param c1 the first color
     * @param c2 the second color
     * @param ratio the ratio between the two colors
     * @return the interpolation of two specified colors
     */
    public static Color interpolate(Color c1, Color c2, float ratio) {
        return new Color(
                Math.max(0, c2.r * ratio + c1.r * (1f - ratio)),
                Math.max(0, c2.g * ratio + c1.g * (1f - ratio)),
                Math.max(0, c2.b * ratio + c1.b * (1f - ratio))
        );
    }

    /**
     * Adds specified values in the range (0.0 - 1.0) to the red, green and blue
     * channels respectively.
     *
     * @param r the value to be added to the red channel
     * @param g the value to be added to the green channel
     * @param b the value to be added to the blue channel
     * @return the resulted color
     */
    public Color add(float r, float g, float b) {
        return new Color(this.r + r,
                this.g + g,
                this.b + b);
    }

    /* Adds specified values in the range (0.0 - 1.0) to the red, green, blue and alpha channels respectively.
     *
     * @param r the value to be added to the red channel
     * @param g the value to be added to the green channel
     * @param b the value to be added to the blue channel
     * @param a the value to be added to the alpha channel
     * @return the resulted color after addition
     */
    public Color add(float r, float g, float b, float a) {
        return new Color(this.r + r,
                this.g + g,
                this.b + b,
                this.a + a);
    }

    /**
     * Adds specified values in the range (0 - 255) to the red, green and blue
     * channels respectively.
     *
     * @param r the value to be added to the red channel
     * @param g the value to be added to the green channel
     * @param b the value to be added to the blue channel
     * @return the resulted color after addition
     */
    public Color add(int r, int g, int b) {
        return new Color(this.r + (r / 255f),
                this.g + (g / 255f),
                this.b + (b / 255f));
    }

    /**
     * Adds specified value in the range (0.0 - 1.0) to a given color. The value
     * is added only to the red, green and blue channels respectively.
     *
     * @param color the base color to which the value will be added
     * @param add the value which should be added
     * @return the resulted color after addition
     */
    public static Color addColor(Color color, float add) {
        return new Color(Math.min(color.r + add, 1f),
                Math.min(color.g + add, 1f),
                Math.min(color.b + add, 1f));
    }

    /**
     * Computes Pythagorean distance between two given colors.
     *
     * @param color1 the first color
     * @param color2 the second color
     * @return Pythagorean distance between given colors
     */
    public static int pythDist(Color color1, Color color2) {
        return (int) Math.round(Math.sqrt(pythDistSquared(color1, color2)));
    }

    /**
     * Computes Pythagorean distance squared between two given colors.
     *
     * @param c1 the first color
     * @param c2 the second color
     * @return Squared Pythagorean distance between given colors
     */
    public static int pythDistSquared(Color c1, Color c2) {
        int rd, gd, bd;
        rd = c1.getRed() - c2.getRed();
        gd = c1.getGreen() - c2.getGreen();
        bd = c1.getBlue() - c2.getBlue();
        return rd * rd + gd * gd + bd * bd;
    }

    /**
     * Determines whether two specified colors are close or not in color space.
     *
     * @param c1 the first color
     * @param c2 the second color
     * @return TRUE if the colors are closed to each other; FALSE otherwise
     */
    public static boolean areCloseColors(Color c1, Color c2) {
        float[] c1hsv = new float[3];
        java.awt.Color.RGBtoHSB(c1.getRed(), c1.getGreen(), c1.getBlue(), c1hsv);

        float[] c2hsv = new float[3];
        java.awt.Color.RGBtoHSB(c2.getRed(), c2.getGreen(), c2.getBlue(), c2hsv);

        int dist = pythDistSquared(new Color(c1hsv), new Color(c2hsv)); // VectorUtilities.distance(new Vector3f(c1hsv), new Vector3f(c2hsv));

        return dist < 10000; // MAGIC constant
    }

    public static Color invert(Color c) {
        return new Color(1.0f - c.r, 1.0f - c.g, 1.0f - c.b);
    }

    /**
     * Converts the components of a color, as specified by the HSB model, to an
     * equivalent set of values for the default RGB model.
     *
     * @param hue the hue component of the color
     * @param saturation the saturation of the color
     * @param brightness the brightness of the color
     * @return new instance of Color based on HSB values
     */
    public static Color getHSBColor(float hue, float saturation, float brightness) {
        return new Color(new java.awt.Color(java.awt.Color.HSBtoRGB(hue, saturation, brightness)));
    }

    /**
     * Convert HSL values to a RGB Color.
     *
     * @param hue the hue specified as degrees in the range (0 - 360).
     * @param saturation the saturation specified as a percentage in the range
     * (1 - 100).
     * @param lightness luminance specified as a percentage in the range (1 -
     * 100).
     *
     * @return the RGB Color object
     * @throws IllegalArgumentException if the saturation or lightness is
     * outside of the expected raged.
     * @see http://www.camick.com/java/source/HSLColor.java
     */
    public static Color getHSLColor(float hue, float saturation, float lightness) throws IllegalArgumentException {
        if (saturation < 0.0f || saturation > 100.0f) {
            throw new IllegalArgumentException("The saturation is outside of the expected range.");
        }
        if (lightness < 0.0f || lightness > 100.0f) {
            throw new IllegalArgumentException("The lightness is outside of the expected range.");
        }

        // formula needs all values between 0 - 1.
        hue = hue % 360.0f;
        hue /= 360f;
        saturation /= 100f;
        lightness /= 100f;

        float q = 0;
        if (lightness < 0.5f) {
            q = lightness * (1 + saturation);
        } else {
            q = (lightness + saturation) - (saturation * lightness);
        }

        float p = 2.0f * lightness - q;

        float r = Math.max(0, hueToRGB(p, q, hue + (1.0f / 3.0f)));
        float g = Math.max(0, hueToRGB(p, q, hue));
        float b = Math.max(0, hueToRGB(p, q, hue - (1.0f / 3.0f)));

        r = Math.min(r, 1.0f);
        g = Math.min(g, 1.0f);
        b = Math.min(b, 1.0f);

        return new Color(r, g, b);
    }

    private static float hueToRGB(float p, float q, float h) {
        if (h < 0.0f) {
            h += 1.0f;
        }
        if (h > 1.0f) {
            h -= 1.0f;
        }

        if (6.0f * h < 1.0f) {
            return p + ((q - p) * 6.0f * h);
        } else if (2.0f * h < 1.0f) {
            return q;
        } else if (3.0f * h < 2.0f) {
            return p + ((q - p) * 6.0f * ((2.0f / 3.0f) - h));   
        } else {
            return p;
        }
    }

    /**
     * Returns a string representation of this Color.
     *
     * @return the string representation of this Color
     */
    public static Color[] sequentialHCL(int n, float h1, float h2, float c1, float c2, float l1, float l2, float power1, float power2) {
        Color[] colors = new Color[n];
        
        for (int i = 0; i < n; i++) {
            float ratio = 1f - i / (float) (n - 1); // sequence [1.0, ..., 0.0]
            colors[i] = polarLUVtoRGB(
                    l2 - (l2 - l1) * (float) Math.pow(ratio, power2),
                    c2 - (c2 - c1) * (float) Math.pow(ratio, power1),
                    h2 - (h2 - h1) * ratio);
        }
        
        return colors;
    }
    
    /**
     * Generates a divergent color palette using HCL color space, see
     * <a href="http://www.hclwizard.org/">HCL wizard</a>. Generated colors are
     * encoded using sRGB color space. The implementation was taken from R's
     * <a href="https://cran.rstudio.com/web/packages/colorspace/index.html">
     * colorspace-1.3.2</a> package.
     * 
     * @param n
     * @param h1
     * @param h2
     * @param c
     * @param l1
     * @param l2
     * @param power
     * @return 
     */
    public static Color[] divergeHCL(int n, float h1, float h2, float c, float l1, float l2, float power) {
        Color[] colors = new Color[n];
        
        for (int i = 0; i < n; i++) {
            float ratio = - (2f * i / (n - 1) -1f); // sequence [1.0, ..., -1.0]
            colors[i] = polarLUVtoRGB(
                    l2 - (l2 - l1) * (float) Math.pow(Math.abs(ratio), power),
                    c * (float) Math.pow(Math.abs(ratio), power),
                    ratio > 0 ? h1 : h2);
        }
        
        return colors;
    }
    
    public static float[] RGBtopolarLUV(Color color) {
        // use D65 by default
	float Xn =  95.047f;
	float Yn = 100.000f;
	float Zn = 108.883f;
        
        float[] XYZ = new float[3];
        float[] LUV = new float[3];
        float[] lch = new float[3];
        sRGBtoXYZ(color.r, color.g, color.b, XYZ, Yn);
        XYZtoLUV(XYZ[0], XYZ[1], XYZ[2], Xn, Yn, Zn, LUV);
        LUVtopolarLUV(LUV[0], LUV[1], LUV[2], lch);
        
        return lch;
    }
    
    public static Color polarLUVtoRGB(float l, float c, float h) {
        // use D65 by default
	float Xn =  95.047f;
	float Yn = 100.000f;
	float Zn = 108.883f;
        
        float[] LUV = new float[3];
        float[] XYZ = new float[3];
        float[] sRGB = new float[3];
        polarLUVtoLUV(l, c, h, LUV);
        LUVtoXYZ(LUV[0], LUV[1], LUV[2], XYZ, Xn, Yn, Zn);
        XYZtosRGB(XYZ[0], XYZ[1], XYZ[2], Yn, sRGB);
        
        for (int i = 0; i < 3; i++) {
            sRGB[i] = MathUtilities.clamp(sRGB[i], 0f, 1f);
        }
        
        return new Color(sRGB[0], sRGB[1], sRGB[2]);
    }
    
    private static void LUVtopolarLUV(float L, float U, float V, float[] lch) {
        lch[0] = L;
        lch[1] = (float) Math.sqrt(U * U + V * V);
        lch[2] = (float) Math.toDegrees(Math.atan2(V, U));
        while (lch[2] > 360f) lch[2] -= 360f;
        while (lch[2] < 0f) lch[2] += 360f;
    }
    
    private static void polarLUVtoLUV(float l, float c, float h, float[] LUV) {
        h = (float) Math.toRadians(h);
        LUV[0] = l;
        LUV[1] = (float) Math.cos(h) * c;
        LUV[2] = (float) Math.sin(h) * c;
    }
    
    private static void XYZtoLUV(float X, float Y, float Z, float Xn, float Yn, float Zn, float[] LUV) {
        float[] uv = new float[2];
        float[] uvn = new float[2];
        XYZtouv(X, Y, Z, uv);
        XYZtouv(Xn, Yn, Zn, uvn);
        float y = Y / Yn;
        LUV[0] = (y > 0.008856f) ? 116 * (float) Math.pow(y, 1.0 / 3.0) - 16 : 903.3f * y;
        LUV[1] = 13 * LUV[0] * (uv[0] - uvn[0]);
        LUV[2] = 13 * LUV[0] * (uv[1] - uvn[1]);
    }
    
    private static void LUVtoXYZ(float L, float U, float V, float[] XYZ, float Xn, float Yn, float Zn) {
        float u, v;
        if (L <= 0 && U == 0 && V == 0) {
            XYZ[0] = 0;
            XYZ[1] = 0;
            XYZ[2] = 0;
        } else {
            XYZ[1] = Yn * ((L > 7.999592f) ? (float) Math.pow((L + 16) / 116, 3) : L / 903.3f);
            float[] uvn = new float[2];
            XYZtouv(Xn, Yn, Zn, uvn);
            u = U / (13 * L) + uvn[0];
            v = V / (13 * L) + uvn[1];
            XYZ[0] = 9.0f * XYZ[1] * u / (4 * v);
            XYZ[2] = - XYZ[0] / 3 - 5 * XYZ[1] + 3 * XYZ[1] / v;
        }
    }
    
    private static void XYZtouv(float X, float Y, float Z, float[] uv) {
        float t, x, y;
        t = X + Y + Z;
        x = X / t;
        y = Y / t;
        uv[0] = 2 * x / (6 * y - x + 1.5f);
        uv[1] = 4.5f * y / (6 * y - x + 1.5f);
    }
    
    private static void sRGBtoXYZ(float R, float G, float B, float[] XYZ, float YN) {
        float r, g, b;
        r = ftrans(R, 2.4f);
        g = ftrans(G, 2.4f);
        b = ftrans(B, 2.4f);
        XYZ[0] = YN * (0.412453f * r + 0.357580f * g + 0.180423f * b);
        XYZ[1] = YN * (0.212671f * r + 0.715160f * g + 0.072169f * b);
        XYZ[2] = YN * (0.019334f * r + 0.119193f * g + 0.950227f * b);
    }
    
    private static void XYZtosRGB(float X, float Y, float Z, float YN, float[] sRGB) {
        sRGB[0] = gtrans(( 3.240479f * X - 1.537150f * Y - 0.498535f * Z) / YN, 2.4f);
        sRGB[1] = gtrans((-0.969256f * X + 1.875992f * Y + 0.041556f * Z) / YN, 2.4f);
        sRGB[2] = gtrans(( 0.055648f * X - 0.204043f * Y + 1.057311f * Z) / YN, 2.4f);
    }
    
    private static float ftrans(float u, float gamma) {
        if (u > 0.03928f) {
            return (float) Math.pow((u + 0.055) / 1.055, gamma);
        } else {
            return u / 12.92f;
        }
    }
    
    private static float gtrans(float u, float gamma) {
        if (u > 0.00304f) {
            return 1.055f * (float) Math.pow(u, (1 / gamma)) - 0.055f;
        } else {
            return 12.92f * u;
        }
    }
    
    @Override
    public String toString() {
        return "Color{" + "r=" + (int) (r * 255) + ", g=" + (int) (g * 255) + ", b=" + (int) (b * 255) + ", a=" + (int) (a * 255) + '}';
    }

    /**
     * Determines whether another object is equal to this Color.
     *
     * @param obj the object to test for equality with this Color
     * @return TRUE if the objects are the same; FALSE otherwise
     */
    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final Color other = (Color) obj;
        if (Float.floatToIntBits(this.r) != Float.floatToIntBits(other.r)) {
            return false;
        }
        if (Float.floatToIntBits(this.g) != Float.floatToIntBits(other.g)) {
            return false;
        }
        if (Float.floatToIntBits(this.b) != Float.floatToIntBits(other.b)) {
            return false;
        }
        if (Float.floatToIntBits(this.a) != Float.floatToIntBits(other.a)) {
            return false;
        }
        return true;
    }

    /**
     * Computes the hash code for this Color.
     *
     * @return the hash code value for this object
     */
    @Override
    public int hashCode() {
        int hash = 7;
        hash = 23 * hash + Float.floatToIntBits(this.r);
        hash = 23 * hash + Float.floatToIntBits(this.g);
        hash = 23 * hash + Float.floatToIntBits(this.b);
        hash = 23 * hash + Float.floatToIntBits(this.a);
        return hash;
    }
    
}
