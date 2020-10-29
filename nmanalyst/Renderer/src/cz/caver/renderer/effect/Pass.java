package cz.caver.renderer.effect;

import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLUniformManager;
import java.util.Collections;
import java.util.Set;
import com.jogamp.opengl.GL2GL3;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class Pass {
    
    private GLSLProgram program;
    private Set<GLState> states = Collections.emptySet();

    public Pass(GLSLProgram program) {
        this.program = program;
    }
    
    public Pass(GLSLProgram program, Set<GLState> states) {
        this.program = program;
        this.states = states;
    }

    public GLSLProgram getProgram() {
        return program;
    }
    
    public void prepareRendering(GL2GL3 gl) {
        for (GLState state : states) {
            state.set(gl);
        }
        program.use();
        GLSLUniformManager.getInstance().setGlobalUniforms(gl, program);
    }
    
}