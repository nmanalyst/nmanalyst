package cz.caver.renderer.util;

import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.core.math.geometry.utilities.BasicShapesGenerator;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.boundingbox.StructureBoundingBox;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Bond;
import com.jogamp.common.nio.Buffers;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.fixedfunc.GLMatrixFunc;
import com.jogamp.opengl.util.GLBuffers;
import com.jogamp.opengl.util.PMVMatrix;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.filter.StructureFilterManager;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.objects.GLFactory;
import cz.caver.renderer.objects.GLObject;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.state.RenderState;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * Builds the textures needed for ambient occlusion rendering.
 */
@ServiceProvider(service = AOBuilder.class)
public class AOBuilder {

    private final Log log = new Log(AOBuilder.class);
    
    public static final int TEXTURE_SIZE = 1024;
    /**
     * Atom count threshold for lower/higher quality distinction
     */
    public static final int QUALITY_THRESHOLD = 2000;
    /**
     * This value is used for fitting the molecule to depth texture with respect
     * to its bounding box
     */
    private static final float MAX_ELEMENT_RADIUS = 3f;
    private int texturePatches;
    private float texturePatchSize;
    /**
     * Two textures used to "ping pong" - one is the render target while the
     * other is read.
     */
    private int texture1;
    private int texture2;
    /**
     * Frame buffer for off-screen rendering to texture
     */
    private int framebuffer;
    /**
     * Depth texture used for accumulation of occlusion terms
     */
    private int depthTexture;
    /**
     * OpenGL vertex array object for rendering
     */
    private int vao;
    /**
     * Vertex buffer for molecule rendering
     */
    private int spheresVbo;
    /**
     * Vertex buffer for rendering quads from texture space to 3D molecule space
     */
    private int sphereQuadsVbo;
    private int sphereFixQuadsVbo;
    /**
     * Program for rendering billboard spheres to the depth map
     */
    private GLSLProgram sphereProgramShadow;
    private GLSLProgram sphereProgramToTexture;
    private GLSLProgram texFixProgram;
    /**
     * Similar attributes like above for cylinders
     */
    private int cylindersVbo;
    private int cylinderQuadsVbo;
    private int cylinderFixQuadsVbo;
    private int cylinderIndicesVbo;
    private int cylIndexBufferElementCount;
    private float cylTexturePatchSize;
    private int cylTexturePatches;
    private int cylTexture1, cylTexture2;
    /**
     * Programs for cylinders
     */
    private GLSLProgram cylinderProgramShadow;
    private GLSLProgram cylinderTexFixProgram;
    private GLSLProgram cylinderProgramToTexture;
    /**
     * for reloading GL resources
     */
    private boolean validGLResources = false;
    /**
     * Directions for lower quality and higher quality AO
     */
    private Mesh directionsLQ = BasicShapesGenerator.createUnitSphere(2);
    private Mesh directionsHQ = BasicShapesGenerator.createUnitSphere(3);
    
    public AOTexture createAOTexture(GL2GL3 gl, RenderableStructure structure) {
        return createAOTexture(gl, structure, true, false, 1f, 1f, 0);
    }

    /**
     * Creates the texture containing occlusion info for the structure.
     * Parameters employSpheres and employCylinders cannot be both false.
     *
     * @param gl
     * @param renderableStructure
     * @param employSpheres Take atom spheres into account.
     * @param employCylinders Take bond cylinders into account.
     * @param sphereScale Atoms' radii are scaled by this value.
     * @param cylinderRadius Bond cylinder radius.
     * @param cylinderSegments How many segments should the testing cylinders
     * have.
     * @return
     */
    public AOTexture createAOTexture(GL2GL3 gl, RenderableStructure renderableStructure, boolean employSpheres, boolean employCylinders,
            float sphereScale, float cylinderRadius, int cylinderSegments) {
        if (!employSpheres && !employCylinders) {
            throw new IllegalArgumentException("employSpheres and employCylinders cannot be both false");
        }

        Structure structure = renderableStructure.getStructure();
        
        // filter hidden atoms
        StructureFilterManager sfm = Lookup.getDefault().lookup(StructureFilterManager.class);
        List<Atom> atoms = sfm.filterAtoms(structure);
        Set<Bond> bonds = sfm.filterBonds(structure).values().stream()
                .flatMap(bs -> bs.stream())
                .collect(Collectors.toSet());
        
        // set OpenGL state
        RenderStateManager rsm = RenderStateManager.getInstance();
        RenderState rs = rsm.beginRender(gl);
        
        rs.setCullFaceEnabled(gl, false);
        
        int boundFbo = gl.getBoundFramebuffer(GL.GL_FRAMEBUFFER);

        if (!validGLResources) {
            init(gl);
            validGLResources = true;
        }
        
        int[] viewport = new int[4];
        gl.glGetIntegerv(GL.GL_VIEWPORT, viewport, 0);

        // compute atom patch size
        int acount = structure.getAtomCount();
        int exp = 1;
        while (exp * exp < acount) {
            exp *= 2;
        }
        texturePatches = exp;
        texturePatchSize = 1f / exp;

        exp = 1;
        while (exp * exp < bonds.size()) {
            exp *= 2;
        }
        cylTexturePatches = exp;
        cylTexturePatchSize = 1f / exp;

        if (employSpheres) {
            initSphereBuffers(gl, atoms, sphereScale);
        }
        if (employCylinders) {
            initCylinderBuffers(gl, bonds, cylinderSegments, cylinderRadius);
            cylinderProgramToTexture.use();
            cylinderProgramToTexture.setUniform("radius", cylinderRadius * 1.01f);
        }

        makeAO(gl, atoms, bonds, employSpheres, employCylinders);

        GLObject sphereAOTex = null;
        GLObject cylAOTex = null;
        GLFactory factory = GLFactory.getInstance(gl);

        if (employSpheres) {
            sphereAOTex = factory.genTexture(gl);
            initFloatTexture(gl, sphereAOTex.id(), TEXTURE_SIZE, GL.GL_LINEAR);
            fixSphereTexture(gl, texture2, sphereAOTex.id());
        }
        if (employCylinders) {
            cylAOTex = factory.genTexture(gl);
            initFloatTexture(gl, cylAOTex.id(), TEXTURE_SIZE, GL.GL_LINEAR);
            fixCylinderTexture(gl, cylTexture2, cylAOTex.id());
        }

        // reverts GL state changes
        gl.glViewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        
        gl.glBindVertexArray(0);
        gl.glBindFramebuffer(GL.GL_FRAMEBUFFER, boundFbo);
        
        rsm.endRender(gl);
        
        clearGLResources(gl, employSpheres, employCylinders);
        
        // debug
        if (sphereAOTex != null) {
            //RenderingUtils.debugSaveTexture(gl, "c:/users/adam/desktop/ao/aoFixed.png", sphereAOTex.id());
        }
        if (cylAOTex != null) {
            //RenderingUtils.debugSaveTexture(gl, "c:/users/adam/desktop/ao/aoFixedCyl.png", cylAOTex.id());
        }
        
        return new AOTexture(sphereAOTex, texturePatches, texturePatchSize, cylAOTex, cylTexturePatches, cylTexturePatchSize);
    }

