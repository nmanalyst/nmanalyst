package cz.caver.renderer.strategy.selection;

import com.caversoft.color.Color;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.util.awt.gl2es2.TextRenderer;
import java.awt.Font;
import java.awt.geom.Rectangle2D;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.fixedfunc.GLMatrixFunc;
import com.jogamp.opengl.util.PMVMatrix;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.display.background.BackgroundColorController;
import cz.caver.renderer.state.RenderState;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * This strategy renders lables for completely selected residues.
 * 
 * @author xbezdeka
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class SelectionResidueLabelingStrategy extends SelectionRenderingStrategy {

    private TextRenderer textRenderer;
    private Font font;

    public SelectionResidueLabelingStrategy(Font font) {
        this.font = font;
    }

    @Override
    public int getLayer() {
        return TEXT_LAYER;
    }
    
    @Override
    public void render(GL2GL3 gl) {
        if (textRenderer == null) {
            textRenderer = new TextRenderer(font, 0.25f);
        }

        int[] viewport = new int[4];
        gl.glGetIntegerv(GL.GL_VIEWPORT, viewport, 0);

        int resX = viewport[2];
        int resY = viewport[3];

        DisplayManager dm = Lookup.getDefault().lookup(DisplayManager.class);
        Camera camera = dm.getCamera(DisplayType.DEFAULT);
        
        Matrix4f model = new Matrix4f(renderableStructureSelection.getRenderableStructure().getTransformation());
        Matrix4f view = new Matrix4f(camera.getMatrix());
        Matrix4f projection = new Matrix4f(camera.getProjectionMatrix());

        // FIXME do not use MatrixConverter and remove
        model.transpose();
        view.transpose();
        projection.transpose();
        
        // set space for text rendering, orthographic projection
        PMVMatrix pmv = new PMVMatrix();
        pmv.glMatrixMode(GLMatrixFunc.GL_PROJECTION);
        pmv.glLoadIdentity();
        pmv.glOrthof(0, resX, 0, resY, -1, 1);
        
        BackgroundColorController bcc = Lookup.getDefault().lookup(BackgroundColorController.class);
        Color bgColor = bcc.getColor();
        Color color = Color.WHITE;
        if (Color.areCloseColors(color, bgColor)) {
            color = new Color(Math.min(1, 1 - color.getR() + 0.2f), Math.min(1, 1 - color.getG() + 0.2f), Math.min(1, 1 - color.getB() + 0.2f));
        }
        
        RenderState rs = RenderStateManager.getInstance().getRenderState();
        rs.getDepthTest().setFunc(gl, GL.GL_ALWAYS);
        
        textRenderer.setColor(color.toColor());
        textRenderer.setSmoothing(true);
        textRenderer.begin3DRendering(pmv);
        
        List<Vector3f> atomPositions = getCurrentAtomPositions();
        
        // filter residues such that a residue is kept if it has some visible atom
        Set<Atom> filtered = filterManager.getFilteredAtoms(structureSelection.getStructure());
        Set<Residue> residues = structureSelection.getResidues().stream()
                .filter(r -> r.getAtoms().stream().anyMatch(a -> !filtered.contains(a)))
                .collect(Collectors.toSet());
        
        for (Residue r : residues) {
            Vector3f centroid = new Vector3f();
            for (Atom a : r.getAtoms()) {
                centroid.add(atomPositions.get(a.getId()));
            }
            centroid.scale(1.0f / (r.getAtoms().size()));

            Vector4f pos = new Vector4f(centroid.x, centroid.y, centroid.z - 0.005f, 1.0f);
            model.transform(pos);
            view.transform(pos);
            projection.transform(pos);

            String label;
            ResidueType rt = Chemistry.getResidueType(r.getIdentifier());
            if (rt != null) {
                label = rt.getShortcut();
            } else {
                label = r.getIdentifier();
            }
            label += String.valueOf(r.getSequenceNumber());
            Rectangle2D bounds = textRenderer.getBounds(label);

            int x = (int) (((pos.x / pos.w * .5f + .5f) * resX) - bounds.getWidth() * .5f);
            int y = (int) (((pos.y / pos.w * .5f + .5f) * resY) - bounds.getHeight() * .5f);
            float z = pos.z / pos.w;
            
            textRenderer.draw3D(label, x, y, z, 1.0f);
        }
        
        textRenderer.end3DRendering();
    }
    
}
