package cz.caver.renderer.strategy.structure;

import com.caversoft.color.ColoringGlobalType;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.utilities.MathUtilities;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.symmetry.SymmetryController;
import com.caversoft.structure.symmetry.SymmetryListener;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GL4;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceMode;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceType;
import cz.caver.controller.settings.SurfaceSettings;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.buffer.ColoredVertexBuffer;
import cz.caver.renderer.effect.Effect;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import cz.caver.renderer.state.CullFaceState;
import cz.caver.renderer.state.RenderState;
import cz.caver.renderer.strategy.TransparentRenderingStrategy;
import cz.caver.renderer.util.levelsetsurf.AbstractLSMSAdapter;
import cz.caver.renderer.util.levelsetsurf.AtomSurfaceBuffer;
import cz.caver.renderer.util.levelsetsurf.LSMSurfaceManager;
import java.io.IOException;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * Strategy for rendering surfaces and cavities calculated using LSMS algorithm.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class TransparentLevelSetSurfaceStrategy extends StructureRenderingStrategy implements
        TransparentRenderingStrategy, StructureModificationListener, SymmetryListener {

    /**
     * Symmetry controller.
     */
    private final SymmetryController symmetryController = Lookup.getDefault().lookup(SymmetryController.class);
    
    /**
     * Makes identity of chains stronger, chains need to be from same structure.
     */
    private static class ChainID {

        private final Chain chain;

        public ChainID(Chain chain) {
            this.chain = chain;
        }

        public Chain getChain() {
            return chain;
        }

        @Override
        public boolean equals(Object obj) {
            if (obj == null) {
                return false;
            }
            if (!(obj instanceof ChainID)) {
                return false;
            }
            final ChainID chainId = (ChainID) obj;
            return chain.getStructure().equals(chainId.chain.getStructure())
                    && chain.equals(chainId.chain);
        }

        @Override
        public int hashCode() {
            int hash = 7;
            hash = 79 * hash + chain.getStructure().hashCode();
            hash = 79 * hash + chain.hashCode();
            return hash;
        }

    }
    
    /**
     * Identity matrix.
     */
    private static final Matrix4f IDENTITY;
    /**
     * Preview surface manager.
     */
    private LSMSurfaceManager<Structure, AtomSurfaceBuffer> previewSurfaceManager;
    /**
     * Structure surface manager.
     */
    private LSMSurfaceManager<Structure, AtomSurfaceBuffer> structureSurfaceManager;
    /**
     * Per-chain surface manager.
     */
    private LSMSurfaceManager<ChainID, AtomSurfaceBuffer> chainSurfaceManager;
    /**
     * Per-chain surface manager for modified chains.
     */
    private LSMSurfaceManager<ChainID, AtomSurfaceBuffer> modifiedChainSurfaceManager;
    /**
     * Chain IDs.
     */
    private Map<Structure, Set<ChainID>> structureChainIds = new HashMap<>();
    /**
     * Chain IDs of modified chains.
     */
    private Map<Structure, Set<ChainID>> structureModifiedChainIds = new HashMap<>();
    
    // TODO remove in release3
    private boolean outerSurface;

    static {
        IDENTITY = new Matrix4f();
        IDENTITY.setIdentity();
    }
    
    public TransparentLevelSetSurfaceStrategy(int subdivision, int previewSubdivision, float probeSize,
            int smoothness, boolean outerSurface) {
        
        this.outerSurface = outerSurface;

        LevelSetSurfaceMode mode = outerSurface ? LevelSetSurfaceMode.STRUCTURE : LevelSetSurfaceMode.CAVITIES;
        previewSurfaceManager = new LSMSurfaceManager<>(mode, previewSubdivision, smoothness);
        structureSurfaceManager = new LSMSurfaceManager<>(mode, subdivision, smoothness);
        chainSurfaceManager = new LSMSurfaceManager<>(mode, subdivision, smoothness);
        modifiedChainSurfaceManager = new LSMSurfaceManager<>(mode, subdivision, smoothness);
        
        transparent = outerSurface; // outer surface may be rendered transparently
        atomRadiusScale = 1f;
        highlightingRequirement = HighlightingRequirement.FORCE_DISABLE;

        previewSurfaceManager.setAdapter(new StructureIDAnalyzer(probeSize));
        structureSurfaceManager.setAdapter(new StructureIDAnalyzer(probeSize));
        chainSurfaceManager.setAdapter(new ChainIDAnalyzer(subdivision, probeSize));
        modifiedChainSurfaceManager.setAdapter(new ChainIDAnalyzer(subdivision, probeSize));

        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        sc.addStructureModificationListener(this);
        symmetryController.addSymmetryListener(this);

        registerColorable(StructureColoringGroup.SURFACE, ColoringGlobalType.STRUCTURE);
    }

    private class StructureIDAnalyzer extends AbstractLSMSAdapter<Structure, AtomSurfaceBuffer> {

        private final float probeSize;

        public StructureIDAnalyzer(float probeSize) {
            this.probeSize = probeSize;
        }

        @Override
        public Structure getStructure(Structure id) {
            return id;
        }

        @Override
        public List<Vector4f> getSphereList(Structure id) {
            return TransparentLevelSetSurfaceStrategy.getSphereList(probeSize, id.getResidues());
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

    }

    private class ChainIDAnalyzer extends AbstractLSMSAdapter<ChainID, AtomSurfaceBuffer> {

        private final int maxSubdivision;
        private final float probeSize;

        public ChainIDAnalyzer(int maxSubdivision, float probeSize) {
            this.maxSubdivision = maxSubdivision;
            this.probeSize = probeSize;
        }

        @Override
        public Structure getStructure(ChainID id) {
            return id.getChain().getStructure();
        }

        @Override
        public Chain getChain(ChainID id) {
            return id.getChain();
        }

        @Override
        public List<Vector4f> getSphereList(ChainID id) {
            return TransparentLevelSetSurfaceStrategy.getSphereList(probeSize, id.getChain().getResidues());
        }

        @Override
        public float getProbeSize(ChainID id) {
            return probeSize;
        }

        @Override
        public Integer getSubdivision(ChainID id) {
            Chain chain = id.getChain();
            Set<ChainID> chainIds = structureChainIds.get(chain.getStructure());

            int maxVoxelCount = 4 * maxSubdivision * maxSubdivision * maxSubdivision;
            int chainSurfaceCount = chainIds.size();
            int maxChainVoxelCount = maxVoxelCount / chainSurfaceCount;

            int maxResidueCount = 0;
            for (ChainID chainId : chainIds) {
                maxResidueCount = Math.max(maxResidueCount, chainId.getChain().getResidueCount());
            }

            int subdivision = (int) Math.cbrt((0.3 + 0.7 * chain.getResidueCount() / maxResidueCount)
                    * maxChainVoxelCount);
            return Math.min(subdivision, maxSubdivision);
        }

        @Override
        public AtomSurfaceBuffer newBuffer(Mesh mesh) {
            return new AtomSurfaceBuffer(mesh);
        }

        @Override
        public void setColors(AtomSurfaceBuffer buffer, ChainID data) {
            Structure s = getStructure(data);
            StructureColorController scc = Lookup.getDefault().lookup(StructureColorController.class);
            buffer.setColors(s, (StructureColorProfile) scc.getColorProfile(getColoringGroup(), s));
        }

    }

    private static List<Vector4f> getSphereList(float probeSize, Collection<Residue> residues) {
        SurfaceSettings surfaceSettings = Lookup.getDefault().lookup(SurfaceSettings.class);
        
        float radiusExt = 0;
        Optional<Residue> residue = residues.stream().findAny();        
        if (residue.isPresent()
                && surfaceSettings.getSurfaceType(residue.get().getStructure()) == LevelSetSurfaceType.SAS) {
            radiusExt = probeSize / 2;
        }

        List<Vector4f> spheres = new ArrayList<>();
        for (Residue r : residues) {
            if (r.isAminoAcid() || r.isNucleobase()) {
                for (Atom a : r.getAtoms()) {
                    Vector4f sphere = new Vector4f();
                    Vector3f pos = a.getPosition();
                    sphere.x = pos.x;
                    sphere.y = pos.y;
                    sphere.z = pos.z;
                    sphere.w = Chemistry.getElementVDWRadius(a) + radiusExt;
                    spheres.add(sphere);
                }
            }
        }

        return spheres;
    }

    public void recolor(Structure structure) {
        previewSurfaceManager.recolor(structure);
        structureSurfaceManager.recolor(structure);

        // AJ: removed ability to show surfaces of individual chains
//        Set<ChainID> modifiedChainIds = structureModifiedChainIds.get(structure);
//        modifiedChainIds.forEach(modifiedChainSurfaceManager::recolor);
        
        // AJ: removed ability to show surfaces of individual chains
//        Set<ChainID> chainIds = structureChainIds.get(structure);
//        chainIds.stream()
//                .filter(cid -> !modifiedChainIds.contains(cid))
//                .forEach(chainSurfaceManager::recolor);

        renderableStructure.setColorDirty(ColoringGlobalType.STRUCTURE, this, false);
    }

    @Override
    public void setStructure(RenderableStructure rs) {
        super.setStructure(rs);

        // AJ: removed ability to show surfaces of individual chains
        // find chains that will have surface computed
//        Set<ChainID> chainIds = structureChainIds.get(structure);
//        if (chainIds == null) {
//            chainIds = new HashSet<>();
//            for (Chain chain : structure.getChains()) {
//                // skip non-base symmetry chains
//                if (!chain.isSymmetryBaseChain()) {
//                    continue;
//                }
//                // compute surface for chains with at least one amino acid residue
//                for (Residue r : chain.getResidues()) {
//                    if (r.isAminoAcid()) {
//                        chainIds.add(new ChainID(chain));
//                        break;
//                    }
//                }
//            }
//            structureChainIds.put(structure, chainIds);
//            structureModifiedChainIds.put(structure, new HashSet<>());
//        }

        if (structureSurfaceManager.getSurface(structure) == null /*getEitherAllOrNoneChainSurfaces(structure).isEmpty()*/) {
            previewSurfaceManager.setCurrentId(structure);
        } else if (previewSurfaceManager.getSurface(structure) != null) {
            // remove preview surface when detailed surface available
            previewSurfaceManager.removeSurface(structure);
        }
        
        structureSurfaceManager.setCurrentId(structure);

        // AJ: removed ability to show surfaces of individual chains
//        for (ChainID chainId : chainIds) {
//            chainSurfaceManager.setCurrentId(chainId);
//        }
        
        // AJ: removed ability to show surfaces of individual chains
//        Set<ChainID> modifiedChainIds = structureModifiedChainIds.get(structure);
//        for (ChainID chainId : modifiedChainIds) {
//            modifiedChainSurfaceManager.setCurrentId(chainId);
//        }

        // recolor if needed
        if (rs.isColorDirty(ColoringGlobalType.STRUCTURE, this)) {
            recolor(structure);
        }
    }

    @Override
    public void removeStructure(RenderableStructure rs) {
        structureSurfaceManager.refreshSurface(rs.getStructure());
        // AJ: removed ability to show surfaces of individual chains
//        structureChainIds.remove(rs.getStructure());
//        structureModifiedChainIds.remove(rs.getStructure());
    }

    @Override
    protected Effect generateEffect(GL2GL3 gl) throws IOException {
        return Effect.newEffectFromGLFX(gl, "/resources/effects/coloredSurface.glfx");
    }

    private Map<Chain, ColoredVertexBuffer> getEitherAllOrNoneChainSurfaces(Structure structure) {
        Map<Chain, ColoredVertexBuffer> surfaces = new HashMap<>();

        Set<ChainID> chainIds = structureChainIds.get(structure);
        if (chainIds == null) {
            // surface calculation did not started yet
            return Collections.emptyMap();
        }
        for (ChainID chainId : chainIds) {
            ColoredVertexBuffer surface = chainSurfaceManager.getSurface(chainId);
            if (surface == null) {
                // surface is not yet calculated
                return Collections.emptyMap();
            }
            surfaces.put(chainId.getChain(), surface);
        }
        
        // replace modified chain surfaces
        Set<ChainID> modifiedChainIds = structureModifiedChainIds.get(structure);
        for (ChainID chainId : modifiedChainIds) {
            ColoredVertexBuffer surface = modifiedChainSurfaceManager.getSurface(chainId);
            if (surface == null) {
                // surface is not yet calculated
                return Collections.emptyMap();
            }
            surfaces.put(chainId.getChain(), surface);
        }

        return surfaces;
    }
    
    private Map<Chain, ColoredVertexBuffer> getOriginalChainSurfaces() {
        Map<Chain, ColoredVertexBuffer> surfaces = new HashMap<>();
        
        Set<ChainID> chainIds = structureChainIds.get(structure);
        for (ChainID chainId : chainIds) {
            ColoredVertexBuffer surface = chainSurfaceManager.getSurface(chainId);
            surfaces.put(chainId.getChain(), surface);
        }
        
        return surfaces;
    }

    @Override
    public void render(GL2GL3 gl) {
        // AJ: removed ability to show surfaces of individual chains
//        Map<Chain, ColoredVertexBuffer> surfaces =
//                new TreeMap<>(getEitherAllOrNoneChainSurfaces(structure));
        
        ColoredVertexBuffer surface = structureSurfaceManager.getSurface(structure);
        ColoredVertexBuffer preview = previewSurfaceManager.getSurface(structure);
        if (preview != null && surface != null /*!surfaces.isEmpty()*/) {
            // remove preview surface after calculation of chain surfaces
            previewSurfaceManager.removeSurface(structure);
            preview = null;
        }

        if (preview == null && surface == null /*surfaces.isEmpty()*/) {
            // there are no surfaces to render
            return;
        }
    
        // setup OpenGL state
        RenderStateManager rsm = RenderStateManager.getInstance();
        RenderState rs = rsm.getRenderState();

        CullFaceState cfs = rs.setCullFaceEnabled(gl, true);

        prepareRendering(gl, BASIC_TECHNIQUE);
        
        GLSLUsableProgram program = GLSLUsableProgram.getCurrent();
        boolean toon = RenderingOptionsPanelController.isToonShadingEnabled();
        program.setUniform("toon", toon ? 1 : 0);
        program.setUniform("alpha", outerSurface ? renderableStructure.getSurfaceOpacity() : 1);
        
        // coloring symmetries by chains, not for preview
        boolean colorByChain = false; /*!surfaces.isEmpty()
                && StructureColorController.getDefault().CHAIN_COLORING_TYPE.equals(colorProfile.getColoringType())*/
        program.setUniform("colorByChain", colorByChain);
        
        // AJ: removed ability to show surfaces of individual chains
//        List<SurfaceBuffer> buffers = getSurfaceBuffers(preview, surfaces);
        
//        GLSLUniformManager um = GLSLUniformManager.getInstance();
//        Matrix4f model = renderableStructure.getTransformation();
//        Matrix4f symmetry = new Matrix4f();
        
        // AJ: removed ability to show surfaces of individual chains
//        for (SurfaceBuffer sb : buffers) {
            // update model matrix
//            if (!sb.getSymmetry().epsilonEquals(IDENTITY, 0.001f)) {
//                symmetry.mulTransposeLeft(model, sb.getSymmetry());
//                um.setModelMatrix(symmetry);
//                um.setGlobalUniforms(gl, program);
//            }
            
//            if (colorByChain) {
//                Color color = ChainColoringStrategy.getColor(sb.chain, colorProfile);
//                program.setUniform("chainColor", color.getR(), color.getG(), color.getB());
//            }
            
            // render buffer
            ColoredVertexBuffer buffer = surface != null ? surface : preview; /*sb.getBuffer()*/
            
            if (!buffer.hasGLBuffers()) {
                buffer.generateGLBuffers(gl);
            }
            
            bindBuffer(buffer);

            // render back faces since clip plane might be enabled
            cfs.setMode(gl, GL.GL_FRONT);
            gl.glDrawElements(GL.GL_TRIANGLES, buffer.getFacetsCount() * 3, GL.GL_UNSIGNED_INT, 0);

            if (outerSurface) {
                rs.setBlendEnabled(gl, true);
                rs.getBlend().setFunc(gl, GL.GL_SRC_ALPHA, GL.GL_ONE_MINUS_SRC_ALPHA);
            }

            cfs.setMode(gl, GL.GL_BACK);
            gl.glDrawElements(GL.GL_TRIANGLES, buffer.getFacetsCount() * 3, GL.GL_UNSIGNED_INT, 0);
            
            buffer.unbind();
//        }
    }
    
    @Override
    public void renderTransparent(GL4 gl, int backDepthTex) {
        /*List<SurfaceBuffer> buffers*/ ColoredVertexBuffer buffer = prepareRenderingImpl(gl, DEPTH_PEELING_TECHNIQUE, 0);
        if (buffer == null) {
            return;
        }

        gl.glActiveTexture(GL.GL_TEXTURE0);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, backDepthTex);

        GLSLUsableProgram prog = GLSLUsableProgram.getCurrent();
        prog.setUniform("backDepthTex", 0);

        renderImpl(gl, buffer);
    }

    @Override
    public void renderTransparent(GL4 gl, int backDepthTex, int frontDepthTex) {
        /*List<SurfaceBuffer> buffers*/ ColoredVertexBuffer buffer = prepareRenderingImpl(gl, DEPTH_PEELING_TECHNIQUE, 1);
        if (buffer == null) {
            return;
        }

        gl.glActiveTexture(GL.GL_TEXTURE0);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, backDepthTex);
        gl.glActiveTexture(GL.GL_TEXTURE1);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, frontDepthTex);

        GLSLUsableProgram prog = GLSLUsableProgram.getCurrent();
        prog.setUniform("backDepthTex", 0);
        prog.setUniform("frontDepthTex", 1);

        renderImpl(gl, buffer);
    }

    private ColoredVertexBuffer /*List<SurfaceBuffer>*/ prepareRenderingImpl(GL2GL3 gl, String techniqueName, int pass) {
        // AJ: removed ability to show surfaces of individual chains
//        Map<Chain, ColoredVertexBuffer> surfaces
//                = new TreeMap<>(getEitherAllOrNoneChainSurfaces(structure));
        
        ColoredVertexBuffer surface = structureSurfaceManager.getSurface(structure);
        ColoredVertexBuffer preview = previewSurfaceManager.getSurface(structure);
        if (preview != null && surface != null /*!surfaces.isEmpty()*/) {
            // remove preview surface after calculation of chain surfaces
            previewSurfaceManager.removeSurface(structure);
            preview = null;
        }

        if (preview == null && surface == null /*surfaces.isEmpty()*/) {
            // there are no surfaces to render
            return null;
        }
        
        // check GL buffers
        if (preview != null) {
            if (!preview.hasGLBuffers()) {
                preview.generateGLBuffers(gl);
            }
        } else {
            // AJ: removed ability to show surfaces of individual chains
//            for (ColoredVertexBuffer buffer : surfaces.values()) {
//                if (!buffer.hasGLBuffers()) {
//                    buffer.generateGLBuffers(gl);
//                }
//            }
            if (!surface.hasGLBuffers()) {
                surface.generateGLBuffers(gl);
            }
        }
        
        prepareRendering(gl, techniqueName, pass);
        
        // AJ: removed ability to show surfaces of individual chains
//        return getSurfaceBuffers(preview, surfaces);
        return surface != null ? surface : preview;
    }

    private List<SurfaceBuffer> getSurfaceBuffers(ColoredVertexBuffer preview, Map<Chain, ColoredVertexBuffer> surfaces) {
        List<Matrix4f> symmetries = structure.getSymmetries().stream()
                .map(s -> s.getMatrix())
                .collect(Collectors.toList());
        
        Map<Integer, Set<Chain>> symmetryChains = symmetryController.getSymmetryChains(structure);         
        
        List<SurfaceBuffer> buffers = new ArrayList<>(structure.getChainCount());
        if (!symmetryChains.isEmpty() && !surfaces.isEmpty()) {
            Map<Chain, Matrix4f> chainSymmetries = new HashMap<>(structure.getChainCount());
            for (Map.Entry<Integer, Set<Chain>> sc : symmetryChains.entrySet()) {
                Matrix4f symmetry = symmetries.get(sc.getKey());
                for (Chain c : sc.getValue()) {
                    chainSymmetries.put(c, symmetry);
                }
            }
            
            // symmetry base chains and modified symmetry chains
            for (Map.Entry<Chain, ColoredVertexBuffer> s : surfaces.entrySet()) {
                buffers.add(new SurfaceBuffer(s.getKey(), IDENTITY, s.getValue()));
                chainSymmetries.remove(s.getKey());
            }
            
            // other (non-modified) symmetry chains
            Map<Chain, ColoredVertexBuffer> originalSurfaces = getOriginalChainSurfaces();
            for (Map.Entry<Chain, Matrix4f> cs : chainSymmetries.entrySet()) {
                Chain baseChain = symmetryController.getOriginalChain(cs.getKey());
                buffers.add(new SurfaceBuffer(cs.getKey(), cs.getValue(), originalSurfaces.get(baseChain)));
            }
        } else if (!surfaces.isEmpty()) {
            // chains without symmetries (1AON) or symmetries are disabled
            for (Map.Entry<Chain, ColoredVertexBuffer> s : surfaces.entrySet()) {
                Chain chain = s.getKey();
                // TODO move condition to getEitherAllOrNoneChainSurfaces
                if (chain.isSymmetryBaseChain()) {
                    buffers.add(new SurfaceBuffer(chain, IDENTITY, s.getValue()));
                }
            }
        } else {
            // preview
            buffers.add(new SurfaceBuffer(IDENTITY, preview));
        }
        
        return buffers;
    }
    
    private void renderImpl(GL2GL3 gl, ColoredVertexBuffer buffer /*List<SurfaceBuffer> buffers*/) {
        // setup OpenGL state
        RenderStateManager rsm = RenderStateManager.getInstance();
        RenderState rs = rsm.getRenderState();

        rs.setCullFaceEnabled(gl, false);

        GLSLProgram prog = GLSLUsableProgram.getCurrent();
        prog.setUniform("toon", RenderingOptionsPanelController.isToonShadingEnabled());
        prog.setUniform("alpha", MathUtilities.sqrt(renderableStructure.getSurfaceOpacity()));
        
        // AJ: removed ability to show surfaces of individual chains
        // coloring symmetries by chains, not for preview
        boolean colorByChain = false; /*buffers.get(0).getChain() != null
                && StructureColorController.getDefault().CHAIN_COLORING_TYPE.equals(colorProfile.getColoringType())*/
        prog.setUniform("colorByChain", colorByChain);
        
        // AJ: removed ability to show surfaces of individual chains
//        GLSLUniformManager um = GLSLUniformManager.getInstance();
//        Matrix4f model = renderableStructure.getTransformation();
//        Matrix4f symmetry = new Matrix4f();
        
//        for (SurfaceBuffer sb : buffers) {
            // update model matrix
//            if (!sb.getSymmetry().epsilonEquals(IDENTITY, 0.001f)) {
//                symmetry.mulTransposeLeft(model, sb.getSymmetry());
//                um.setModelMatrix(symmetry);
//                um.setGlobalUniforms(gl, prog);
//            }
            
//            if (colorByChain) {
//                Color color = ChainColoringStrategy.getColor(sb.chain, colorProfile);
//                prog.setUniform("chainColor", color.getR(), color.getG(), color.getB());
//            }
            
//            ColoredVertexBuffer buffer = sb.getBuffer();
            
            bindBuffer(buffer);
            gl.glDrawElements(GL.GL_TRIANGLES, buffer.getFacetsCount() * 3, GL.GL_UNSIGNED_INT, 0);
            buffer.unbind();
//        }
    }
    
    private static class SurfaceBuffer {
        
        private Chain chain;
        private Matrix4f symmetry;
        private ColoredVertexBuffer buffer;

        // preview
        public SurfaceBuffer(Matrix4f symmetry, ColoredVertexBuffer buffer) {
            this(null, symmetry, buffer);
        }
        
        public SurfaceBuffer(Chain chain, Matrix4f symmetry, ColoredVertexBuffer buffer) {
            this.chain = chain;
            this.symmetry = new Matrix4f(symmetry);
            this.symmetry.setM33(1f);
            this.buffer = buffer;
        }

        public Chain getChain() {
            return chain;
        }
        
        public Matrix4f getSymmetry() {
            return symmetry;
        }

        public ColoredVertexBuffer getBuffer() {
            return buffer;
        }
        
    }
    
    @Override
    public void invalidateGeomBuffers() {
        for (ColoredVertexBuffer buffers : chainSurfaceManager.getAllBuffers()) {
            if (buffers != null) {
                buffers.invalidateGLBuffers();
            }
        }
        for (ColoredVertexBuffer buffers : modifiedChainSurfaceManager.getAllBuffers()) {
            if (buffers != null) {
                buffers.invalidateGLBuffers();
            }
        }
    }
    
    /*
     * Events handling
     */
    
    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        // AJ: removed ability to show surfaces of individual chains
