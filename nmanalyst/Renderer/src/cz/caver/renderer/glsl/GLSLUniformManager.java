package cz.caver.renderer.glsl;

import com.caversoft.clipplane.ClipPlane;
import com.caversoft.clipplane.ClipPlaneManager;
import cz.caver.renderer.FogManager;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.util.GLUtils;
import java.util.HashMap;
import java.util.Map;
import com.jogamp.opengl.GL2GL3;
import java.util.List;
import javax.vecmath.Matrix3f;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * The class defines global uniforms and enables their automatic setting.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@ServiceProvider(service = GLSLUniformManager.class)
public class GLSLUniformManager {
    
    public static enum Uniform {
        
        /*
         * Transformation uniforms
         */
        MODEL_MATRIX("g_ModelMatrix", Float.TYPE, 4, 4),
        MODEL_VIEW_MATRIX("g_ModelViewMatrix", Float.TYPE, 4, 4),
        MODEL_VIEW_PROJECTION_MATRIX("g_ModelViewProjectionMatrix", Float.TYPE, 4, 4),
        VIEW_MATRIX("g_ViewMatrix", Float.TYPE, 4, 4),
        VIEW_PROJECTION_MATRIX("g_ViewProjectionMatrix", Float.TYPE, 4, 4),
        PROJECTION_MATRIX("g_ProjectionMatrix", Float.TYPE, 4, 4),
        NORMAL_MATRIX("g_NormalMatrix", Float.TYPE, 3, 3),
        /*
         * Fog uniforms
         */
        FOG_COLOR("g_Fog.color", Float.TYPE, 4),
        FOG_DENSITY("g_Fog.density", Float.TYPE),
        FOG_START("g_Fog.start", Float.TYPE),
        FOG_END("g_Fog.end", Float.TYPE),
        /*
         * Clipping uniforms
         */
        CLIP_PLANE_COUNT("g_ClipPlaneCount", Integer.TYPE, 1),
        CLIP_PLANES("g_ClipPlanes[0]", 6, Float.TYPE, 4); // TODO make it array
        
        private final String glslName;
        private final Class<?> type;
        private final int components;
        private final int rows;
        private final int columns;
        private final int size;
        
        private static final Map<String, Uniform> uniformsByGLSLName;
        
        static {
            uniformsByGLSLName = new HashMap<>();
            for (Uniform u : Uniform.values()) { // ok, constants are init first
                uniformsByGLSLName.put(u.getGLSLName(), u);
            }
        }
        
        public static Uniform getByGLSLName(String glslName) {
            Uniform uniform = uniformsByGLSLName.get(glslName);
            if (uniform == null) {
                // bug: INTEL HD 3000 array names (GLSL) do not contain brackets
                uniform = uniformsByGLSLName.get(glslName + "[0]");
            }
            return uniform;
        }
        
        private Uniform(String glslName, Class<?> type) {
            this(glslName, type, 1);
        }
        
        private Uniform(String glslName, Class<?> type, int components) {
            this(glslName, 1, type, components);
        }
        
        private Uniform(String glslName, int size, Class<?> type, int components) {
            this.glslName = glslName;
            this.type = type;
            this.components = components;
            this.size = size;
            rows = 0;
            columns = 0;
        }
        
        private Uniform(String glslName, Class<?> type, int rows, int columns) {
            this(glslName, 1, type, rows, columns);
        }
        
        private Uniform(String glslName, int size, Class<?> type, int rows, int columns) {
            this.glslName = glslName;
            this.type = type;
            this.rows = rows;
            this.columns = columns;
            this.size = size;
            components = 0;
        }

        public String getGLSLName() {
            return glslName;
        }

        public Class<?> getType() {
            return type;
        }

        public int getComponents() {
            return components;
        }

        public int getRows() {
            return rows;
        }

        public int getColumns() {
            return columns;
        }

        public int getSize() {
            return size;
        }
        
