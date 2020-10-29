package cz.caver.renderer.strategy.deprecated;

import com.caversoft.color.ColoringGlobalType;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.jogamp.opengl.GL2GL3;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceMode;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceType;
import cz.caver.controller.settings.SurfaceSettings;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.buffer.ColoredVertexBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import cz.caver.renderer.util.levelsetsurf.AbstractLSMSAdapter;
import cz.caver.renderer.util.levelsetsurf.AtomSurfaceBuffer;
import cz.caver.renderer.util.levelsetsurf.LSMSurfaceManager;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * Strategy for rendering surfaces and cavities calculated using LSMS algorithm.
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class LevelSetSurfaceStrategy extends StructureRenderingStrategy implements StructureModificationListener {

    private LSMSurfaceManager<Structure, AtomSurfaceBuffer> surfaceManager;
    private boolean outerSurface;

    public LevelSetSurfaceStrategy(int subdivision, int previewSubdivision, float probeSize, int smoothness, boolean outerSurface) {
        this.outerSurface = outerSurface;
        surfaceManager = new LSMSurfaceManager<>(
                outerSurface ? LevelSetSurfaceMode.STRUCTURE : LevelSetSurfaceMode.CAVITIES,
                subdivision, smoothness, previewSubdivision);
        this.transparent = outerSurface; // outer surface may be rendered transparently
        atomRadiusScale = 1f;
        highlightingRequirement = HighlightingRequirement.FORCE_DISABLE;

        surfaceManager.setAdapter(new AbstractLSMSAdapter<Structure, AtomSurfaceBuffer>() {
            @Override
            public Structure getStructure(Structure data) {
                return data;
            }

            @Override
            public List<Vector4f> getSphereList(Structure data) {
                SurfaceSettings settingsController = Lookup.getDefault().lookup(SurfaceSettings.class);

                float radiusToAdd = 0;

                if (settingsController.getSurfaceType(data) == LevelSetSurfaceType.SAS) {
                    radiusToAdd = probeSize / 2;
                }

                List<Vector4f> spheres = new ArrayList<>();
                for (Residue residue : data.getResidues()) {
                    if (!residue.isSolvent() && (outerSurface || !residue.isLigand())) {
                        for (Atom atom : residue.getAtoms()) {
                            Vector4f sphere = new Vector4f();
                            Vector3f pos = atom.getPosition();
                            sphere.x = pos.x;
                            sphere.y = pos.y;
                            sphere.z = pos.z;
                            sphere.w = Chemistry.getElementVDWRadius(atom) + radiusToAdd;
                            spheres.add(sphere);
                        }
                    }
                }
                return spheres;
            }

            @Override
            public float getProbeSize(Structure id) {
                return probeSize;
            }

            @Override
            public AtomSurfaceBuffer newBuffer(Mesh mesh) {
                return new AtomSurfaceBuffer(mesh);
            }

            @Override
            public void setColors(AtomSurfaceBuffer buffer, Structure data) {
                StructureColorController scc = Lookup.getDefault().lookup(StructureColorController.class);
                buffer.setColors(data, (StructureColorProfile) scc.getColorProfile(getColoringGroup(), data));
            }
        });

        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        sc.addStructureModificationListener(this);
        
        registerColorable(StructureColoringGroup.ATOMS_AND_BONDS, ColoringGlobalType.STRUCTURE);
    }

    public LSMSurfaceManager<Structure, AtomSurfaceBuffer> getSurfaceManager() {
        return this.surfaceManager;
    }

    public void recolor(Structure structure) {
        surfaceManager.recolor(structure);
        renderableStructure.setColorDirty(ColoringGlobalType.STRUCTURE, this, false);
    }

    public Mesh getMesh(Structure structure) {
        return surfaceManager.getSurface(structure).getMesh();
    }

    public FloatBuffer getColors(Structure structure) {
        return surfaceManager.getSurface(structure).getColors();
    }

    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        if (geomBuffer != null) {
            geomBuffer.generateGLBuffers(gl);
        }
    }

    @Override
    public void setStructure(RenderableStructure renderableStructure) {
        structure = renderableStructure.getStructure();
        super.setStructure(renderableStructure);
        surfaceManager.setCurrentId(structure);

        // recolor if needed
        if (renderableStructure.isColorDirty(ColoringGlobalType.STRUCTURE, this)) {
            recolor(structure);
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
//        geomBuffer = surfaceManager.getSurface(structure);
//        if (geomBuffer == null) {
//            // surface is not yet calculated.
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
//        gl.glUniform1f(unifLoc, outerSurface ? renderableStructure.getSurfaceOpacity() : 1);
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

    public void refreshSurface(Structure structure) {
        surfaceManager.refreshSurface(structure);
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        refreshSurface(structure);
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        refreshSurface(structure);
        RenderingRefresher.requestRefresh();
    }
    
}