//        refreshSurface(structure, getModifiedChains(addedElements));
        refreshSurface(structure);
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        // AJ: removed ability to show surfaces of individual chains
//        refreshSurface(structure, getModifiedChains(removedElements));
        refreshSurface(structure);
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void symmetriesAdded(Structure structure) {
        // AJ: removed ability to show surfaces of individual chains
//        Set<ChainID> modifiedChainIds = structureModifiedChainIds.get(structure);
//        if (modifiedChainIds == null) {
//            return;
//        }
//        
//        // refresh base chain surfaces that were modified
//        Iterator<ChainID> chainIdIt = modifiedChainIds.iterator();
//        while (chainIdIt.hasNext()) {
//            ChainID chainId = chainIdIt.next();
//            if (chainId.getChain().isSymmetryBaseChain() && modifiedChainIds.contains(chainId)) {
//                modifiedChainSurfaceManager.removeSurface(chainId);
//                chainSurfaceManager.refreshSurface(chainId);
//                chainIdIt.remove();
//            }
//        }
    }

    @Override
    public void symmetriesRemoved(Structure structure) {
        // AJ: removed ability to show surfaces of individual chains
//        Set<ChainID> modifiedChainIds = structureModifiedChainIds.get(structure);
//        if (modifiedChainIds == null) {
//            return;
//        }
//        
//        // remove modified surfaces of symmetry chains
//        Iterator<ChainID> chainIdIt = modifiedChainIds.iterator();
//        while (chainIdIt.hasNext()) {
//            ChainID chainId = chainIdIt.next();
//            if (!chainId.getChain().isSymmetryBaseChain()) {
//                modifiedChainSurfaceManager.removeSurface(chainId);
//                chainIdIt.remove();
//            }
//        }
    }
    
    public void refreshSurface(Structure structure) {
        // AJ: removed ability to show surfaces of individual chains
//        refreshSurface(structure, Collections.<Chain>emptySet());
        structureSurfaceManager.refreshSurface(structure);
    }
    
    private void refreshSurface(Structure structure, Set<Chain> chains) {
        Set<ChainID> chainIds = structureChainIds.get(structure);
        if (chainIds == null) {
            return;
        }
        
        Set<ChainID> modifiedChainIds = structureModifiedChainIds.get(structure);
        
        // refresh surfaces for base chains
        Set<Chain> newChains = new HashSet<>(chains);
        for (ChainID chainId : chainIds) {
            Chain chain = chainId.getChain();
            // refresh only modifed chains
            if (chains.contains(chain)) {
                if (!modifiedChainIds.contains(chainId)) {
                    modifiedChainIds.add(chainId);
                } else {
                    modifiedChainSurfaceManager.refreshSurface(chainId);
                }
                newChains.remove(chainId.getChain());
            }
        }
        
        // refresh surfaces for symmetry chains
        for (ChainID chainId : modifiedChainIds) {
            Chain chain = chainId.getChain();
            // refresh only modifed chains
            if (chains.contains(chain)) {
                modifiedChainSurfaceManager.refreshSurface(chainId);
                newChains.remove(chainId.getChain());
            }
        }
        
        // add surfaces for newly modified symmetry chains
        for (Chain chain : newChains) {
            modifiedChainIds.add(new ChainID(chain));
        }
    }
    
    private Set<Chain> getModifiedChains(List<? extends StructureElement> elements) {
        Set<Chain> chains = new HashSet<>();
        for (StructureElement e : elements) {
            if (e instanceof Atom) {
                Atom a = (Atom) e;
                // track only amino acids and nucleobases
                if (a.getResidue().isAminoAcid() || a.getResidue().isNucleobase()) {
                    chains.add(a.getChain());
                }
            } else if (e instanceof Residue) {
                Residue r = (Residue) e;
                // track only amino acids and nucleobases
                if (r.isAminoAcid() || r.isNucleobase()) {
                    chains.add(r.getChain());
                }
            } else if (e instanceof Chain) {
                Chain chain = (Chain) e;
                // refresh only symmetry base chains
                if (chain.isSymmetryBaseChain()) {
                    chains.add((Chain) e);
                }
            }
        }
        return chains;
    }
    
    /*
     * Mesh export
     */
    
    public ColoredMesh getMesh(Structure structure) {
        // AJ: removed ability to show surfaces of individual chains
//        Map<Chain, ColoredVertexBuffer> surfaces = getEitherAllOrNoneChainSurfaces(structure);
//        if (surfaces.isEmpty()) {
//            return null;
//        }
//        
//        List<SurfaceBuffer> buffers = getSurfaceBuffers(null, surfaces);
//
//        List<Mesh> meshes = new ArrayList<>();
//        List<FloatBuffer> allColors = new ArrayList<>();
        
        ColoredVertexBuffer buffer = structureSurfaceManager.getSurface(structure);
        if (buffer == null) {
            return null;
        }

        // AJ: removed ability to show surfaces of individual chains
//        for (SurfaceBuffer sb : buffers) {
            ColoredVertexBuffer b = buffer;/*sb.getBuffer()*/
            Mesh mesh = b.getMesh();
            FloatBuffer colors = b.getColors();
            
            // AJ: removed ability to show surfaces of individual chains
//            // add mesh
//            Matrix4f symmetry = sb.getSymmetry();
//            if (!sb.getSymmetry().epsilonEquals(IDENTITY, 0.001f)) {
//                mesh = mesh.transform(symmetry, true);
//            }
//            meshes.add(mesh);
            
            // AJ: removed ability to show surfaces of individual chains
            // add colors
//            if (StructureColorController.getDefault().CHAIN_COLORING_TYPE.equals(colorProfile.getColoringType())) {
//                // coloring by chain is done in shader
//                Color color = ChainColoringStrategy.getColor(sb.chain, colorProfile);
//                
//                FloatBuffer chainColors = FloatBuffer.allocate(colors.capacity());
//                for (int i = 0; i < colors.capacity() / 3; i++) {
//                    chainColors.put(color.getR());
//                    chainColors.put(color.getG());
//                    chainColors.put(color.getB());
//                }
//                chainColors.rewind();
//                
//                allColors.add(chainColors);
//            } else {
//                allColors.add(colors);
//            }
//        }

        // AJ: removed ability to show surfaces of individual chains
//        Mesh mergedMesh = new Mesh();
//        for (Mesh mesh : meshes) {
//            mergedMesh = mergedMesh.join(mesh);
//        }
//
//        FloatBuffer mergedColors = FloatBuffer.allocate(mergedMesh.getVertices().size() * 3);
//        for (FloatBuffer chainColors : allColors) {
//            chainColors.rewind();
//            mergedColors.put(chainColors);
//        }

        // AJ: removed ability to show surfaces of individual chains
//        return new ColoredMesh(mergedMesh, mergedColors);
        return new ColoredMesh(mesh, colors);
    }

    public static class ColoredMesh {

        private final Mesh mesh;
        private final FloatBuffer colors;

        public ColoredMesh(Mesh mesh, FloatBuffer colors) {
            this.mesh = mesh;
            this.colors = colors;
        }

        public Mesh getMesh() {
            return mesh;
        }

        public FloatBuffer getColors() {
            return colors;
        }

    }
    
}
