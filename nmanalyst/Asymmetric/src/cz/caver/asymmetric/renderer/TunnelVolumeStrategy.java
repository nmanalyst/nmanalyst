package cz.caver.asymmetric.renderer;

import com.caversoft.tunnel.model.Tunnel;
import cz.caver.asymmetric.macrogrid.MacroGrid;
import cz.caver.asymmetric.macrogrid.MacroGridController;
import cz.caver.asymmetric.macrogrid.MacroGridEvent;
import cz.caver.asymmetric.macrogrid.MacroGridEventListener;
import cz.caver.asymmetric.macrogrid.MacroGridSimilarityEvent;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.strategy.tunnel.TunnelRenderingStrategy;
import com.jogamp.opengl.GL2;
import cz.caver.renderer.renderable.RenderableTunnel;
import java.nio.ByteBuffer;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 *
 * @author Jan Byška (author01@nmanalyst.invalid)
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class TunnelVolumeStrategy extends TunnelRenderingStrategy implements MacroGridEventListener {

    // MacroGrid controller
    private MacroGridController controller;
    private Map<Tunnel, Map<SliceDirection, Map<Integer, ByteBuffer>>> buffers;
    private Map<Tunnel, Map<SliceDirection, Map<Integer, Integer>>> textures;

    private enum SliceDirection {

        X, Y, Z
    };

    /**
     * Strategy for rendering a real tunnel surface.
     */
    public TunnelVolumeStrategy() {
        controller = Lookup.getDefault().lookup(MacroGridController.class);
        controller.registerEventListener(this);
        buffers = new HashMap<>();
        textures = new HashMap<>();
    }

    @Override
    public void setTunnel(RenderableTunnel renderableTunnel) {
        super.setTunnel(renderableTunnel);
        Integer keyframe = tunnel.getStructure().getCurrentKeyframe();
        // compute the grid if not computed
        if (!controller.isGridComputed(tunnel, keyframe)) {
            controller.asyncGridComputaion(tunnel, keyframe);
        }
    }

    /**
     * Attaches the proper shaders for sphere rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }
        
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/volume.vert",
                "/resources/shaders/volume.frag");
        GLSLProgram program = pg.getDebugProgram(gl, "Volume: 2DBasic");
        
        return program;
    }

    /**
     * MacroGrid rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        System.err.println("TunnelVolumeStrategy not ported to modern GL yet");
//        int keyframe = tunnel.getStructure().getCurrentKeyframe();
//
//        int slices = 400;
//
//        MacroGrid grid = controller.getComputedGrid(tunnel, keyframe);
//        if (grid == null) {
//            // the grid is not computed yet
//            return;
//        }
//        
//        gl.glColor3f(1.f, 0, 0);
//        renderWireCube(gl, grid.getMin(), grid.getMax(), 5.0f);
//        renderPoint(gl, grid.getMin());
//
//        prepareRendering(gl);
//
//        // determine viewing direction
//        DisplayManager manager = Lookup.getDefault().lookup(DisplayManager.class);
//        Camera camera = manager.getCamera(DisplayType.DEFAULT);
//        Vector3f viewVector = camera.getLookV();
//
//        if (Math.abs(viewVector.x) > Math.abs(viewVector.y) && Math.abs(viewVector.x) > Math.abs(viewVector.z)) {
//            int size = Math.max(grid.getVoxelsCount().y, grid.getVoxelsCount().z);
//            drawSlices(grid, slices, size, SliceDirection.X, viewVector.x < 0, gl);
//            System.out.println("XXX - " + (viewVector.x > 0 ? "positive" : "negative"));
//        } else if (Math.abs(viewVector.y) > Math.abs(viewVector.x) && Math.abs(viewVector.y) > Math.abs(viewVector.z)) {
//            int size = Math.max(grid.getVoxelsCount().x, grid.getVoxelsCount().z);
//            drawSlices(grid, slices, size, SliceDirection.Y, viewVector.y < 0, gl);
//            System.out.println("YYY - " + (viewVector.y > 0 ? "positive" : "negative"));
//        } else if (Math.abs(viewVector.z) > Math.abs(viewVector.x) && Math.abs(viewVector.z) > Math.abs(viewVector.y)) {
//            int size = Math.max(grid.getVoxelsCount().x, grid.getVoxelsCount().y);
//            // switch looking vector for z
//            drawSlices(grid, slices, size, SliceDirection.Z, viewVector.z > 0, gl);
//            System.out.println("ZZZ - " + (viewVector.z < 0 ? "positive" : "negative"));
//        }
    }

    private void drawSlices(MacroGrid grid, int slices, int size, SliceDirection direction, boolean positive, GL2 gl) {
        float dPos = 0, start = 0, dStep, alpha, texture, length = 0, DIM = 0, min = 0;

        switch (direction) {
            case X:
                start = grid.getMin().x;
                min = grid.getMin().x;
                length = grid.getMax().x - grid.getMin().x;
                DIM = grid.getVoxelsCount().x;
                break;
            case Y:
                start = grid.getMin().y;
                min = grid.getMin().y;
                length = grid.getMax().y - grid.getMin().y;
                DIM = grid.getVoxelsCount().y;
                break;
            case Z:
                start = grid.getMin().z;
                min = grid.getMin().z;
                length = grid.getMax().z - grid.getMin().z;
                DIM = grid.getVoxelsCount().z;
                break;
        }
        dStep = length / slices;

        // reverse order according to positive or negative direction
        gl.glEnable(GL2.GL_TEXTURE_2D);
        gl.glEnable(GL2.GL_BLEND);
        //gl.glBlendFunc(GL2.GL_ONE, GL2.GL_ONE_MINUS_SRC_ALPHA);
        for (int slice = positive ? 0 : slices - 1;
                (positive && slice < slices) || (!positive && slice >= 0);
                slice += positive ? 1 : -1) {

            dPos = slice * dStep + start + dStep/2;

            texture = ((dPos - min) / length) * DIM;
            int texID = (int) texture;
            alpha = texture - texID;

            // create and bind the texture
            if (!textures.containsKey(tunnel) || !textures.get(tunnel).containsKey(direction) || textures.get(tunnel).get(direction).get(texID) == null) {
                generateTexture(gl, tunnel, direction, texID, size);
            }
            if (!textures.containsKey(tunnel) || !textures.get(tunnel).containsKey(direction) || textures.get(tunnel).get(direction).get(texID >= DIM ? texID : texID + 1) == null) {
                generateTexture(gl, tunnel, direction, texID + 1, size);
            }

            if (!textures.containsKey(tunnel) || !textures.get(tunnel).containsKey(direction) || textures.get(tunnel).get(direction).get(texID) == null) {
                // textures not created
                continue;
            }

            if (!textures.containsKey(tunnel) || !textures.get(tunnel).containsKey(direction) || textures.get(tunnel).get(direction).get(texID >= DIM ? texID : texID + 1) == null) {
                // textures not created
                continue;
            }


            gl.glActiveTexture(GL2.GL_TEXTURE0);
            gl.glBindTexture(GL2.GL_TEXTURE_2D, textures.get(tunnel).get(direction).get(texID));
            // set parameters
            gl.glTexParameteri(GL2.GL_TEXTURE_2D, GL2.GL_TEXTURE_MAG_FILTER, GL2.GL_LINEAR);
            gl.glTexParameteri(GL2.GL_TEXTURE_2D, GL2.GL_TEXTURE_MIN_FILTER, GL2.GL_LINEAR);

            gl.glActiveTexture(GL2.GL_TEXTURE1);
            gl.glBindTexture(GL2.GL_TEXTURE_2D, textures.get(tunnel).get(direction).get(texID >= DIM ? texID : texID + 1));
            // set parameters
            gl.glTexParameteri(GL2.GL_TEXTURE_2D, GL2.GL_TEXTURE_MAG_FILTER, GL2.GL_LINEAR);
            gl.glTexParameteri(GL2.GL_TEXTURE_2D, GL2.GL_TEXTURE_MIN_FILTER, GL2.GL_LINEAR);

            // draw quad
            switch (direction) {
                case X:
                    gl.glBegin(GL2.GL_QUADS);
                    gl.glTexCoord3d(0.0, 0.0, alpha);
                    gl.glVertex3d(dPos, grid.getMin().y, grid.getMin().z);
                    gl.glTexCoord3d(0.0, grid.getVoxelsCount().y / (float) size, alpha);
                    gl.glVertex3d(dPos, grid.getMax().y, grid.getMin().z);
                    gl.glTexCoord3d(grid.getVoxelsCount().z / (float) size, grid.getVoxelsCount().y / (float) size, alpha);
                    gl.glVertex3d(dPos, grid.getMax().y, grid.getMax().z);
                    gl.glTexCoord3d(grid.getVoxelsCount().z / (float) size, 0.0, alpha);
                    gl.glVertex3d(dPos, grid.getMin().y, grid.getMax().z);
                    gl.glEnd();
                    break;
                case Y:
                    gl.glBegin(GL2.GL_QUADS);
                    gl.glTexCoord3d(0.0, 0.0, alpha);
                    gl.glVertex3d(grid.getMin().x, dPos, grid.getMin().z);
                    gl.glTexCoord3d(0.0, grid.getVoxelsCount().z / (float) size, alpha);
                    gl.glVertex3d(grid.getMin().x, dPos, grid.getMax().z);
                    gl.glTexCoord3d(grid.getVoxelsCount().x / (float) size, grid.getVoxelsCount().z / (float) size, alpha);
                    gl.glVertex3d(grid.getMax().x, dPos, grid.getMax().z);
                    gl.glTexCoord3d(grid.getVoxelsCount().x / (float) size, 0.0, alpha);
                    gl.glVertex3d(grid.getMax().x, dPos, grid.getMin().z);
                    gl.glEnd();
                    break;
                case Z:
                    gl.glBegin(GL2.GL_QUADS);
                    gl.glTexCoord3d(0.0, 0.0, alpha);
                    gl.glVertex3d(grid.getMax().x, grid.getMin().y, dPos);
                    gl.glTexCoord3d(0.0, grid.getVoxelsCount().y / (float) size, alpha);
                    gl.glVertex3d(grid.getMax().x, grid.getMax().y, dPos);
                    gl.glTexCoord3d(grid.getVoxelsCount().x / (float) size, grid.getVoxelsCount().y / (float) size, alpha);
                    gl.glVertex3d(grid.getMin().x, grid.getMax().y, dPos);
                    gl.glTexCoord3d(grid.getVoxelsCount().x / (float) size, 0.0, alpha);
                    gl.glVertex3d(grid.getMin().x, grid.getMin().y, dPos);
                    gl.glEnd();
                    break;
            }

            // delete texture from memory
            //gl.glDeleteTextures(1, textures, 0);
        }
        // disable blending and textures
        gl.glDisable(GL2.GL_BLEND);
        gl.glDisable(GL2.GL_TEXTURE_2D);
    }

    @Override
    public void gridComputed(MacroGridEvent event) {
//        MacroGrid grid = event.getGrid();
//
//        // compute X
//        int size = Math.max(grid.getVoxelsCount().y, grid.getVoxelsCount().z);
//        computeSlices(grid, tunnel, grid.getVoxelsCount().x, size, SliceDirection.X);
//
//        // compute Y
//        size = Math.max(grid.getVoxelsCount().x, grid.getVoxelsCount().z);
//        computeSlices(grid, tunnel, grid.getVoxelsCount().y, size, SliceDirection.Y);
//
//        // compute Z
//        size = Math.max(grid.getVoxelsCount().x, grid.getVoxelsCount().y);
//        computeSlices(grid, tunnel, grid.getVoxelsCount().z, size, SliceDirection.Z);
    }

    private void generateTexture(GL2 gl, Tunnel tunnel, SliceDirection direction, int slice, int size) {
        ByteBuffer buffer = null;
        if (buffers.containsKey(tunnel)) {
            buffer = buffers.get(tunnel).get(direction).get(slice);
        }
        if (buffer == null) {
            // the buffer is not computed yet
            return;
        }

        int[] textID = new int[1];
        gl.glGenTextures(1, textID, 0);
        gl.glBindTexture(GL2.GL_TEXTURE_2D, textID[0]);
        gl.glTexImage2D(GL.GL_TEXTURE_2D, 0, 4, size, size, 0, GL2.GL_RGBA, GL2.GL_UNSIGNED_BYTE, buffer);
        if (!textures.containsKey(tunnel)) {
            textures.put(tunnel, new EnumMap<SliceDirection, Map<Integer, Integer>>(SliceDirection.class));
        }
        if (!textures.get(tunnel).containsKey(direction)) {
            textures.get(tunnel).put(direction, new HashMap<Integer, Integer>());
        }
        textures.get(tunnel).get(direction).put(slice, textID[0]);
    }

    private void computeSlices(MacroGrid grid, Tunnel tunnel, int slices, int size, SliceDirection direction) {
        for (int slice = 0; slice < slices; slice++) {
            ByteBuffer buff = ByteBuffer.allocate(size * size * 4);
            for (int up = 0; up < size; up++) {
                for (int left = 0; left < size; left++) {
                    byte c = (byte) 0x00;
                    switch (direction) {
                        case X:
                            c = (byte) (grid.getVoxel(slice, up, left) ? 255 : 0);
                            break;
                        case Y:
                            c = (byte) (grid.getVoxel(left, slice, up) ? 255 : 0);
                            break;
                        case Z:
                            c = (byte) (grid.getVoxel(size - left, up, slice) ? 255 : 0);
                            break;
                    }

                    buff.put(c);
                    buff.put(c);
                    buff.put(c);
                    buff.put(c);
                }
            }
            buff.rewind();
            if (!buffers.containsKey(tunnel)) {
                buffers.put(tunnel, new EnumMap<SliceDirection, Map<Integer, ByteBuffer>>(SliceDirection.class));
            }
            if (!buffers.get(tunnel).containsKey(direction)) {
                buffers.get(tunnel).put(direction, new HashMap<Integer, ByteBuffer>());
            }
            buffers.get(tunnel).get(direction).put(slice, buff);
        }
    }

    /**
     * Renders a wire cube defined by two points.
     *
     * @param gl
     * @param min
     * @param max
     * @param lineWidth
     */
    private void renderWireCube(GL2 gl, Point3f min, Point3f max, float lineWidth) {
        gl.glLineWidth(lineWidth);
        gl.glBegin(GL2.GL_LINES);

        // all lines from MIN
        gl.glVertex3f(min.x, min.y, min.z);
        gl.glVertex3f(max.x, min.y, min.z);
        gl.glVertex3f(min.x, min.y, min.z);
        gl.glVertex3f(min.x, max.y, min.z);
        gl.glVertex3f(min.x, min.y, min.z);
        gl.glVertex3f(min.x, min.y, max.z);

        // all lines from MAX
        gl.glVertex3f(max.x, max.y, max.z);
        gl.glVertex3f(min.x, max.y, max.z);
        gl.glVertex3f(max.x, max.y, max.z);
        gl.glVertex3f(max.x, min.y, max.z);
        gl.glVertex3f(max.x, max.y, max.z);
        gl.glVertex3f(max.x, max.y, min.z);

        // all lines from (min,max,min)
        gl.glVertex3f(min.x, max.y, min.z);
        gl.glVertex3f(max.x, max.y, min.z);
        gl.glVertex3f(min.x, max.y, min.z);
        gl.glVertex3f(min.x, max.y, max.z);

        // all lines from (max,min,max)
        gl.glVertex3f(max.x, min.y, max.z);
        gl.glVertex3f(min.x, min.y, max.z);
        gl.glVertex3f(max.x, min.y, max.z);
        gl.glVertex3f(max.x, min.y, min.z);

        // the rest two vertical lines
        gl.glVertex3f(max.x, min.y, min.z);
        gl.glVertex3f(max.x, max.y, min.z);
        gl.glVertex3f(min.x, min.y, max.z);
        gl.glVertex3f(min.x, max.y, max.z);

        gl.glEnd();
        gl.glLineWidth(1);
    }

    private void renderPoint(GL2 gl, Point3f point) {
        gl.glPointSize(10.0f);
        gl.glBegin(GL2.GL_POINTS);
        gl.glVertex3f(point.x, point.y, point.z);
        gl.glEnd();
        gl.glPointSize(1.0f);
    }

    @Override
    public void gridRemoved(MacroGridEvent event) {
    }

    @Override
    public void similarityComputed(MacroGridSimilarityEvent event) {
    }

    @Override
    public void residueSimilarityComputed(MacroGridSimilarityEvent event) {
    }
}