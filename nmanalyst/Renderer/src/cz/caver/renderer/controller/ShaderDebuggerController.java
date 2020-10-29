package cz.caver.renderer.controller;

import cz.caver.renderer.glsl.DebugGLSLProgram;
import cz.caver.renderer.glsl.GLSLShader;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.openide.util.lookup.ServiceProvider;

/**
 * Singleton class for controlling structures and related events.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = ShaderDebuggerController.class)
public class ShaderDebuggerController {
    
    /**
     * Debuggable programs.
     */
    private final Set<DebugGLSLProgram> programs;
    /**
     * Debuggable program listeners.
     */
    private final List<ProgramListener> listeners;

    public ShaderDebuggerController() {
        programs = new HashSet<>();
        listeners = new ArrayList<>();
    }

    public Set<DebugGLSLProgram> getAllPrograms() {
        return Collections.unmodifiableSet(programs);
    }

    public void addProgram(DebugGLSLProgram program) {
        programs.add(program);
    }
    
    public void addProgramListener(ProgramListener listener) {
        listeners.add(listener);
    }
    
    public void removeProgramListener(ProgramListener listener) {
        listeners.remove(listener);
    }
    
    public void fireProgramChanged(DebugGLSLProgram program) {
        for (ProgramListener listener : listeners) {
            listener.programChanged(program);
        }
    }
    
    public void saveShader(GLSLShader shader, File file) throws IOException {
        try (FileWriter fw = new FileWriter(file)) {
            fw.write(shader.getSource());
        }
    }
    
}
