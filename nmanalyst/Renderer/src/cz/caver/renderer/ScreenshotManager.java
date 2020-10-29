package cz.caver.renderer;

import com.caversoft.color.Color;
import com.caversoft.configuration.Configuration;
import com.caversoft.log.Log;
import com.jogamp.opengl.GL;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.pipeline.Framebuffer;
import cz.caver.renderer.pipeline.Framebuffer.AttachmentType;
import cz.caver.renderer.util.RenderingUtils;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.awt.image.ColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.DataBufferInt;
import java.awt.image.Raster;
import java.awt.image.SinglePixelPackedSampleModel;
import java.awt.image.WritableRaster;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import javax.imageio.ImageIO;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.util.PMVMatrix;
import com.pulispace.ui.panorama.util.BigBufferedImage;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import javax.vecmath.Matrix4f;
import org.apache.commons.io.FilenameUtils;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Lookup;
import org.openide.util.RequestProcessor;
import org.openide.util.lookup.ServiceProvider;

/**
 * Rendering pre- and post- processor which captures content of the default
 * framebuffer and saves it to a file. MSAA is supported.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@ServiceProvider(service = ScreenshotManager.class)
public class ScreenshotManager implements RenderingPreProcessor, RenderingPostProcessor {
    
    private static final int MAX_NOT_TILED_PIXELS = 4096 * 2048;
    private static final int TILE_SIZE = 2048;
    
    private static final String PROGRESS_TAKING = "Taking screenshot";
    private static final String PROGRESS_WRITING = "Writing screenshot";
    
    private static Log log = new Log(ScreenshotManager.class);
    
    private Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
    
    /**
     * Screenshot framebuffer and image parameters.
     */
    private int width;
    private int height;
    private int samples;
    private Color background;
    private boolean transparent;
    private boolean tiled;
    private File file;
    /**
     * Whether we are rendering screenshot.
     */
    private boolean active = false;
    /**
     * OpenGL resources.
     */
    private int[] viewport = new int[4];
    private Framebuffer renderFbo;
    private Framebuffer imageFbo;
    /**
     * Previous camera and render manager settings.
     */
    private Matrix4f tmpProjection = new Matrix4f();
    private Color tmpBackground;
    private Framebuffer tmpFramebuffer;
    private boolean tmpTransparent;
    private RenderingQuality tmpQuality;
    /**
     * Tiled rendering fields.
     */
    private int tile;
    private int xTileCount;
    private int yTileCount;
    private File[] tileFiles;
    /**
     * Progress handle.
     */
    private ProgressHandle ph;

    public ScreenshotManager() {
        File tmpDir = new File(System.getProperty("java.io.tmpdir"), "ca-screenshots");
        if (!tmpDir.exists()) {
            tmpDir.mkdir();
        }
    }
    
    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public int getSamples() {
        return samples;
    }

    public Color getBackground() {
        return background;
    }

    public boolean isTransparent() {
        return transparent;
    }
    
    public boolean isActive() {
        return active;
    }
    
    public void requestScreenshot(File file, int width, int height, boolean transparent, Color background) {
        active = true;
        samples = 4;
        if (width * height > MAX_NOT_TILED_PIXELS) {
            // init tiled capture
            tiled = true;
            tile = 0;
            xTileCount = (int) Math.ceil(width / (double) TILE_SIZE);
            yTileCount = (int) Math.ceil(height / (double) TILE_SIZE);
            tileFiles = new File[xTileCount * yTileCount];
            this.width = width / xTileCount;
            this.height = height / yTileCount;
        } else {
            tiled = false;
            this.width = width;
            this.height = height;
        }
        this.file = file;
        this.background = background;
        this.transparent = transparent;
        
        ph = ProgressHandleFactory.createHandle(PROGRESS_TAKING);
        ph.start();
    }
    
    @Override
    public void preProcess(GL2GL3 gl) {
        if (!active) {
            return;
        }
        
        // create capture frame buffers
        imageFbo = Framebuffer.newColorFramebuffer(gl, width, height, GL.GL_RGBA8);
        renderFbo = new Framebuffer(gl, width, height, samples,
                AttachmentType.TEXTURE, GL.GL_RGBA8,
                AttachmentType.RENDERBUFFER, GL.GL_DEPTH_COMPONENT24);
        
        // set framebuffer and HIGH quality
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        tmpFramebuffer = rm.getFramebuffer();
        rm.setFramebuffer(renderFbo);
        rm.reshape(gl, width, height);
        tmpQuality = rm.getQuality();
        rm.setQuality(RenderingQuality.HIGH);
        
        // setup viewport
        gl.glGetIntegerv(GL.GL_VIEWPORT, viewport, 0);
        gl.glViewport(0, 0, width, height);
        
        // set background color
        if (!transparent) {
            tmpBackground = (Color) configuration.getParameter("BACKGROUND_COLOR");
            configuration.setParameter("BACKGROUND_COLOR", background);
        }
        
        // set transparency
        tmpTransparent = rm.isTransparent();
        rm.setTransparent(transparent);
        
        if (tiled) {
            setTileProjection();
            ph.setDisplayName(PROGRESS_TAKING
                    + " (" + (tile + 1) + "/" + (xTileCount * yTileCount) + ")");
        }
    }
    
    private void setTileProjection() {
        // set projection for tiled rendering
        DisplayManager dm = Lookup.getDefault().lookup(DisplayManager.class);
        Camera camera = dm.getCamera(DisplayType.DEFAULT);
        
        // store previous projection
        tmpProjection.set(camera.getProjectionMatrix2());
        
        int m = tile % xTileCount;
        int n = yTileCount - tile / xTileCount - 1;
        float left = camera.getNearLeft();
        float bottom = camera.getNearBottom();
        float near = camera.getNearPlane();
        float far = camera.getFarPlane();
        float xShift = (camera.getNearRight() - left) / xTileCount;
        float yShift = (camera.getNearTop() - bottom) / yTileCount;
        
        PMVMatrix pmv = new PMVMatrix();
        pmv.glLoadIdentity();
        if (camera.isOrtho()) {
            pmv.glOrthof(left + m * xShift, left + (m + 1) * xShift,
                    bottom + n * yShift, bottom + (n + 1) * yShift,
                    near, far);
        } else {
            pmv.glFrustumf(left + m * xShift, left + (m + 1) * xShift,
                    bottom + n * yShift, bottom + (n + 1) * yShift,
                    near, far);
        }

        // take the matrix back
        float[] projFloats = new float[16];
        pmv.multPMvMatrixf(projFloats, 0);

        Matrix4f projection = new Matrix4f(projFloats);
        projection.transpose();
        
        camera.setProjectionMatrix2(projection);
    }
    
    @Override
    public void postProcess(GL2GL3 gl) {
        if (active) {
            // save screenshot
            File screenshotFile;
            if (tiled) {
                // get tile tmp filename
                String tileFilename = FilenameUtils.getName(file.getName())
                        + "." + (tile + 1)
                        + "." + FilenameUtils.getExtension(file.getName());
                tileFiles[tile] = new File(file.getParent(), tileFilename);
                screenshotFile = tileFiles[tile];
            } else {
                active = false;
                screenshotFile = file;
            }
            if (transparent) {
                saveScreenshotTransparent(gl, screenshotFile);
            } else {
                saveScreenshot(gl, screenshotFile);
            }
            
            // restore render manager state
            RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
            rm.setFramebuffer(tmpFramebuffer);
            rm.setTransparent(tmpTransparent);
            rm.reshape(gl, viewport[2], viewport[3]);
            rm.setQuality(tmpQuality);
            // restore OpenGL state
            gl.glViewport(0, 0, viewport[2], viewport[3]);
            
            // finish processing
            if (tiled) {
                // restore camera projection
                DisplayManager dm = Lookup.getDefault().lookup(DisplayManager.class);
                Camera camera = dm.getCamera(DisplayType.DEFAULT);
                camera.setProjectionMatrix2(tmpProjection);
                // request next tile or combine tiles
                tile++;
                active = tile < (xTileCount * yTileCount);
                if (active) {
                    RenderingRefresher.requestRefresh();
                } else {
                    // last tile
                    combineTiles();
                }
            } else {
                active = false;
                ph.finish();
            }
        }
    }

    private void saveScreenshot(GL2GL3 gl, File file) {
        ByteBuffer bb = ByteBuffer.allocate(width * height * 3);
        
        configuration.setParameter("BACKGROUND_COLOR", tmpBackground);

        // resolve multisampled to readable
        renderFbo.bindRead(gl);
        imageFbo.bindDraw(gl);
        
        gl.glBlitFramebuffer(0, 0, width, height,
                0, 0, width, height,
                GL.GL_COLOR_BUFFER_BIT, GL.GL_NEAREST);
        
        renderFbo.unbindRead(gl);
        imageFbo.unbindDraw(gl);
        
        // read rendered image into RAM
        imageFbo.bind(gl);

        gl.glPixelStorei(GL.GL_PACK_ALIGNMENT, 1);
        gl.glPixelStorei(GL.GL_UNPACK_ALIGNMENT, 1);
        gl.glReadPixels(0, 0, width, height, GL.GL_RGB, GL.GL_UNSIGNED_BYTE, bb);

        // restore OpenGL state changes
        imageFbo.unbind(gl);
        
        // destroy OpenGL resources        
        imageFbo.destroy(gl);
        renderFbo.destroy(gl);
        
        // fill the byte array
        byte[] b = new byte[bb.remaining()];
        bb.get(b, 0, b.length);

        try {
            // array is allocated to the length of bytearray b / 3 (because each pixel has 3 values - RGB)
            int[] array = new int[b.length / 3];

            // each byte is represented with a sign so it is necessary to make an unsigned byte (+256)
            // each pixel has 3 elements (RGB - 3 bytes) and is represented by an INT number (4 bytes)
            // 1 byte = ZEROS
            // 2 byte = R (<< 16)
            // 3 byte = G (<< 8)
            // 4 byte = B (<< 0)

            for (int i = 0; i < b.length; i = i + 3) {
                //int j = (height - (i / width) - 1) * (width);
                //j = Math.max(j, 0);
                int rowStart = width * (height - 1 - ((i / 3) / width));

                array[((i / 3) % width) + rowStart] = (((256 + b[i]) << 16) | ((256 + b[i + 1]) << 8) | ((256 + b[i + 2])));
            }

            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            image.setRGB(0, 0, width, height, array, 0, width);

            ImageIO.write(image, FilenameUtils.getExtension(file.getName()), file);
        } catch (IOException ex) {
            log.error("Writing screenshot to disk failed", ex);
        }
    }
    
    private void saveScreenshotTransparent(GL2GL3 gl, File file) {
        ByteBuffer bb = ByteBuffer.allocate(width * height * 4);
        
        // resolve multisampled to readable using fragment shader
        imageFbo.bind(gl);
        
        int renderColorTex = renderFbo.getColorAttachment(0).getAttachmentObject();
        gl.glBindTexture(GL2GL3.GL_TEXTURE_2D_MULTISAMPLE, renderColorTex);
        
        GLSLProgram resolveProgram = new GLSLProgramGenerator()
                .addVertexShaderResource("/resources/shaders/dp/quad.vert")
                .addFragmentShaderResource("/resources/shaders/transparentScreen.frag")
                .getProgram(gl);
        
        resolveProgram.use();
        resolveProgram.setUniform("colorTex", 0);
        
        RenderingUtils.renderFullscreenQuad(gl, resolveProgram);
        
        // FIXME take RenderStateManager into account, something like program unuse
        gl.glUseProgram(0);
        
        gl.glBindTexture(GL2GL3.GL_TEXTURE_2D_MULTISAMPLE, 0);
        
        resolveProgram.delete(gl);
        
        // read rendered image into RAM
        gl.glPixelStorei(GL.GL_PACK_ALIGNMENT, 1);
        gl.glPixelStorei(GL.GL_UNPACK_ALIGNMENT, 1);
        gl.glReadPixels(0, 0, width, height, GL.GL_RGBA, GL.GL_UNSIGNED_BYTE, bb);

        // restore previous OpenGL state
        imageFbo.unbind(gl);
        
        // destroy OpenGL resources
        imageFbo.destroy(gl);
        renderFbo.destroy(gl);
        
        // fill the byte array
        byte[] b = new byte[bb.remaining()];
        bb.get(b, 0, b.length);

        try {
            byte[] pixels = b;
            int[] result = new int[height * width];

            final int pixelLength = 4;
            for (int pixel = 0, row = 0, col = 0; pixel < pixels.length; pixel += pixelLength) {
                int argb = getARGBValue(pixels, pixel);

                result[(height - row - 1) * width + col] = argb;
                col++;
                if (col == width) {
                    col = 0;
                    row++;
                }
            }

            int[] bitMasks = new int[] { 0xff0000, 0xff00, 0xff, 0xff000000 };
            SinglePixelPackedSampleModel sm = new SinglePixelPackedSampleModel(
                    DataBuffer.TYPE_INT, width, height, bitMasks);
            DataBufferInt db = new DataBufferInt(result, result.length);
            WritableRaster wr = Raster.createWritableRaster(sm, db, new Point());
            BufferedImage outputImage = new BufferedImage(ColorModel.getRGBdefault(), wr, false, null);

            ImageIO.write(outputImage, FilenameUtils.getExtension(file.getName()), file);
        } catch (IOException ex) {
            log.error("Writing screenshot to disk failed", ex);
        }
    }
    
    private void combineTiles() {
        Runnable r = () -> {
            ph.setDisplayName(PROGRESS_WRITING);
            try {
                // create screenshot image
                File tmpDir = new File(System.getProperty("java.io.tmpdir"), "ca-screenshots");
                int imageType = (transparent) ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
                BigBufferedImage bbi = BigBufferedImage.create(tmpDir,
                        xTileCount * width, yTileCount * height, imageType);
                
                // draw tiles
                for (int t = 0; t < xTileCount * yTileCount; t++) {
                    int tx = t % xTileCount;
                    int ty = t / xTileCount;
                    BufferedImage ti = ImageIO.read(tileFiles[t]);
                    bbi.getGraphics().drawImage(ti, tx * width, ty * height, null);
                }
                
                // write drawn file
                ImageIO.write(bbi, FilenameUtils.getExtension(file.getName()), file);
            } catch (IOException ex) {
                log.error("Writing screenshot to disk failed", ex);
            } finally {
                // delete tile files
                for (File f : tileFiles) {
                    f.delete();
                }
            }
        };
        
        RequestProcessor rp = RequestProcessor.getDefault();
        RequestProcessor.Task task = rp.create(r);
        
        task.addTaskListener(t -> {
            ph.finish();
        });
        
        task.schedule(0);
    }

    private int getARGBValue(byte[] pixels, int pixel) {
        if (pixel >= pixels.length) {
            return 0;
        }

        int argb = 0;
        argb += (((int) pixels[pixel + 3] & 0xff) << 24); // alpha
        argb += ((int) pixels[pixel + 2] & 0xff); // blue
        argb += (((int) pixels[pixel + 1] & 0xff) << 8); // green
        argb += (((int) pixels[pixel + 0] & 0xff) << 16); // red

        return argb;
    }
    
}
