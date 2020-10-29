package cz.caver.renderer.util;

import com.jogamp.common.util.VersionNumber;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GL3;
import cz.caver.renderer.glsl.GLSLCommentsLexer;
import java.io.IOException;
import java.io.StringReader;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.vecmath.Matrix3f;
import javax.vecmath.Matrix4f;
import javax.vecmath.Tuple4f;
import org.apache.commons.lang3.StringUtils;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class GLUtils {
    
    private static final GLSLCommentsLexer glslCommentsLexer = new GLSLCommentsLexer();
    private static final Map<Integer, String> framebufferStatusStrings = new HashMap<>();
    
    static {
        framebufferStatusStrings.put(GL.GL_FRAMEBUFFER_COMPLETE, "COMPLETE");
        framebufferStatusStrings.put(GL.GL_FRAMEBUFFER_INCOMPLETE_ATTACHMENT, "INCOMPLETE_ATTACHMENT");
        framebufferStatusStrings.put(GL.GL_FRAMEBUFFER_INCOMPLETE_DIMENSIONS, "INCOMPLETE_DIMENSIONS");
        framebufferStatusStrings.put(GL.GL_FRAMEBUFFER_INCOMPLETE_FORMATS, "INCOMPLETE_FORMATS");
        framebufferStatusStrings.put(GL.GL_FRAMEBUFFER_INCOMPLETE_MISSING_ATTACHMENT, "INCOMPLETE_MISSING_ATTACHMENT");
        framebufferStatusStrings.put(GL.GL_FRAMEBUFFER_INCOMPLETE_MULTISAMPLE, "INCOMPLETE_MULTISAMPLE");
        framebufferStatusStrings.put(GL.GL_FRAMEBUFFER_UNSUPPORTED, "UNSUPPORTED");
        framebufferStatusStrings.put(GL2GL3.GL_FRAMEBUFFER_INCOMPLETE_DRAW_BUFFER, "INCOMPLETE_DRAW_BUFFER");
        framebufferStatusStrings.put(GL2GL3.GL_FRAMEBUFFER_INCOMPLETE_READ_BUFFER, "INCOMPLETE_READ_BUFFER");
        framebufferStatusStrings.put(GL3.GL_FRAMEBUFFER_INCOMPLETE_LAYER_TARGETS, "INCOMPLETE_LAYER_TARGETS");
    }
    
    public static void setCapabilityEnabled(GL2GL3 gl, int capability, boolean enabled) {
        if (enabled) {
            gl.glEnable(capability);
        } else {
            gl.glDisable(capability);
        }
    }
    
    public static void setClientStateEnabled(GL2GL3 gl, int state, boolean enabled) {
        if (enabled) {
            gl.glEnableClientState(state);
        } else {
            gl.glDisableClientState(state);
        }
    }
    
    public static String getFramebufferStatusString(int status) {
        String str = framebufferStatusStrings.get(status);
        if (str == null) {
            str = String.format("UNKNOWN(%d)", status);
        }
        return str;
    }
    
    public static int getGLSLVersion(GL2GL3 gl) {
        VersionNumber vn = gl.getContext().getGLSLVersionNumber();
        return 100 * vn.getMajor() + vn.getMinor();
    }
    
    public static String replaceGLSLCommentsWithSpaces(String source) {
        StringBuilder sb = new StringBuilder(source);
        
        // match comments in the source
        List<Integer> commentIndices = new ArrayList<>();
        glslCommentsLexer.yyreset(new StringReader(source));
        try {
            int token = glslCommentsLexer.yylex();
            while (token != GLSLCommentsLexer.YYEOF) {
                if (token == GLSLCommentsLexer.COMMENT) {
                    commentIndices.add(glslCommentsLexer.getStart());
                    commentIndices.add(glslCommentsLexer.getEnd());
                }
                token = glslCommentsLexer.yylex();
            }
        } catch (IOException ex) {
            // never happens with StringReader
        }
        
        for (int i = commentIndices.size() - 2; i >= 0; i -= 2) {
            int start = commentIndices.get(i);
            int end = commentIndices.get(i+1);
            String spaces = StringUtils.repeat(' ', end - start);
            sb.replace(start, end, spaces);
        }
        
        return sb.toString();
    }
    
    public static float[] asArray(Tuple4f t) {
        return new float[] { t.x, t.y, t.z, t.w };
    }
    
    public static float[] asArray(Tuple4f[] ts) {
        float[] values = new float[ts.length * 4];
        
        for (int i = 0; i < ts.length; i++) {
            values[4 * i]     = ts[i].x;
            values[4 * i + 1] = ts[i].y;
            values[4 * i + 2] = ts[i].z;
            values[4 * i + 3] = ts[i].w;
        }
        
        return values;
    }
    
    /*
     * Matrix data manipulation methods. These will superseed methods of the
     * MatrixConverter class, because they are wrong.
     */
    
    /**
     * Creates a matrix from an array of floats obtained from OpenGL. The is
     * a consecutive array of column vectors (c0, c1, c2, c3) where each column
     * vector is stored as an array of its four components.
     * 
     * @param values
     * @return 
     */
    public static Matrix4f newMatrix4f(float[] values) {
        return new Matrix4f(
                values[0], values[4], values[8],  values[12],
                values[1], values[5], values[9],  values[13],
                values[2], values[6], values[10], values[14],
                values[3], values[7], values[11], values[15]);
    }
    
    /**
     * Stores a matrix in column-major format. The matrix is stored as a consecutive
     * array of column vectors (c0, c1, c2, c3) where each column vector is stored
     * as an array of its four components.
     * 
     * @param m
     * @return 
     */
    public static float[] asArray(Matrix3f m) {
        float[] values = new float[9];
        
        // c0
        values[0] = m.m00;
        values[1] = m.m10;
        values[2] = m.m20;
        
        // c1
        values[3] = m.m01;
        values[4] = m.m11;
        values[5] = m.m21;
        
        // c2
        values[6] = m.m02;
        values[7] = m.m12;
        values[8] = m.m22;
        
        return values;
    }
    
    /**
     * Stores a matrix in column-major format. The matrix is stored as a consecutive
     * array of column vectors (c0, c1, c2, c3) where each column vector is stored
     * as an array of its four components.
     * 
     * @param m
     * @return 
     */
    public static float[] asArray(Matrix4f m) {
        float[] values = new float[16];
        
        // c0
        values[0] = m.m00;
        values[1] = m.m10;
        values[2] = m.m20;
        values[3] = m.m30;
        
        // c1
        values[4] = m.m01;
        values[5] = m.m11;
        values[6] = m.m21;
        values[7] = m.m31;
        
        // c2
        values[8] = m.m02;
        values[9] = m.m12;
        values[10] = m.m22;
        values[11] = m.m32;
        
        // c3
        values[12] = m.m03;
        values[13] = m.m13;
        values[14] = m.m23;
        values[15] = m.m33;
        
        return values;
    }
    
    /**
     * Copies data from buffer but does not increment its pointer.
     * 
     * @param src
     * @param dst 
     */
    public static void copy(FloatBuffer src, float[] dst) {
        for (int i = 0; i < dst.length; i++) {
            dst[i] = src.get(i);
        }
    }
    
}