        public boolean isScalar() {
            return components == 1;
        }
        
        public boolean isVector() {
            return 2 <= components && components <= 4;
        }
        
        public boolean isMatrix() {
            return components == 0;
        }
        
        public boolean isArray() {
            return size > 1;
        }
        
        @Override
        public String toString() {
            return glslName;
        }
        
    }
    
    private final DisplayManager dm = Lookup.getDefault().lookup(DisplayManager.class);
    private final FogManager fm = Lookup.getDefault().lookup(FogManager.class);
    
    /**
     * Transformations that depend on <code>Transformable</code>.
     */
    private Matrix4f modelMatrix = new Matrix4f();
    private Matrix4f modelViewMatrix = new Matrix4f();
    private Matrix4f modelViewProjectionMatrix = new Matrix4f();
    private Matrix3f normalMatrix = new Matrix3f();
    /**
     * Clip planes.
     */
    private int clipPlanesCount = 0;
    private Vector4f[] clipPlanes;
    
    private static GLSLUniformManager instance;

    public GLSLUniformManager() {
        clipPlanes = new Vector4f[ClipPlaneManager.MAX_CLIP_PLANES_PER_STRUCTURE];
        for (int i = 0; i < clipPlanes.length; i++) {
            clipPlanes[i] = new Vector4f();
        }
    }
    
    public static GLSLUniformManager getInstance() {
        if (instance == null) {
            instance = Lookup.getDefault().lookup(GLSLUniformManager.class);
        }
        return instance;
    }
    
    public void setGlobalUniforms(GL2GL3 gl, GLSLProgram program) {
        for (Map.Entry<String, Integer> uniform : program.getUniforms().entrySet()) {
            Uniform autoUniform = Uniform.getByGLSLName(uniform.getKey());
            if (autoUniform != null) {
                int location = uniform.getValue();
                if (autoUniform.isScalar()) {
                    setScalarUniform(gl, location, autoUniform);
                } else if (autoUniform.isVector()) {
                    setVectorUniform(gl, location, autoUniform);
                } else { // autoUniform.isMatrix() == true
                    setMatrixUniform(gl, location, autoUniform);
                }
            }
        }
    }
    
    public void clearModelMatrix() {
        Matrix4f model = new Matrix4f();
        model.setIdentity();
        setModelMatrix(model);
    }

    public Matrix4f getModelMatrix() {
        return modelMatrix;
    }
    
    public void setModelMatrix(Matrix4f modelMatrix) {
        this.modelMatrix.set(modelMatrix);
        
        Camera camera = dm.getCamera(DisplayType.DEFAULT);
        Matrix4f view = new Matrix4f(camera.getMatrix()); // there is V'
        view.transpose();
        Matrix4f proj = camera.getProjectionMatrix2();
        
        modelViewMatrix.set(view);
        modelViewMatrix.mul(modelMatrix);
        
        modelViewProjectionMatrix.set(proj);
        modelViewProjectionMatrix.mul(view);
        modelViewProjectionMatrix.mul(modelMatrix);
        
        modelViewMatrix.getRotationScale(normalMatrix);
        normalMatrix.invert();
        normalMatrix.transpose();
    }

    public Matrix4f getModelViewMatrix() {
        return modelViewMatrix;
    }

    public Matrix4f getModelViewProjectionMatrix() {
        return modelViewProjectionMatrix;
    }
    
    public void setClipPlanes(Matrix4f modelViewInverseTranspose, List<ClipPlane> clipPlanes) {
        clipPlanesCount = 6;
        // bug: INTEL HD 3000 does not honor enabled/disabled state of GL_CLIP_DISTANCEi
        for (int i = 0; i < clipPlanesCount; i++) {
            this.clipPlanes[i].set(0f, 0f, 0f, 0f);
        }
        for (ClipPlane clipPlane : clipPlanes) {
            this.clipPlanes[clipPlane.getId()].set(clipPlane.getEquation());
            if (modelViewInverseTranspose != null) {
                modelViewInverseTranspose.transform(this.clipPlanes[clipPlane.getId()]);
            }
        }
    }
    
