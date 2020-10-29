package cz.caver.renderer.util;

import com.caversoft.clipplane.ClipPlane;
import com.caversoft.core.utilities.CodeUtils;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.objects.GLFactory;
import cz.caver.renderer.objects.GLObject;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.Map;
import org.openide.util.lookup.ServiceProvider;

/**
 * Manages images for clip planes. This class <b>is not</b> thread-safe.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = ClipPlaneImageManager.class)
public class ClipPlaneImageManager {
    
    /**
     * Clip plane images.
     */
    private Map<ClipPlane, BufferedImage> images = new HashMap<>();
    /**
     * Clip plane images.
     */
    private Map<ClipPlane, Float> scales = new HashMap<>();
    /**
     * Clip plane image textures.
     */
    private Map<ClipPlane, GLObject> textures = new HashMap<>();
    
    /**
     * Clears clip plane's image, i.e., the clip plane will be associated with
     * no image.
     * 
     * @param cp clip plane
     */
    public void clearClipPlaneImage(ClipPlane cp) {
        CodeUtils.requireNonNull(cp, "cp");
        
        images.remove(cp);
        scales.remove(cp);
        textures.remove(cp);
    }
    
    /**
     * Return the scale of a clip plane image.
     * 
     * @param cp clip plane
     * 
     * @return clip plane's image scale
     */
    public float getClipPlaneImageScale(ClipPlane cp) {
        CodeUtils.requireNonNull(cp, "cp");
        checkClipPlaneImage(cp);
        
        return scales.get(cp);
    }
    
    /**
     * Returns the width of a clip plane image.
     * 
     * @param cp clip plane
     * 
     * @return clip plane's image width
     */
    public float getClipPlaneImageWidth(ClipPlane cp) {
        CodeUtils.requireNonNull(cp, "cp");
        BufferedImage image = checkClipPlaneImage(cp);
        
        return image.getWidth();
    }
    
    /**
     * Returns the height of a clip plane image.
     * 
     * @param cp clip plane
     * 
     * @return clip plane's image height
     */
    public float getClipPlaneImageHeight(ClipPlane cp) {
        CodeUtils.requireNonNull(cp, "cp");
        BufferedImage image = checkClipPlaneImage(cp);
        
        return image.getHeight();
    }
    
    /**
     * Sets an {@code image} for a clip plane.
     * 
     * @param cp clip plane
     * @param image image
     * @param scale scale
     */
    public void setClipPlaneImage(ClipPlane cp, BufferedImage image, float scale) {
        CodeUtils.requireNonNull(cp, "cp");
        CodeUtils.requireNonNull(image, "image");
        
        images.put(cp, image);
        scales.put(cp, scale);
        textures.put(cp, null);
    }
    
    /**
     * Returns a texture for a clip plane for which an image was previously set.
     * The texture is created if it was not created before or it was removed as
     * of OpenGL context invalidation.
     * 
     * @param gl GL
     * @param cp clip plane
     * 
     * @return texture representing clip plane's image
     */
    public GLObject getClipPlaneTexture(GL2GL3 gl, ClipPlane cp) {
        CodeUtils.requireNonNull(gl, "gl");
        CodeUtils.requireNonNull(cp, "cp");
        BufferedImage image = checkClipPlaneImage(cp);
        
        return textures.computeIfAbsent(cp, cp2 -> createTexture(gl, image));
    }
    
    /**
     * Returns whether a clip plane has a texture.
     * 
     * @param cp
     * 
     * @return 
     */
    public boolean hasClipPlaneTexture(ClipPlane cp) {
        CodeUtils.requireNonNull(cp, "cp");
        
        return textures.containsKey(cp);
    }
    
    private GLObject createTexture(GL2GL3 gl, BufferedImage image) {
        AffineTransform at = new AffineTransform();
        at.concatenate(AffineTransform.getScaleInstance(1, -1));
        at.concatenate(AffineTransform.getTranslateInstance(0, -image.getHeight()));

        BufferedImage flipped = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = flipped.createGraphics();
        g.transform(at);
        g.drawImage(image, 0, 0, null);
        g.dispose();

        int[] data = new int[image.getWidth() * image.getHeight()];
        flipped.getRGB(0, 0, image.getWidth(), image.getHeight(), data, 0, image.getWidth());
        for (int i = 0; i < data.length; i++) {
            data[i] = (data[i] << 8) + (data[i] >>> 24);
        }

        GLObject texture = GLFactory.getInstance(gl).genTexture(gl);
        gl.glBindTexture(GL.GL_TEXTURE_2D, texture.id());

        gl.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_WRAP_S, GL.GL_CLAMP_TO_EDGE);
        gl.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_WRAP_T, GL.GL_CLAMP_TO_EDGE);

        gl.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_MIN_FILTER, GL.GL_LINEAR);
        gl.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_MAG_FILTER, GL.GL_LINEAR);

        gl.glTexImage2D(GL.GL_TEXTURE_2D, 0, GL.GL_RGBA, image.getWidth(), image.getHeight(),
                0, GL.GL_RGBA, GL2GL3.GL_UNSIGNED_INT_8_8_8_8, IntBuffer.wrap(data));

        gl.glBindTexture(GL.GL_TEXTURE_2D, 0);

        return texture;
    }
    
    /**
     * Invalidates OpenGL textures. The is supposed to be called when the OpenGL
     * context used to create the textures becomes invalid.
     */
    public void invalidateTextures() {
        textures.clear();
    }
    
    private BufferedImage checkClipPlaneImage(ClipPlane cp) {
        BufferedImage image = images.get(cp);
        if (image == null) {
            throw new IllegalStateException("image not set for clip plane " + cp);
        }
        return image;
    }
    
}
