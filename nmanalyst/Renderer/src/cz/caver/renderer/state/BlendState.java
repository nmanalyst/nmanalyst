package cz.caver.renderer.state;

import com.caversoft.color.Color;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.Objects;
import com.jogamp.opengl.GL2GL3;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class BlendState extends CapabilityState {
    
    private int equationRgb;
    private int equationAlpha;
    private int srcRgb;
    private int dstRgb;
    private int srcAlpha;
    private int dstAlpha;
    private Color color;
    
    public BlendState(GL2GL3 gl) {
        super("Blending", gl, GL2GL3.GL_BLEND);
        
        IntBuffer ibuf = IntBuffer.allocate(1);
        
        gl.glGetIntegerv(GL2GL3.GL_BLEND_EQUATION_RGB, ibuf);
        equationRgb = ibuf.get(0);
        gl.glGetIntegerv(GL2GL3.GL_BLEND_EQUATION_ALPHA, ibuf);
        equationAlpha = ibuf.get(0);
        
        gl.glGetIntegerv(GL2GL3.GL_BLEND_SRC_RGB, ibuf);
        srcRgb = ibuf.get(0);
        gl.glGetIntegerv(GL2GL3.GL_BLEND_DST_RGB, ibuf);
        dstRgb = ibuf.get(0);
        
        gl.glGetIntegerv(GL2GL3.GL_BLEND_SRC_ALPHA, ibuf);
        srcAlpha = ibuf.get(0);
        gl.glGetIntegerv(GL2GL3.GL_BLEND_DST_ALPHA, ibuf);
        dstAlpha = ibuf.get(0);
        
        FloatBuffer fbuf = FloatBuffer.allocate(4);
        
        gl.glGetFloatv(GL2GL3.GL_BLEND_COLOR, fbuf);
        color = new Color(fbuf.array());
    }

    public BlendState(BlendState state) {
        super(state);
        equationRgb = state.equationRgb;
        equationAlpha = state.equationAlpha;
        srcRgb = state.srcRgb;
        dstRgb = state.dstRgb;
        srcAlpha = state.srcAlpha;
        dstAlpha = state.dstAlpha;
        color = state.color;
    }

    public int getEquationRgb() {
        return equationRgb;
    }

    public int getEquationAlpha() {
        return equationAlpha;
    }

    public int getSrcRgb() {
        return srcRgb;
    }

    public int getDstRgb() {
        return dstRgb;
    }

    public int getSrcAlpha() {
        return srcAlpha;
    }

    public int getDstAlpha() {
        return dstAlpha;
    }

    public Color getColor() {
        return color;
    }

    public void set(GL2GL3 gl, BlendState state) {
        super.set(gl, state);
        if (equationRgb != state.equationRgb || equationAlpha != state.equationAlpha) {
            setEquationSeparate(gl, state.equationRgb, state.equationAlpha);
        }
        if (srcRgb != state.srcRgb || dstRgb != state.dstRgb
                || srcAlpha != state.srcAlpha || dstAlpha != state.dstAlpha) {
            setFuncSeparate(gl, state.srcRgb, state.dstRgb, state.srcAlpha, state.dstAlpha);
        }
        if (!Objects.equals(color, state.color)) {
            color = state.color;
            gl.glBlendColor(color.getR(), color.getG(), color.getB(), color.getA());
        }
    }
    
    public void setEquation(GL2GL3 gl, int equation) {
        setEquationSeparate(gl, equation, equation);
    }
    
    public void setEquationSeparate(GL2GL3 gl, int rgbEquation, int alphaEquation) {
        this.equationRgb = rgbEquation;
        this.equationAlpha = alphaEquation;
        gl.glBlendEquationSeparate(rgbEquation, alphaEquation);
    }

    public void setFunc(GL2GL3 gl, int srcFactor, int dstFactor) {
        setFuncSeparate(gl, srcFactor, dstFactor, srcFactor, dstFactor);
    }
    
    public void setFuncSeparate(GL2GL3 gl, int srcRgb, int dstRgb, int srcAlpha, int dstAlpha) {
        this.srcRgb = srcRgb;
        this.dstRgb = dstRgb;
        this.srcAlpha = srcAlpha;
        this.dstAlpha = dstAlpha;
        gl.glBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
    }
    
    @Override
    public int hashCode() {
        int hash = super.hashCode();
        hash = 79 * hash + this.equationRgb;
        hash = 79 * hash + this.equationAlpha;
        hash = 79 * hash + this.srcRgb;
        hash = 79 * hash + this.dstRgb;
        hash = 79 * hash + this.srcAlpha;
        hash = 79 * hash + this.dstAlpha;
        hash = 79 * hash + Objects.hashCode(this.color);
        return hash;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        if (!super.equals(obj)) {
            return false;
        }
        final BlendState other = (BlendState) obj;
        if (this.equationRgb != other.equationRgb) {
            return false;
        }
        if (this.equationAlpha != other.equationAlpha) {
            return false;
        }
        if (this.srcRgb != other.srcRgb) {
            return false;
        }
        if (this.dstRgb != other.dstRgb) {
            return false;
        }
        if (this.srcAlpha != other.srcAlpha) {
            return false;
        }
        if (this.dstAlpha != other.dstAlpha) {
            return false;
        }
        if (!Objects.equals(this.color, other.color)) {
            return false;
        }
        return true;
    }
    
    @Override
    public BlendState clone() {
        return (BlendState) super.clone();
    }
    
}
