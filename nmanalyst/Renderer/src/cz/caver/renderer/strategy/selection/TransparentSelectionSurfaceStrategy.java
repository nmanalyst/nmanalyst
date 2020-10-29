package cz.caver.renderer.strategy.selection;

import com.caversoft.color.ColoringGlobalType;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.utilities.MathUtilities;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GL4;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceMode;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceType;
import cz.caver.controller.selection.StructureSelection;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.controller.selection.color.SelectionColorProfile;
import cz.caver.controller.selection.color.SelectionColoringGroup;
import cz.caver.controller.settings.SurfaceSettings;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.buffer.ColoredVertexBuffer;
import cz.caver.renderer.effect.Effect;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import cz.caver.renderer.renderable.RenderableStructureSelection;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import cz.caver.renderer.state.CullFaceState;
import cz.caver.renderer.state.RenderState;
import cz.caver.renderer.strategy.TransparentRenderingStrategy;
import cz.caver.renderer.util.levelsetsurf.AbstractLSMSAdapter;
import cz.caver.renderer.util.levelsetsurf.AtomSurfaceBuffer;
import cz.caver.renderer.util.levelsetsurf.LSMSurfaceManager;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * Strategy for rendering surfaces and cavities calculated using LSMS algorithm.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class TransparentSelectionSurfaceStrategy extends SelectionRenderingStrategy implements
        TransparentRenderingStrategy {
    
    private LSMSurfaceManager<StructureSelection, AtomSurfaceBuffer> surfaceManager;
    private boolean outerSurface;

    public TransparentSelectionSurfaceStrategy(int subdivision, int previewSubdivision, float probeSize, int smoothness, boolean outerSurface) {
        this.outerSurface = outerSurface;
        
        surfaceManager = new LSMSurfaceManager<>(
                outerSurface ? LevelSetSurfaceMode.STRUCTURE : LevelSetSurfaceMode.CAVITIES,
                subdivision, smoothness, previewSubdivision);

        surfaceManager.setAdapter(new AbstractLSMSAdapter<StructureSelection, AtomSurfaceBuffer>() {
            @Override
            public Structure getStructure(StructureSelection data) {
                return data.getStructure();
            }

            @Override
            public List<Vector4f> getSphereList(StructureSelection data) {
                SurfaceSettings surfaceSettings = Lookup.getDefault().lookup(SurfaceSettings.class);
                
                float radiusExt = 0;        
                if (surfaceSettings.getSurfaceType(data.getStructure()) == LevelSetSurfaceType.SAS) {
                    radiusExt = probeSize / 2;
                }
                
                List<Vector4f> spheres = new ArrayList<>();
                if (outerSurface) {
                    for (Atom atom : data.getAtoms()) {
                        Vector4f sphere = new Vector4f();
                        Vector3f pos = atom.getPosition();
                        sphere.x = pos.x;
                        sphere.y = pos.y;
                        sphere.z = pos.z;
                        sphere.w = Chemistry.getElementVDWRadius(atom) + radiusExt;
                        spheres.add(sphere);
                    }
                } else {
                    for (Residue residue : data.getResidues()) {
                        if (residue.isAminoAcid() || residue.isNucleobase()) {
                            for (Atom atom : residue.getAtoms()) {
                                Vector4f sphere = new Vector4f();
                                Vector3f pos = atom.getPosition();
                                sphere.x = pos.x;
                                sphere.y = pos.y;
                                sphere.z = pos.z;
                                sphere.w = Chemistry.getElementVDWRadius(atom) + radiusExt;
                                spheres.add(sphere);
                            }
                        }
                    }
                }
                
                return spheres;
            }

            @Override
            public List<Vector4f> getMaskSphereList(StructureSelection id) {
                return null;
            }

            @Override
            public float getProbeSize(StructureSelection id) {
                return probeSize;
            }

            @Override
            public AtomSurfaceBuffer newBuffer(Mesh mesh) {
                return new AtomSurfaceBuffer(mesh);
            }

            @Override
            public void setColors(AtomSurfaceBuffer buffer, StructureSelection data) {
                SelectionColorController scc = Lookup.getDefault().lookup(SelectionColorController.class);
                SelectionColorProfile cp = (SelectionColorProfile) scc.getColorProfile(getColoringGroup(), data.getGlobalSelection());
                buffer.setColors(data, cp);
            }
        });
        
        registerColorable(SelectionColoringGroup.SURFACE, ColoringGlobalType.SELECTION);
    }

    public void recolor(StructureSelection sel) {
        surfaceManager.recolor(sel);
        renderableStructureSelection.setColorDirty(ColoringGlobalType.SELECTION, this, false);
    }

    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        if (geomBuffer != null) {
            geomBuffer.generateGLBuffers(gl);
        }
    }

    @Override
    public void setRenderableStructureSelection(RenderableStructureSelection renderableStructureSelection) {
        super.setRenderableStructureSelection(renderableStructureSelection);

        StructureSelection selection = renderableStructureSelection.getStructureSelection();
        if (selection.isChanged()) {
            surfaceManager.destroyPreviewSurface(renderableStructureSelection.getStructureSelection());
            surfaceManager.refreshSurface(renderableStructureSelection.getStructureSelection());
            selection.cancelChanged();
        }

        surfaceManager.setCurrentId(renderableStructureSelection.getStructureSelection());

        if (renderableStructureSelection.isColorDirty(ColoringGlobalType.SELECTION, this)) {
            recolor(selection);
        }
    }

    @Override
    protected Effect generateEffect(GL2GL3 gl) throws IOException {
        return Effect.newEffectFromGLFX(gl, "/resources/effects/coloredSurface.glfx");
    }

    @Override
    public void render(GL2GL3 gl) {
        geomBuffer = surfaceManager.getSurface(structureSelection);
        if (geomBuffer == null) {
            // surface is not yet calculated.
            return;
        }

        // setup OpenGL state
        RenderStateManager rsm = RenderStateManager.getInstance();
        RenderState rs = rsm.getRenderState();
        
        CullFaceState cfs = rs.setCullFaceEnabled(gl, true);

        prepareRendering(gl, BASIC_TECHNIQUE);

        int unifLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "toon");
        boolean toon = RenderingOptionsPanelController.isToonShadingEnabled();
        gl.glUniform1i(unifLoc, toon ? 1 : 0);

        unifLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "alpha");
        gl.glUniform1f(unifLoc, outerSurface ? renderableStructureSelection.getSurfaceOpacity() : 1);

        cfs.setMode(gl, GL.GL_FRONT);
        gl.glDrawElements(GL.GL_TRIANGLES, geomBuffer.getFacetsCount() * 3, GL.GL_UNSIGNED_INT, 0);

        if (outerSurface) {
            rs.setBlendEnabled(gl, true);
            rs.getBlend().setFunc(gl, GL.GL_SRC_ALPHA, GL.GL_ONE_MINUS_SRC_ALPHA);
        }
        cfs.setMode(gl, GL.GL_BACK);
        gl.glDrawElements(GL.GL_TRIANGLES, geomBuffer.getFacetsCount() * 3, GL.GL_UNSIGNED_INT, 0);
    }

    @Override
    public void invalidateGeomBuffers() {
        for (ColoredVertexBuffer buffers : surfaceManager.getAllBuffers()) {
            if (buffers != null) {
                buffers.invalidateGLBuffers();
            }
        }
    }

    @Override
    public void renderTransparent(GL4 gl, int backDepthTex) {
        if (!prepareRenderingImpl(gl, DEPTH_PEELING_TECHNIQUE, 0)) {
            return;
        }
        
        gl.glActiveTexture(GL.GL_TEXTURE0);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, backDepthTex);
        
        int backDepthTexLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "backDepthTex");
        gl.glUniform1i(backDepthTexLoc, 0);
        
        renderImpl(gl);
    }

    @Override
    public void renderTransparent(GL4 gl, int backDepthTex, int frontDepthTex) {
        if (!prepareRenderingImpl(gl, DEPTH_PEELING_TECHNIQUE, 1)) {
            return;
        }
        
        gl.glActiveTexture(GL.GL_TEXTURE0);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, backDepthTex);
        gl.glActiveTexture(GL.GL_TEXTURE1);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, frontDepthTex);
        
        int backDepthTexLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "backDepthTex");
        gl.glUniform1i(backDepthTexLoc, 0);
        int frontDepthTexLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "frontDepthTex");
        gl.glUniform1i(frontDepthTexLoc, 1);
        
        renderImpl(gl);
    }
    
    protected boolean prepareRenderingImpl(GL2GL3 gl, String techniqueName, int pass) {
        geomBuffer = surfaceManager.getSurface(structureSelection);
        if (geomBuffer == null) {
            // surface is not yet calculated.
            return false;
        }
        if (!geomBuffer.hasGLBuffers()) {
            geomBuffer.generateGLBuffers(gl);
        }
        prepareRendering(gl, techniqueName, pass);
        return true;
    }
    
    private void renderImpl(GL2GL3 gl) {
        // setup OpenGL state
        RenderStateManager rsm = RenderStateManager.getInstance();
        RenderState rs = rsm.getRenderState();
        
        rs.setCullFaceEnabled(gl, false);

        int unifLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "toon");
        boolean toon = RenderingOptionsPanelController.isToonShadingEnabled();
        gl.glUniform1i(unifLoc, toon ? 1 : 0);

        unifLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "alpha");
        gl.glUniform1f(unifLoc, MathUtilities.sqrt(renderableStructureSelection.getSurfaceOpacity()));

        gl.glDrawElements(GL.GL_TRIANGLES, geomBuffer.getFacetsCount() * 3, GL.GL_UNSIGNED_INT, 0);

        geomBuffer.unbind();
    }
    
}
