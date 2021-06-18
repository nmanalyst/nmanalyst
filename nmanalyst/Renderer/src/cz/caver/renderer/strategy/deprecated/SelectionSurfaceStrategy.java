package cz.caver.renderer.strategy.deprecated;

import cz.caver.renderer.strategy.selection.SelectionRenderingStrategy;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceMode;
import cz.caver.controller.selection.StructureSelection;
import cz.caver.renderer.buffer.ColoredVertexBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.renderable.RenderableStructureSelection;
import cz.caver.renderer.util.levelsetsurf.AbstractLSMSAdapter;
import cz.caver.renderer.util.levelsetsurf.LSMSurfaceManager;
import java.util.ArrayList;
import java.util.List;
import com.jogamp.opengl.GL2GL3;
import cz.caver.controller.selection.color.SelectionColoringGroup;
import cz.caver.renderer.util.levelsetsurf.AtomSurfaceBuffer;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 * Strategy for rendering surfaces and cavities calculated using LSMS algorithm.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class SelectionSurfaceStrategy extends SelectionRenderingStrategy {

    private LSMSurfaceManager<StructureSelection, AtomSurfaceBuffer> surfaceManager;
    private boolean outerSurface;

    public SelectionSurfaceStrategy(int subdivision, int previewSubdivision, final float probeSize, int smoothness, final boolean outerSurface) {
        this.outerSurface = outerSurface;
        surfaceManager = new LSMSurfaceManager<>(outerSurface ? LevelSetSurfaceMode.STRUCTURE : LevelSetSurfaceMode.CAVITIES, subdivision, smoothness, previewSubdivision);

        surfaceManager.setAdapter(new AbstractLSMSAdapter<StructureSelection, AtomSurfaceBuffer>() {
            @Override
            public Structure getStructure(StructureSelection id) {
                return id.getStructure();
            }

            @Override
            public List<Vector4f> getSphereList(StructureSelection id) {
                List<Vector4f> spheres = new ArrayList<>();
                if (outerSurface) {
                    for (Atom atom : id.getAtoms()) {
                        Vector4f sphere = new Vector4f();
                        Vector3f pos = atom.getPosition();
                        sphere.x = pos.x;
                        sphere.y = pos.y;
                        sphere.z = pos.z;
                        sphere.w = Chemistry.getElementVDWRadius(atom);
                        spheres.add(sphere);
                    }
                } else {
                    for (Residue residue : id.getResidues()) {
                        if (!residue.isSolvent() && !residue.isLigand()) {
                            for (Atom atom : residue.getAtoms()) {
                                Vector4f sphere = new Vector4f();
                                Vector3f pos = atom.getPosition();
                                sphere.x = pos.x;
                                sphere.y = pos.y;
                                sphere.z = pos.z;
                                sphere.w = Chemistry.getElementVDWRadius(atom);
                                spheres.add(sphere);
                            }
                        }
                    }
                }
                return spheres;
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
                buffer.setColors(data, colorProfile);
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
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }

        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/coloredSurface.vert",
                "/resources/shaders/coloredSurface.frag");
        
        return pg.getProgram(gl);
    }

    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        geomBuffer = surfaceManager.getSurface(structureSelection);
//        if (geomBuffer == null) {
//            // surface is not yet calculated
//            return;
//        }
//
//        gl.glEnableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glEnableClientState(GL2.GL_NORMAL_ARRAY);
//        gl.glEnableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        gl.glEnableClientState(GL2.GL_COLOR_ARRAY);
//        gl.glEnable(GL2.GL_CULL_FACE);
//        gl.glBlendFunc(GL2.GL_SRC_ALPHA, GL2.GL_ONE_MINUS_SRC_ALPHA);
//        //gl.glPolygonMode(GL2.GL_FRONT_AND_BACK, GL2.GL_LINE);
//
//        super.prepareRendering(gl);
//
//        int unifLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "toon");
//        boolean toon = RenderingOptionsPanelController.isToonShadingEnabled();
//        gl.glUniform1i(unifLoc, toon ? 1 : 0);
//
//        unifLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "alpha");
//        gl.glUniform1f(unifLoc, outerSurface ? renderableStructureSelection.getSurfaceOpacity() : 1);
//
//        gl.glCullFace(GL2.GL_FRONT);
//        gl.glDrawElements(GL2.GL_TRIANGLES, geomBuffer.getFacetsCount() * 3, GL2.GL_UNSIGNED_INT, 0);
//
//        if (outerSurface) {
//            gl.glEnable(GL2.GL_BLEND);
//        }
//        gl.glCullFace(GL2.GL_BACK);
//        gl.glDrawElements(GL2.GL_TRIANGLES, geomBuffer.getFacetsCount() * 3, GL2.GL_UNSIGNED_INT, 0);
//
//        gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, 0);
//        gl.glBindBuffer(GL2.GL_ELEMENT_ARRAY_BUFFER, 0);
//
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_NORMAL_ARRAY);
//        gl.glDisableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        gl.glDisableClientState(GL2.GL_COLOR_ARRAY);
//        gl.glDisable(GL2.GL_BLEND);
//        gl.glDisable(GL2.GL_CULL_FACE);
    }

    @Override
    public void invalidateGeomBuffers() {
        for (ColoredVertexBuffer buffers : surfaceManager.getAllBuffers()) {
            if (buffers != null) {
                buffers.invalidateGLBuffers();
            }
        }
    }
}