    /**
     * Clears buffers needed only for one structure
     */
    private void clearGLResources(GL2GL3 gl, boolean clearSpheres, boolean clearCylinders) {
        gl.glBindBuffer(GL.GL_ARRAY_BUFFER, 0);
        if (clearSpheres) {
            gl.glDeleteBuffers(3,
                    new int[] { spheresVbo, sphereQuadsVbo, sphereFixQuadsVbo },
                    0);
        }
        if (clearCylinders) {
            gl.glDeleteBuffers(4,
                    new int[] { cylindersVbo, cylinderIndicesVbo,
                        cylinderQuadsVbo, cylinderFixQuadsVbo }
                    , 0);
        }
    }

    public void invalidateGLResources() {
        validGLResources = false;
    }

    /**
     * Generates required GLSL programs *
     */
    private void generateShaders(GL2GL3 gl) {
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/ao/sphere_ortho.vert",
                "/resources/shaders/ao/sphere.frag");
        sphereProgramShadow = pg.getProgram(gl);

        pg = new GLSLProgramGenerator(
                "/resources/shaders/ao/AOtexture.vert",
                "/resources/shaders/ao/AOtexture.frag");
        sphereProgramToTexture = pg.getProgram(gl);

        pg = new GLSLProgramGenerator(
                "/resources/shaders/ao/AOtexture.vert",
                "/resources/shaders/ao/texFix.frag");
        texFixProgram = pg.getProgram(gl);

        pg = new GLSLProgramGenerator(
                "/resources/shaders/ao/cylinder_ortho.vert",
                "/resources/shaders/ao/cylinder.frag");
        cylinderProgramShadow = pg.getProgram(gl);

        pg = new GLSLProgramGenerator(
                "/resources/shaders/ao/cylAOtexture.vert",
                "/resources/shaders/ao/cylAOtexture.frag");
        cylinderProgramToTexture = pg.getProgram(gl);