    public float getFloatValue(Uniform uniform) {
        switch (uniform) {
            case FOG_DENSITY:
                return fm.getDensity();
            case FOG_START:
                return fm.getStart();
            case FOG_END:
                return fm.getEnd();
        }
        throw new IllegalArgumentException("name. Unknown uniform " + uniform);
    }
    
    public int getIntValue(Uniform uniform) {
        switch (uniform) {
            case CLIP_PLANE_COUNT:
                return clipPlanesCount;
        }
        throw new IllegalArgumentException("name. Unknown uniform " + uniform);
    }
    
    public float[] getFloatValues(Uniform uniform) {
        switch (uniform) {
            /*
             * Transformations
             */
            case MODEL_MATRIX:
                return GLUtils.asArray(modelMatrix);
            case MODEL_VIEW_MATRIX:
                return GLUtils.asArray(modelViewMatrix);
            case MODEL_VIEW_PROJECTION_MATRIX:
                return GLUtils.asArray(modelViewProjectionMatrix);
            case VIEW_MATRIX:
                Camera camera = dm.getCamera(DisplayType.DEFAULT);
                Matrix4f view = new Matrix4f(camera.getMatrix());
                view.transpose();
                return GLUtils.asArray(view);
            case VIEW_PROJECTION_MATRIX:
                camera = dm.getCamera(DisplayType.DEFAULT);
                Matrix4f viewProj = new Matrix4f(camera.getMatrix());
                viewProj.transpose();
                viewProj.mul(camera.getProjectionMatrix2());
                return GLUtils.asArray(viewProj);
            case PROJECTION_MATRIX:
                camera = dm.getCamera(DisplayType.DEFAULT);
                return GLUtils.asArray(camera.getProjectionMatrix2());
            case NORMAL_MATRIX:
                return GLUtils.asArray(normalMatrix);
            /*
             * Fog
             */
            case FOG_COLOR:
                return GLUtils.asArray(fm.getColor());
            /*
             * Clip planes
             */
            case CLIP_PLANES:
                return GLUtils.asArray(clipPlanes);
        }
        throw new IllegalArgumentException("name. Unknown uniform " + uniform);
    }
    
    private void setScalarUniform(GL2GL3 gl, int location, Uniform uniform) {
        if (uniform.type == Integer.TYPE) {
            if (uniform.isArray()) {
                // TODO
            } else {
                int value = getIntValue(uniform);
                gl.glUniform1i(location, value);
            }
        } else if (uniform.type == Float.TYPE) {
            float value = getFloatValue(uniform);
            gl.glUniform1f(location, value);
        }
    }
    
    private void setVectorUniform(GL2GL3 gl, int location, Uniform uniform) {
        float[] values = getFloatValues(uniform);
        switch (uniform.components) {
            case 1:
                gl.glUniform1fv(location, uniform.size, values, 0);
                break;
            case 2:
                gl.glUniform2fv(location, uniform.size, values, 0);
                break;
            case 3:
                gl.glUniform3fv(location, uniform.size, values, 0);
                break;
            case 4:
                gl.glUniform4fv(location, uniform.size, values, 0);
                break;
        }
    }

    private void setMatrixUniform(GL2GL3 gl, int location, Uniform uniform) {
        float[] values = getFloatValues(uniform);
        switch (uniform.rows) {
            case 3:
                switch (uniform.columns) {
                    case 3:
                        gl.glUniformMatrix3fv(location, uniform.size, false, values, 0);
                        break;
                }
                break;
            case 4:
                switch (uniform.columns) {
                    case 4:
                        gl.glUniformMatrix4fv(location, uniform.size, false, values, 0);
                        break;
                }
                break;
        }
    }
    
}
