package cz.caver.renderer.controller;

import cz.caver.renderer.glsl.DebugGLSLProgram;

/**
 * Debuggable GLSL program listener.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface ProgramListener {

    void programChanged(DebugGLSLProgram program);
    
}