        pg = new GLSLProgramGenerator(
                "/resources/shaders/ao/AOtexture.vert",
                "/resources/shaders/ao/cylTexFix.frag");
        cylinderTexFixProgram = pg.getProgram(gl);
    }

    /**
     * Creates required textures *
     */
    private void createTextures(GL2GL3 gl, int size) {
        IntBuffer ibuf = IntBuffer.allocate(5);
        gl.glGenTextures(5, ibuf);
        texture1 = ibuf.get();
        texture2 = ibuf.get();
        cylTexture1 = ibuf.get();
        cylTexture2 = ibuf.get();
        gl.glActiveTexture(GL.GL_TEXTURE0);
        initFloatTexture(gl, texture1, size, GL.GL_NEAREST);
        initFloatTexture(gl, texture2, size, GL.GL_NEAREST);
        initFloatTexture(gl, cylTexture1, size, GL.GL_NEAREST);
        initFloatTexture(gl, cylTexture2, size, GL.GL_NEAREST);

        depthTexture = ibuf.get();
        gl.glBindTexture(GL.GL_TEXTURE_2D, depthTexture);
        gl.glTexImage2D(GL.GL_TEXTURE_2D, 0, GL2GL3.GL_DEPTH_COMPONENT, size, size, 0, GL2GL3.GL_DEPTH_COMPONENT, GL.GL_UNSIGNED_INT, null);
        gl.glTexParameterf(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_MIN_FILTER, GL.GL_NEAREST);
        gl.glTexParameterf(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_MAG_FILTER, GL.GL_NEAREST);
        gl.glTexParameterf(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_WRAP_S, GL.GL_REPEAT);
        gl.glTexParameterf(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_WRAP_T, GL.GL_REPEAT);
    }

    private void initFloatTexture(GL2GL3 gl, int texture, int size, int filter) {
        gl.glBindTexture(GL.GL_TEXTURE_2D, texture);
        // format chosen for compatibility
        gl.glTexImage2D(GL.GL_TEXTURE_2D, 0, GL2GL3.GL_RGB16, size, size, 0, GL.GL_RGB, GL.GL_FLOAT, null);
        //gl.glTexImage2D(GL.GL_TEXTURE_2D, 0, GL.GL_R16F, size, size, 0, GL2GL3.GL_RED, GL.GL_FLOAT, null);

        gl.glTexParameterf(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_MIN_FILTER, filter);
        gl.glTexParameterf(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_MAG_FILTER, filter);
        gl.glTexParameterf(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_WRAP_S, GL.GL_REPEAT);
        gl.glTexParameterf(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_WRAP_T, GL.GL_REPEAT);
    }

    public void init(GL2GL3 gl) {
        generateShaders(gl);

        IntBuffer ibuf = IntBuffer.allocate(1);
        gl.glGenFramebuffers(1, ibuf);
        framebuffer = ibuf.get();

        int vaos[] = new int[1];
        gl.glGenVertexArrays(1, vaos, 0);
        vao = vaos[0];
        
        createTextures(gl, TEXTURE_SIZE);
        //initBuffers(gl);
        
        gl.glBindFramebuffer(GL.GL_FRAMEBUFFER, 0);
    }

    /**
     * Computes the Ambient Occlusion textures
     */
    private void makeAO(GL2GL3 gl, List<Atom> atoms, Set<Bond> bonds, boolean employSpheres, boolean employCylinders) {
        // bounding box for the selection
        StructureBoundingBox bbox = new StructureBoundingBox(atoms);
        Vector3f center = bbox.getCenter();
        Vector3f hv = new Vector3f(bbox.getMaxXYZ());
        hv.sub(center);
        float r = MAX_ELEMENT_RADIUS + hv.length();

        Mesh directions = atoms.size() < QUALITY_THRESHOLD ? directionsHQ : directionsLQ;

        gl.glViewport(0, 0, TEXTURE_SIZE, TEXTURE_SIZE);

        int textureR = texture1;
        int textureW = texture2;
        int cylTextureR = cylTexture1;
        int cylTextureW = cylTexture2;

        // bind our framebuffer object
        gl.glBindFramebuffer(GL.GL_FRAMEBUFFER, framebuffer);
        // bind our vertex array object
        gl.glBindVertexArray(vao);
        
        sphereProgramToTexture.setUniform("addScale", 1f / directions.getVertices().size());
        int slocSMX = sphereProgramToTexture.getUniformLocation("shadowMatrix");
        int slocSM = sphereProgramToTexture.getUniformLocation("shadowMap");
        int slocST = sphereProgramToTexture.getUniformLocation("sourceTexture");
        
        cylinderProgramToTexture.setUniform("addScale", 1f / directions.getVertices().size());
        int clocSMX = cylinderProgramToTexture.getUniformLocation("shadowMatrix");
        int clocSM = cylinderProgramToTexture.getUniformLocation("shadowMap");
        int clocST = cylinderProgramToTexture.getUniformLocation("sourceTexture");

        int i = 0; // debug
        
        RenderState rs = RenderStateManager.getInstance().getRenderState();
        
        // depth map for each direction is accumulated
        float[] dir = new float[3];
        boolean firstPass = true;
        for (Vertex v : directions.getVertices()) {
            gl.glDrawBuffer(GL.GL_NONE);
            gl.glReadBuffer(GL.GL_NONE);
            
            gl.glFramebufferTexture2D(GL.GL_FRAMEBUFFER, GL.GL_DEPTH_ATTACHMENT, GL.GL_TEXTURE_2D, depthTexture, 0);
            gl.glFramebufferRenderbuffer(GL.GL_FRAMEBUFFER, GL.GL_COLOR_ATTACHMENT0, GL.GL_RENDERBUFFER, 0);

            checkFramebufferStatus(gl, "383");
            
            dir[0] = v.x;
            dir[1] = v.y;
            dir[2] = v.z;
            PMVMatrix shadow = getShadowMatrices(dir, r, center);

            // setup shadow map rendering
            rs.setDepthTestEnabled(gl, true);
            gl.glClear(GL.GL_DEPTH_BUFFER_BIT);
            
            float[] shadowMatrix = new float[16];
            shadow.multPMvMatrixf(shadowMatrix, 0);
            
            if (employSpheres) {
                sphereProgramShadow.use();
                sphereProgramShadow.setUniformMatrix4("modelView", toArray(shadow.glGetMvMatrixf()));
                sphereProgramShadow.setUniformMatrix4("modelViewProjection", shadowMatrix);
                sphereProgramShadow.setUniformMatrix4("modelViewTranspose", toArray(shadow.glGetMvitMatrixf()));
                sphereProgramShadow.setUniformMatrix4("projection", toArray(shadow.glGetPMatrixf()));
                // bind buffer
                gl.glBindBuffer(GL.GL_ARRAY_BUFFER, spheresVbo);
                bindVertexAttribute(gl, sphereProgramShadow, "aoPosition", 3, GL.GL_FLOAT, 6 * Buffers.SIZEOF_FLOAT, 0);
                bindVertexAttribute(gl, sphereProgramShadow, "aoTexCoord", 3, GL.GL_FLOAT, 6 * Buffers.SIZEOF_FLOAT, 3 * Buffers.SIZEOF_FLOAT);
                // rendering to depth texture
                gl.glDrawArrays(GL.GL_TRIANGLES, 0, atoms.size() * 6);
                // debug
                //RenderingUtils.debugSaveDepthTexture(gl, "c:/users/adam/desktop/ao/aoDepth" + i + ".png", depthTexture);
            }

            if (employCylinders) {
                cylinderProgramShadow.use();
                cylinderProgramShadow.setUniformMatrix4("modelViewProjection", shadowMatrix);
                //cylinderProgramShadow.setUniformMatrix4("normalMatrix", toArray(shadow.glGetMvitMatrixf()));
                // bind buffer
                gl.glBindBuffer(GL.GL_ARRAY_BUFFER, cylindersVbo);
                bindVertexAttribute(gl, cylinderProgramShadow, "aoPosition", 3, GL.GL_FLOAT, 11 * Buffers.SIZEOF_FLOAT, 0);
                //bindVertexAttribute(gl, cylinderProgramShadow, "aoNormal", 3, GL.GL_FLOAT, 11 * Buffers.SIZEOF_FLOAT, 3 * Buffers.SIZEOF_FLOAT);
                // rendering to depth texture
                gl.glBindBuffer(GL.GL_ELEMENT_ARRAY_BUFFER, cylinderIndicesVbo);
                gl.glDrawElements(GL.GL_TRIANGLES, cylIndexBufferElementCount, GL.GL_UNSIGNED_INT, 0);
                // debug
                //RenderingUtils.debugSaveDepthTexture(gl, "c:/users/adam/desktop/ao/aoCylDepth" + i + ".png", depthTexture);
            }
            
            // setup AO factor computation
            rs.setDepthTestEnabled(gl, false);
            gl.glClear(GL.GL_COLOR_BUFFER_BIT);

            if (employSpheres) {
                sphereProgramToTexture.use();
                gl.glUniformMatrix4fv(slocSMX, 1, false, shadowMatrix, 0);
                gl.glUniform1i(slocSM, 0);
                gl.glUniform1i(slocST, 1);
                
                gl.glFramebufferRenderbuffer(GL.GL_FRAMEBUFFER, GL.GL_DEPTH_ATTACHMENT, GL.GL_RENDERBUFFER, 0);
                gl.glFramebufferTexture2D(GL.GL_FRAMEBUFFER, GL.GL_COLOR_ATTACHMENT0, GL.GL_TEXTURE_2D, textureW, 0);

                checkFramebufferStatus(gl, "441");
                
                gl.glDrawBuffer(GL.GL_COLOR_ATTACHMENT0);

                // debug
                gl.glClearColor(0.5f, 0.0f, 0.0f, 1.0f);
                gl.glClear(GL.GL_COLOR_BUFFER_BIT);
                
                gl.glActiveTexture(GL.GL_TEXTURE1);
                gl.glBindTexture(GL.GL_TEXTURE_2D, firstPass ? 0 : textureR);
                gl.glActiveTexture(GL.GL_TEXTURE0);
                gl.glBindTexture(GL.GL_TEXTURE_2D, depthTexture);

                gl.glBindBuffer(GL.GL_ARRAY_BUFFER, sphereQuadsVbo);
                bindVertexAttribute(gl, sphereProgramToTexture, "aoPosition", 4, GL.GL_FLOAT, 8 * Buffers.SIZEOF_FLOAT, 0);
                bindVertexAttribute(gl, sphereProgramToTexture, "aoTexCoord", 4, GL.GL_FLOAT, 8 * Buffers.SIZEOF_FLOAT, 4 * Buffers.SIZEOF_FLOAT);
                
                // accumulating rendered depth texture to AO texture
                gl.glDrawArrays(GL.GL_TRIANGLES, 0, atoms.size() * 6);
            }

            if (employCylinders) {
                cylinderProgramToTexture.use();
                gl.glUniformMatrix4fv(clocSMX, 1, false, shadowMatrix, 0);
                gl.glUniform1i(clocSM, 0);
                gl.glUniform1i(clocST, 1);
                
                gl.glFramebufferRenderbuffer(GL.GL_FRAMEBUFFER, GL.GL_DEPTH_ATTACHMENT, GL.GL_RENDERBUFFER, 0);
                gl.glFramebufferTexture2D(GL.GL_FRAMEBUFFER, GL.GL_COLOR_ATTACHMENT0, GL.GL_TEXTURE_2D, cylTextureW, 0);

                checkFramebufferStatus(gl, "471");
                
                gl.glDrawBuffer(GL.GL_COLOR_ATTACHMENT0);

                gl.glActiveTexture(GL.GL_TEXTURE1);
                gl.glBindTexture(GL.GL_TEXTURE_2D, firstPass ? 0 : cylTextureR);
                gl.glActiveTexture(GL.GL_TEXTURE0);
                gl.glBindTexture(GL.GL_TEXTURE_2D, depthTexture);

                gl.glBindBuffer(GL.GL_ARRAY_BUFFER, cylinderQuadsVbo);
                bindVertexAttribute(gl, cylinderProgramToTexture, "aoTexCoord", 4, GL.GL_FLOAT, 10 * Buffers.SIZEOF_FLOAT, 0);
                bindVertexAttribute(gl, cylinderProgramToTexture, "aoPosition", 3, GL.GL_FLOAT, 10 * Buffers.SIZEOF_FLOAT, 4 * Buffers.SIZEOF_FLOAT);
                bindVertexAttribute(gl, cylinderProgramToTexture, "aoNormal", 3, GL.GL_FLOAT, 10 * Buffers.SIZEOF_FLOAT, 7 * Buffers.SIZEOF_FLOAT);
                
                gl.glDrawArrays(GL.GL_TRIANGLES, 0, bonds.size() * 6);
            }

            int p = textureR;
            textureR = textureW;
            textureW = p;
            p = cylTextureR;
            cylTextureR = cylTextureW;
            cylTextureW = p;
            firstPass = false;
            
            i++; // debug
        }
        
        gl.glActiveTexture(GL.GL_TEXTURE1);
        gl.glBindTexture(GL.GL_TEXTURE_2D, 0);
        gl.glActiveTexture(GL.GL_TEXTURE0);
        gl.glBindTexture(GL.GL_TEXTURE_2D, 0);
        
        if (textureW != texture1) {
            int p = texture1;
            texture1 = texture2;
            texture2 = p;
            p = cylTexture1;
            cylTexture1 = cylTexture2;
            cylTexture2 = p;
        }
        
        // debug
        //RenderingUtils.debugSaveTexture(gl, "c:/users/adam/desktop/ao/aoUnfixed.png", texture2);
        //RenderingUtils.debugSaveTexture(gl, "c:/users/adam/desktop/ao/aoUnfixedCyl.png", cylTexture2);
    }

    private void bindVertexAttribute(GL2GL3 gl, GLSLProgram program, String attribute,
            int size, int type, int stride, int offset) {
        int location = program.getAttributeLocation(attribute);
        gl.glEnableVertexAttribArray(location);
        gl.glVertexAttribPointer(location, size, type, false, stride, offset);
    }
    
    private float[] toArray(FloatBuffer matrix) {
        float[] array = new float[16];
        matrix.asReadOnlyBuffer().get(array);
        return array;
    }
    
    /**
     * Fixes the sphere texture (seams on grid borders)
     */
    private void fixSphereTexture(GL2GL3 gl, int textureR, int textureW) {
        gl.glBindFramebuffer(GL.GL_FRAMEBUFFER, framebuffer);
        
        texFixProgram.use();
        texFixProgram.setUniform("tex", 0);
        texFixProgram.setUniform("patchTexelSize2", 2f / (TEXTURE_SIZE / texturePatches));
        texFixProgram.setUniform("patchSize", texturePatchSize);
        
        gl.glFramebufferRenderbuffer(GL.GL_FRAMEBUFFER, GL.GL_DEPTH_ATTACHMENT, GL.GL_RENDERBUFFER, 0);
        gl.glFramebufferTexture2D(GL.GL_FRAMEBUFFER, GL.GL_COLOR_ATTACHMENT0, GL.GL_TEXTURE_2D, textureW, 0);

        RenderState rs = RenderStateManager.getInstance().getRenderState();
        rs.setDepthTestEnabled(gl, false);
        
        gl.glActiveTexture(GL.GL_TEXTURE0);
        gl.glBindTexture(GL.GL_TEXTURE_2D, textureR);
        
        // debug
        gl.glClearColor(0.25f, 0.0f, 0.0f, 1.0f);
        gl.glClear(GL.GL_COLOR_BUFFER_BIT);
        
        gl.glBindBuffer(GL.GL_ARRAY_BUFFER, sphereFixQuadsVbo);
        bindVertexAttribute(gl, texFixProgram, "aoPosition", 4, GL.GL_FLOAT, 8 * Buffers.SIZEOF_FLOAT, 0);
        bindVertexAttribute(gl, texFixProgram, "aoTexCoord", 4, GL.GL_FLOAT, 8 * Buffers.SIZEOF_FLOAT, 4 * Buffers.SIZEOF_FLOAT);
        
        int count = texturePatches * texturePatches * 6;
        gl.glDrawArrays(GL.GL_TRIANGLES, 0, count);
        
        gl.glBindTexture(GL.GL_TEXTURE_2D, 0);
    }

    /**
     * Fixes the cylinder texture (seams on grid borders)
     */
    private void fixCylinderTexture(GL2GL3 gl, int textureR, int textureW) {
        gl.glBindFramebuffer(GL.GL_FRAMEBUFFER, framebuffer);
        
        cylinderTexFixProgram.use();
        cylinderTexFixProgram.setUniform("tex", 0);
        cylinderTexFixProgram.setUniform("patchTexelSize2", 2.0f / (TEXTURE_SIZE / cylTexturePatches));
        cylinderTexFixProgram.setUniform("patchSize", cylTexturePatchSize);
        
        gl.glFramebufferRenderbuffer(GL.GL_FRAMEBUFFER, GL.GL_DEPTH_ATTACHMENT, GL.GL_RENDERBUFFER, 0);
        gl.glFramebufferTexture2D(GL.GL_FRAMEBUFFER, GL.GL_COLOR_ATTACHMENT0, GL.GL_TEXTURE_2D, textureW, 0);

        RenderState rs = RenderStateManager.getInstance().getRenderState();
        rs.setDepthTestEnabled(gl, false);
        
        gl.glActiveTexture(GL.GL_TEXTURE0);
        gl.glBindTexture(GL.GL_TEXTURE_2D, textureR);

        gl.glClear(GL.GL_COLOR_BUFFER_BIT);
        
        gl.glBindBuffer(GL.GL_ARRAY_BUFFER, cylinderFixQuadsVbo);
        bindVertexAttribute(gl, cylinderTexFixProgram, "aoPosition", 4, GL.GL_FLOAT, 8 * Buffers.SIZEOF_FLOAT, 0);
        bindVertexAttribute(gl, cylinderTexFixProgram, "aoTexCoord", 4, GL.GL_FLOAT, 8 * Buffers.SIZEOF_FLOAT, 4 * Buffers.SIZEOF_FLOAT);
        
        int count = cylTexturePatches * cylTexturePatches * 6;
        gl.glDrawArrays(GL.GL_TRIANGLES, 0, count);
        
        gl.glBindTexture(GL.GL_TEXTURE_2D, 0);
    }

    // nastavi matice pro "shadowmapu" podle aktualniho vektoru
    private PMVMatrix getShadowMatrices(float[] vector, float r, Vector3f center) {
        //smallest component for orthogonal basis creation
        int minComp = Math.abs(vector[0]) < Math.abs(vector[1]) ? 0 : 1;
        if (Math.abs(vector[2]) < Math.abs(vector[minComp])) {
            minComp = 2;
        }
        float[] b1 = new float[]{minComp == 0 ? 1 : 0, minComp == 1 ? 1 : 0, minComp == 2 ? 1 : 0};
        float dot = vector[0] * b1[0] + vector[1] * b1[1] + vector[2] * b1[2];
        b1[0] = b1[0] - dot * vector[0];
        b1[1] = b1[1] - dot * vector[1];
        b1[2] = b1[2] - dot * vector[2];
        float[] b2 = new float[]{vector[1] * b1[2] - vector[2] * b1[1], vector[2] * b1[0] - vector[0] * b1[2], vector[0] * b1[1] - vector[1] * b1[0]};
        float l = (float) Math.sqrt(b1[0] * b1[0] + b1[1] * b1[1] + b1[2] * b1[2]);
        b1[0] /= l;
        b1[1] /= l;
        b1[2] /= l;
        l = (float) Math.sqrt(b2[0] * b2[0] + b2[1] * b2[1] + b2[2] * b2[2]);
        b2[0] /= l;
        b2[1] /= l;
        b2[2] /= l;

        float[] m = new float[]{
            b1[0], b2[0], vector[0], 0f,
            b1[1], b2[1], vector[1], 0f,
            b1[2], b2[2], vector[2], 0f,
            0f, 0f, 0f, 1f
        };
        
        PMVMatrix pmv = new PMVMatrix();
        pmv.glMatrixMode(GLMatrixFunc.GL_PROJECTION);
        pmv.glLoadIdentity();
        pmv.glOrthof(-r, r, -r, r, -r, r);
        pmv.glMatrixMode(GLMatrixFunc.GL_MODELVIEW);
        pmv.glLoadIdentity();
        pmv.glLoadMatrixf(m, 0);
        pmv.glTranslatef(-center.x, -center.y, -center.z);
        
        return pmv;
    }

    private void initSphereBuffers(GL2GL3 gl, List<Atom> atoms, float radiusScale) {
        int[] bufs = new int[3];
        gl.glGenBuffers(3, bufs, 0);
        spheresVbo = bufs[0];
        sphereQuadsVbo = bufs[1];
        sphereFixQuadsVbo = bufs[2];

        // TODO use index buffers
        // spheres for shadow maps
        int dataCount = atoms.size() * 6 * 6;
        FloatBuffer data = FloatBuffer.allocate(dataCount);

        for (Atom atom : atoms) {
            Vector3f pos = atom.getFirstSnapshotPosition();

            if (pos == null) {
                continue;
            }

            float r = Chemistry.getElementVDWRadius(atom) * radiusScale;

            // 1
            data.put(pos.x);
            data.put(pos.y);
            data.put(pos.z);
            data.put(-1);
            data.put(-1);
            data.put(r);

            // 2
            data.put(pos.x);
            data.put(pos.y);
            data.put(pos.z);
            data.put(1);
            data.put(-1);
            data.put(r);

            // 3
            data.put(pos.x);
            data.put(pos.y);
            data.put(pos.z);
            data.put(1);
            data.put(1);
            data.put(r);

            // 1 copy
            data.put(pos.x);
            data.put(pos.y);
            data.put(pos.z);
            data.put(-1);
            data.put(-1);
            data.put(r);

            // 3 copy
            data.put(pos.x);
            data.put(pos.y);
            data.put(pos.z);
            data.put(1);
            data.put(1);
            data.put(r);
            
            // 4
            data.put(pos.x);
            data.put(pos.y);
            data.put(pos.z);
            data.put(-1);
            data.put(1);
            data.put(r);
        }
        
        data.flip();

        gl.glBindBuffer(GL.GL_ARRAY_BUFFER, spheresVbo);
        gl.glBufferData(GL.GL_ARRAY_BUFFER, dataCount * Buffers.SIZEOF_FLOAT, data, GL.GL_STATIC_DRAW);

        // TODO use index buffers
        // sphere quads for AO factor computation
        dataCount = atoms.size() * 6 * 8;
        data = FloatBuffer.allocate(dataCount);

        Atom atom = null;
        Iterator<Atom> ai = atoms.iterator();
        for (int i = 0; i < texturePatches; i++) {
            for (int j = 0; j < texturePatches; j++) {
                if (!ai.hasNext()) {
                    atom = null;
                    break;
                }
                atom = ai.next();

                Vector3f pos = atom.getFirstSnapshotPosition();

                if (pos == null) {
                    continue;
                }

                float r = Chemistry.getElementVDWRadius(atom) * radiusScale;

                float xmin = j * texturePatchSize;
                float xmax = xmin + texturePatchSize;
                float ymin = i * texturePatchSize;
                float ymax = ymin + texturePatchSize;

                // 1
                data.put(xmax * 2 - 1);
                data.put(ymin * 2 - 1);
                data.put(1);
                data.put(-1);
                data.put(pos.x);
                data.put(pos.y);
                data.put(pos.z);
                data.put(r);

                // 2
                data.put(xmin * 2 - 1);
                data.put(ymin * 2 - 1);
                data.put(-1);
                data.put(-1);
                data.put(pos.x);
                data.put(pos.y);
                data.put(pos.z);
                data.put(r);

                // 3
                data.put(xmin * 2 - 1);
                data.put(ymax * 2 - 1);
                data.put(-1);
                data.put(1);
                data.put(pos.x);
                data.put(pos.y);
                data.put(pos.z);
                data.put(r);

                // 1 copy
                data.put(xmax * 2 - 1);
                data.put(ymin * 2 - 1);
                data.put(1);
                data.put(-1);
                data.put(pos.x);
                data.put(pos.y);
                data.put(pos.z);
                data.put(r);

                // 3 copy
                data.put(xmin * 2 - 1);
                data.put(ymax * 2 - 1);
                data.put(-1);
                data.put(1);
                data.put(pos.x);
                data.put(pos.y);
                data.put(pos.z);
                data.put(r);
                
                // 4
                data.put(xmax * 2 - 1);
                data.put(ymax * 2 - 1);
                data.put(1);
                data.put(1);
                data.put(pos.x);
                data.put(pos.y);
                data.put(pos.z);
                data.put(r);
            }
            if (atom == null) {
                break;
            }
        }
        
        data.flip();

        gl.glBindBuffer(GL.GL_ARRAY_BUFFER, sphereQuadsVbo);
        gl.glBufferData(GL.GL_ARRAY_BUFFER, dataCount * Buffers.SIZEOF_FLOAT, data, GL.GL_STATIC_DRAW);
        
        // sphere quads for the AO texture fix pass
        dataCount = texturePatches * texturePatches * 6 * 8;
        data = GLBuffers.newDirectFloatBuffer(dataCount * Buffers.SIZEOF_FLOAT);
        
        for (int i = 0; i < texturePatches; i++) {
            for (int j = 0; j < texturePatches; j++) {

                float xmin = j * texturePatchSize;
                float xmax = xmin + texturePatchSize;
                float ymin = i * texturePatchSize;
                float ymax = ymin + texturePatchSize;
                
                // 1
                data.put(xmax * 2 - 1);
                data.put(ymin * 2 - 1);
                data.put(1);
                data.put(-1);
                data.put(1);
                data.put(-1);
                data.put(xmin);
                data.put(ymin);
                
                // 2
                data.put(xmin * 2 - 1);
                data.put(ymin * 2 - 1);
                data.put(-1);
                data.put(-1);
                data.put(-1);
                data.put(-1);
                data.put(xmin);
                data.put(ymin);
                
                // 3
                data.put(xmin * 2 - 1);
                data.put(ymax * 2 - 1);
                data.put(-1);
                data.put(1);
                data.put(-1);
                data.put(1);
                data.put(xmin);
                data.put(ymin);
                
                // 1 copy
                data.put(xmax * 2 - 1);
                data.put(ymin * 2 - 1);
                data.put(1);
                data.put(-1);
                data.put(1);
                data.put(-1);
                data.put(xmin);
                data.put(ymin);
                
                // 3 copy
                data.put(xmin * 2 - 1);
                data.put(ymax * 2 - 1);
                data.put(-1);
                data.put(1);
                data.put(-1);
                data.put(1);
                data.put(xmin);
                data.put(ymin);
                
                // 4
                data.put(xmax * 2 - 1);
                data.put(ymax * 2 - 1);
                data.put(1);
                data.put(1);
                data.put(1);
                data.put(1);
                data.put(xmin);
                data.put(ymin);
            }
        }
        
        data.flip();
        
        gl.glBindBuffer(GL.GL_ARRAY_BUFFER, sphereFixQuadsVbo);
        gl.glBufferData(GL.GL_ARRAY_BUFFER, dataCount * Buffers.SIZEOF_FLOAT, data, GL.GL_STATIC_DRAW);
    }

    private void initCylinderBuffers(GL2GL3 gl, Set<Bond> bonds, int cylinderSegments, float cylinderRadius) {
        int[] bufs = new int[4];
        gl.glGenBuffers(4, bufs, 0);
        cylindersVbo = bufs[0];
        cylinderIndicesVbo = bufs[1];
        cylinderQuadsVbo = bufs[2];
        cylinderFixQuadsVbo = bufs[3];

        // cylinders for shadow maps
        int dataCount = bonds.size() * cylinderSegments * 2 * 11;
        FloatBuffer data = Buffers.newDirectFloatBuffer(dataCount);
        
        int x = 0, y = 0;
        for (Bond b : bonds) {
            Vector3f a1 = b.getFirstAtom().getFirstSnapshotPosition();
            Vector3f a2 = b.getSecondAtom().getFirstSnapshotPosition();

            if (a1 == null || a2 == null) {
                continue;
            }

            // cylinder direction
            Vector3f v = new Vector3f(a2.x - a1.x, a2.y - a1.y, a2.z - a1.z);
            Vector3f vn = new Vector3f(v);
            vn.normalize();

            // create the transofrmation base
            Vector3f base0 = new Vector3f();
            if (Math.abs(vn.x) < Math.abs(vn.y)) {
                base0.x = 0f;
                base0.y = vn.z;
                base0.z = -vn.y;
            } else {
                base0.x = -vn.z;
                base0.y = 0f;
                base0.z = vn.x;
            }
            base0.normalize();
            Vector3f base1 = new Vector3f();
            base1.cross(vn, base0);

            // offset for texture coordinates
            float baseU = x * cylTexturePatchSize;
            float baseV = y * cylTexturePatchSize;

            for (int vi = 0; vi < cylinderSegments; ++vi) {
                float p = (float) vi / cylinderSegments;
                double angle = ((double) p) * Math.PI * 2f;
                float f0 = (float) Math.cos(angle);
                float f1 = (float) Math.sin(angle);
                Vector3f off = new Vector3f(
                        base0.x * f0 + base1.x * f1,
                        base0.y * f0 + base1.y * f1,
                        base0.z * f0 + base1.z * f1);

                data.put(a1.x + off.x * cylinderRadius);
                data.put(a1.y + off.y * cylinderRadius);
                data.put(a1.z + off.z * cylinderRadius);
                data.put(off.x);
                data.put(off.y);
                data.put(off.z);
                data.put(baseU);
                data.put(baseV);
                data.put(f0);
                data.put(f1);
                data.put(0f);

                data.put(a2.x + off.x * cylinderRadius);
                data.put(a2.y + off.y * cylinderRadius);
                data.put(a2.z + off.z * cylinderRadius);
                data.put(off.x);
                data.put(off.y);
                data.put(off.z);
                data.put(baseU);
                data.put(baseV);
                data.put(f0);
                data.put(f1);
                data.put(1f);
            }

            if (++x >= cylTexturePatches) {
                x = 0;
                ++y;
            }
        }
        
        data.flip();

        gl.glBindBuffer(GL.GL_ARRAY_BUFFER, cylindersVbo);
        gl.glBufferData(GL.GL_ARRAY_BUFFER, dataCount * Buffers.SIZEOF_FLOAT, data, GL.GL_STATIC_DRAW);

        // create the element (index) buffer
        dataCount = bonds.size() * cylinderSegments * 6;
        IntBuffer idata = Buffers.newDirectIntBuffer(dataCount);
        for (int i = 0; i < bonds.size(); i++) {
            int basei = i * cylinderSegments * 2;
            for (int j = 0; j < cylinderSegments; j++) {
                idata.put(basei + j * 2); // 1
                idata.put(basei + j * 2 + 1); // 2
                idata.put(basei + ((j + 1) % cylinderSegments) * 2 + 1); // 3
                idata.put(basei + j * 2); // 1
                idata.put(basei + ((j + 1) % cylinderSegments) * 2 + 1); // 3
                idata.put(basei + ((j + 1) % cylinderSegments) * 2); // 4
            }
        }
        
        idata.flip();

        gl.glBindBuffer(GL.GL_ELEMENT_ARRAY_BUFFER, cylinderIndicesVbo);
        gl.glBufferData(GL.GL_ELEMENT_ARRAY_BUFFER, dataCount * Buffers.SIZEOF_INT, idata, GL.GL_STATIC_DRAW);
        cylIndexBufferElementCount = dataCount;

        // buffer for AO texture creation
        dataCount = bonds.size() * 6 * 10;
        data = Buffers.newDirectFloatBuffer(dataCount);
        
        x = 0;
        y = 0;
        for (Bond b : bonds) {
            Vector3f a1 = b.getFirstAtom().getFirstSnapshotPosition();
            Vector3f a2 = b.getSecondAtom().getFirstSnapshotPosition();

            if(a1 == null || a2 == null) {
                continue;
            }

            float xmin = x * cylTexturePatchSize;
            float xmax = xmin + cylTexturePatchSize;
            float ymin = y * cylTexturePatchSize;
            float ymax = ymin + cylTexturePatchSize;

            // 1
            data.put(xmax * 2 - 1);
            data.put(ymin * 2 - 1);
            data.put(1);
            data.put(-1);
            data.put(a1.x);
            data.put(a1.y);
            data.put(a1.z);
            data.put(a2.x);
            data.put(a2.y);
            data.put(a2.z);

            // 2
            data.put(xmin * 2 - 1);
            data.put(ymin * 2 - 1);
            data.put(-1);
            data.put(-1);
            data.put(a1.x);
            data.put(a1.y);
            data.put(a1.z);
            data.put(a2.x);
            data.put(a2.y);
            data.put(a2.z);

            // 3
            data.put(xmin * 2 - 1);
            data.put(ymax * 2 - 1);
            data.put(-1);
            data.put(1);
            data.put(a1.x);
            data.put(a1.y);
            data.put(a1.z);
            data.put(a2.x);
            data.put(a2.y);
            data.put(a2.z);

            // 1 copy
            data.put(xmax * 2 - 1);
            data.put(ymin * 2 - 1);
            data.put(1);
            data.put(-1);
            data.put(a1.x);
            data.put(a1.y);
            data.put(a1.z);
            data.put(a2.x);
            data.put(a2.y);
            data.put(a2.z);

            // 3 copy
            data.put(xmin * 2 - 1);
            data.put(ymax * 2 - 1);
            data.put(-1);
            data.put(1);
            data.put(a1.x);
            data.put(a1.y);
            data.put(a1.z);
            data.put(a2.x);
            data.put(a2.y);
            data.put(a2.z);

            // 4
            data.put(xmax * 2 - 1);
            data.put(ymax * 2 - 1);
            data.put(1);
            data.put(1);
            data.put(a1.x);
            data.put(a1.y);
            data.put(a1.z);
            data.put(a2.x);
            data.put(a2.y);
            data.put(a2.z);

            if (++x >= cylTexturePatches) {
                x = 0;
                ++y;
            }
        }
        
        data.flip();

        gl.glBindBuffer(GL.GL_ARRAY_BUFFER, cylinderQuadsVbo);
        gl.glBufferData(GL.GL_ARRAY_BUFFER, dataCount * Buffers.SIZEOF_FLOAT, data, GL.GL_STATIC_DRAW);
        
        // buffer for AO texture fix
        dataCount = cylTexturePatches * cylTexturePatches * 6 * 8;
        data = GLBuffers.newDirectFloatBuffer(dataCount * Buffers.SIZEOF_FLOAT);
        
        for (int i = 0; i < cylTexturePatches; ++i) {
            for (int j = 0; j < cylTexturePatches; ++j) {

                float xmin = j * cylTexturePatchSize;
                float xmax = xmin + cylTexturePatchSize;
                float ymin = i * cylTexturePatchSize;
                float ymax = ymin + cylTexturePatchSize;

                // 1
                data.put(xmax * 2 - 1);
                data.put(ymin * 2 - 1);
                data.put(1);
                data.put(-1);
                data.put(1);
                data.put(-1);
                data.put(xmin);
                data.put(ymin);
                
                // 2
                data.put(xmin * 2 - 1);
                data.put(ymin * 2 - 1);
                data.put(-1);
                data.put(-1);
                data.put(-1);
                data.put(-1);
                data.put(xmin);
                data.put(ymin);
                
                // 3
                data.put(xmin * 2 - 1);
                data.put(ymax * 2 - 1);
                data.put(-1);
                data.put(1);
                data.put(-1);
                data.put(1);
                data.put(xmin);
                data.put(ymin);
                
                // 1 copy
                data.put(xmax * 2 - 1);
                data.put(ymin * 2 - 1);
                data.put(1);
                data.put(-1);
                data.put(1);
                data.put(-1);
                data.put(xmin);
                data.put(ymin);
                
                // 3 copy
                data.put(xmin * 2 - 1);
                data.put(ymax * 2 - 1);
                data.put(-1);
                data.put(1);
                data.put(-1);
                data.put(1);
                data.put(xmin);
                data.put(ymin);
                
                // 4
                data.put(xmax * 2 - 1);
                data.put(ymax * 2 - 1);
                data.put(1);
                data.put(1);
                data.put(1);
                data.put(1);
                data.put(xmin);
                data.put(ymin);
            }
        }
        
        data.flip();
        
        gl.glBindBuffer(GL.GL_ARRAY_BUFFER, cylinderFixQuadsVbo);
        gl.glBufferData(GL.GL_ARRAY_BUFFER, dataCount * Buffers.SIZEOF_FLOAT, data, GL.GL_STATIC_DRAW);
    }
    
    private void checkFramebufferStatus(GL2GL3 gl, String part) {
        int status = gl.glCheckFramebufferStatus(GL.GL_FRAMEBUFFER);
        if (status != GL.GL_FRAMEBUFFER_COMPLETE) {
            log.error(String.format("[%s] Framebuffer not complete: %s",
                    part, GLUtils.getFramebufferStatusString(status)));
        }
    }
    
}
