package cz.caver.renderer.pipeline;

import com.jogamp.opengl.GL;
import cz.caver.renderer.objects.GLFactory;
import cz.caver.renderer.objects.GLObject;
import java.util.HashMap;
import java.util.Map;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GL3;
import cz.caver.renderer.util.GLFormatUtils;

/**
 * A class encapsulating basic work with OpenGL FBO. It enables creating FBO,
 * attaching renderbuffer or texture attachments and supports also situations
 * when the underlying resources must be resized.
 * The class is used, e.g., in <code>DepthPeelingPipeline</code> class.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class Framebuffer {
    
    public enum Type {
        DEFAULT, FBO
    }
    
    private Type type;
    private int width;
    private int height;
    private int samples;
    /**
     * FBO id
     */
    private GLObject fbo;
    /**
     * Color attachments
     */
    private Map<Integer, Attachment> colorAttachments = new HashMap<>();
    /**
     * Depth attachments
     */
    private Attachment depthAttachment;
    
    /**
     * Instance of default framebuffer.
     */
    private static Framebuffer defaultFramebuffer;
    
    /**
     * Create framebuffer representing default OpenGL framebuffer.
     */
    private Framebuffer(GL2GL3 gl) {
        type = Type.DEFAULT;
        
        // Get properties of OpenGL default framebuffer
        int params[] = new int[4];
        gl.glGetIntegerv(GL.GL_VIEWPORT, params, 0);
        width = params[2];
        height = params[3];
        
        gl.glGetIntegerv(GL.GL_SAMPLES, params, 0);
        samples = params[0];
    }
    
    public Framebuffer(GL2GL3 gl, int width, int height) {
        this(gl, width, height, 1);
    }
    
    public Framebuffer(GL2GL3 gl, int width, int height, int samples) {
        type = Type.FBO;
        this.width = width;
        this.height = height;
        this.samples = samples;
        
        // Create new framebuffer object
        GLFactory factory = GLFactory.getInstance(gl);
        fbo = factory.genFramebuffer(gl);
    }
    
    public Framebuffer(GL2GL3 gl, int width, int height, int samples,
            AttachmentType colorType, int colorFormat, AttachmentType depthType, int depthFormat) {
        this(gl, width, height, samples);
        
        // Create color attachment
        Attachment colorAttachment = newColorAttachment(gl, 0, colorType, width, height, samples, colorFormat);
        colorAttachments.put(0, colorAttachment);
        
        // Create depth attachment
        depthAttachment = newDepthAttachment(gl, depthType, width, height, samples, depthFormat);
    }
    
    private Attachment newColorAttachment(GL2GL3 gl, int index, AttachmentType type,
            int width, int height, int samples, int format) {
        GLObject object;
        if (type == AttachmentType.RENDERBUFFER) {
            object = newRenderbuffer(gl, width, height, samples, format);
        } else /* type == AttachmentType.TEXTURE */ {
            object = newTexture(gl, width, height, samples, format);
        }
        attachColorAttachment(gl, index, type, object.id());
        return new Attachment(type, object, format);
    }
    
    private Attachment newDepthAttachment(GL2GL3 gl, AttachmentType type, int width, int height, int samples, int format) {
        GLObject object;
        if (type == AttachmentType.RENDERBUFFER) {
            object = newRenderbuffer(gl, width, height, samples, format);
        } else {
            object = newTexture(gl, width, height, samples, format);
        }
        attachDepthAttachment(gl, type, object.id());
        return new Attachment(type, object, format);
    }
    
    private GLObject newRenderbuffer(GL2GL3 gl, int width, int height, int samples, int format) {
        GLFactory factory = GLFactory.getInstance(gl);
        // Create new renderbuffer
        GLObject buffer = factory.genRenderbuffer(gl);
        gl.glBindRenderbuffer(GL.GL_RENDERBUFFER, buffer.id());
        // Create renderbuffer storage
        if (samples == 1) {
            gl.glRenderbufferStorage(GL.GL_RENDERBUFFER, format, width, height);
        } else {
            gl.glRenderbufferStorageMultisample(GL.GL_RENDERBUFFER, samples, format, width, height);
        }
        // Restore OpenGL state
        gl.glBindRenderbuffer(GL.GL_RENDERBUFFER, 0);
        return buffer;
    }
    
    private GLObject newTexture(GL2GL3 gl, int width, int height, int samples, int format) {
        GLFactory factory = GLFactory.getInstance(gl);
        // Create new texture
        GLObject texture = factory.genTexture(gl);
        if (samples == 1) {
            int baseFormat = GLFormatUtils.getBaseFormat(format);
            int baseType = GLFormatUtils.getBaseType(format);
            gl.glBindTexture(GL.GL_TEXTURE_2D, texture.id());
            gl.glTexImage2D(GL.GL_TEXTURE_2D, 0, format, width, height, 0, baseFormat, baseType, null);
            gl.glBindTexture(GL.GL_TEXTURE_2D, 0);
        } else {
            // GL 3.2 and higher only codepath
            gl.glBindTexture(GL3.GL_TEXTURE_2D_MULTISAMPLE, texture.id());
            gl.glTexImage2DMultisample(GL3.GL_TEXTURE_2D_MULTISAMPLE, samples, format, width, height, true);
            gl.glBindTexture(GL3.GL_TEXTURE_2D_MULTISAMPLE, 0);
        }
        return texture;
    }
    
    public static Framebuffer getDefault(GL2GL3 gl) {
        if (defaultFramebuffer == null) {
            defaultFramebuffer = new Framebuffer(gl);
        }
        return defaultFramebuffer;
    }
    
    /**
     * Create framebuffer containing one non-multisampled renderbuffer color attachment.
     * 
     * @param gl
     * @param width
     * @param height
     * @param format
     * @return 
     */
    public static Framebuffer newColorFramebuffer(GL2GL3 gl, int width, int height, int format) {
        return newColorFramebuffer(gl, width, height, AttachmentType.RENDERBUFFER, format);
    }
    
    /**
     * Create framebuffer containing one non-multisampled color attachment.
     * 
     * @param gl
     * @param width
     * @param height
     * @param type
     * @param format
     * @return 
     */
    public static Framebuffer newColorFramebuffer(GL2GL3 gl, int width, int height, AttachmentType type, int format) {
        return newColorFramebuffer(gl, width, height, 1, type, format);
    }
    
    public static Framebuffer newColorFramebuffer(GL2GL3 gl, int width, int height, int samples, AttachmentType type, int format) {
        Framebuffer framebuffer = new Framebuffer(gl, width, height, samples);
        framebuffer.createColorAttachment(gl, 0, type, format);
        return framebuffer;
    }
    
    public static Framebuffer newDepthFramebuffer(GL2GL3 gl, int width, int height, int format) {
        return newDepthFramebuffer(gl, width, height, AttachmentType.RENDERBUFFER, format);
    }
    
    public static Framebuffer newDepthFramebuffer(GL2GL3 gl, int width, int height, AttachmentType type, int format) {
        return newDepthFramebuffer(gl, width, height, 1, type, format);
    }
    
    public static Framebuffer newDepthFramebuffer(GL2GL3 gl, int width, int height, int samples, AttachmentType type, int format) {
        Framebuffer framebuffer = new Framebuffer(gl, width, height, samples);
        framebuffer.createDepthAttachment(gl, type, format);
        return framebuffer;
    }
    
    /*public static Framebuffer newFramebuffer(GL2 gl, int width, int height, int samples, int colorAttachment, int depthAttachment) {
        Framebuffer framebuffer = new Framebuffer(gl, width, height, samples);
        framebuffer.addColorAttachment(gl, 0, colorAttachment);
        framebuffer.addDepthAttachment(gl, depthAttachment);
        return framebuffer;
    }
    
    public static Framebuffer newFramebuffer(GL2 gl, int width, int height, int samples, int colorAttachment, AttachmentType depthType, int depthFormat) {
        Framebuffer framebuffer = new Framebuffer(gl, width, height, samples);
        framebuffer.addColorAttachment(gl, 0, colorAttachment);
        framebuffer.createDepthAttachment(gl, depthType, depthFormat);
        return framebuffer;
    }*/
    
    private static int getAttachmentFormat(GL2GL3 gl, AttachmentType type, int samples, int object) {
        int params[] = new int[1];
        if (type == AttachmentType.RENDERBUFFER) {
            gl.glBindRenderbuffer(GL.GL_RENDERBUFFER, object);
            gl.glGetRenderbufferParameteriv(GL.GL_RENDERBUFFER, GL.GL_RENDERBUFFER_INTERNAL_FORMAT, params, 0);
            gl.glBindRenderbuffer(GL.GL_RENDERBUFFER, 0);
        } else /* type == AttachmentType.TEXTURE */ {
            int target = (samples > 1) ? GL3.GL_TEXTURE_2D_MULTISAMPLE : GL.GL_TEXTURE_2D;
            gl.glBindTexture(target, object);
            gl.glGetTexLevelParameteriv(target, 0, GL2GL3.GL_TEXTURE_INTERNAL_FORMAT, params, 0);
            gl.glBindTexture(target, 0);
        }
        return params[0];
    }
    
    public Type getType() {
        return type;
    }
    
    public boolean isDefault() {
        return type == Type.DEFAULT;
    }
    
    public boolean isFBO() {
        return type == Type.FBO;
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
    
    public int getFramebufferObject() {
        return fbo.id();
    }
    
    public Attachment getColorAttachment(int index) {
        return colorAttachments.get(index);
    }
    
    public Attachment getDepthAttachment() {
        return depthAttachment;
    }
    
    public boolean hasColorAttachment(int index) {
        return colorAttachments.containsKey(index);
    }
    
    public boolean hasDepthAttachment() {
        return depthAttachment != null;
    }
    
    public void addColorAttachment(GL2GL3 gl, int index, AttachmentType type, int object) {
        int format = getAttachmentFormat(gl, type, samples, object);
        attachColorAttachment(gl, index, type, object);
        colorAttachments.put(index, new Attachment(type, object, format));
    }
    
    public void removeColorAttachment(GL2GL3 gl, int index) {
        detachColorAttachment(gl, index);
        Attachment attachment = colorAttachments.remove(index);
        if (attachment.isOwned()) {
            attachment.destroy(gl);
        }
    }
    
    public void setColorAttachment(GL2GL3 gl, int index, AttachmentType type, int object) {
        attachColorAttachment(gl, index, type, object);
        colorAttachments.get(index).setObject(object);
    }
    
    public void createColorAttachment(GL2GL3 gl, int index, AttachmentType type, int format) {
        Attachment attachment = newColorAttachment(gl, index, type, width, height, samples, format);
        colorAttachments.put(index, attachment);
    }
    
    private void attachColorAttachment(GL2GL3 gl, int index, AttachmentType type, int object) {
        gl.glBindFramebuffer(GL.GL_FRAMEBUFFER, fbo.id());
        // Attach the color attachment
        if (type == AttachmentType.RENDERBUFFER) {
            // Attach renderbuffer to framebuffer
            gl.glFramebufferRenderbuffer(GL.GL_FRAMEBUFFER, GL.GL_COLOR_ATTACHMENT0 + index, GL.GL_RENDERBUFFER, object);
        } else {
            // Attach texture to framebuffer
            int target = (samples > 1) ? GL3.GL_TEXTURE_2D_MULTISAMPLE : GL.GL_TEXTURE_2D;
            gl.glFramebufferTexture2D(GL.GL_FRAMEBUFFER, GL.GL_COLOR_ATTACHMENT0 + index, target, object, 0);
        }
        // Restore OpenGL state
        gl.glBindFramebuffer(GL.GL_FRAMEBUFFER, 0);
    }
    
    private void detachColorAttachment(GL2GL3 gl, int index) {
        gl.glBindFramebuffer(GL.GL_FRAMEBUFFER, fbo.id());
        // Detach the color attachment
        gl.glFramebufferRenderbuffer(GL.GL_FRAMEBUFFER, GL.GL_COLOR_ATTACHMENT0 + index, GL.GL_RENDERBUFFER, 0);
        // Restore OpenGL state
        gl.glBindFramebuffer(GL.GL_FRAMEBUFFER, 0);
    }
    
    public void addDepthAttachment(GL2GL3 gl, AttachmentType type, int object) {
        int format = getAttachmentFormat(gl, type, samples, object);
        attachDepthAttachment(gl, type, object);
        depthAttachment = new Attachment(type, object, format);
    }
    
    public void setDepthAttachment(GL2GL3 gl, AttachmentType type, int object) {
        attachDepthAttachment(gl, type, object);
        depthAttachment.setObject(object);
    }
    
    public void createDepthAttachment(GL2GL3 gl, AttachmentType type, int format) {
        depthAttachment = newDepthAttachment(gl, type, width, height, samples, format);
    }
    
    private void attachDepthAttachment(GL2GL3 gl, AttachmentType type, int object) {
        gl.glBindFramebuffer(GL.GL_FRAMEBUFFER, fbo.id());
        // Create and attach new color attachment
        if (type == AttachmentType.RENDERBUFFER) {
            // Attach renderbuffer to framebuffer
            gl.glFramebufferRenderbuffer(GL.GL_FRAMEBUFFER, GL.GL_DEPTH_ATTACHMENT, GL.GL_RENDERBUFFER, object);
        } else {
            // Attach texture to framebuffer
            int target = (samples > 1) ? GL3.GL_TEXTURE_2D_MULTISAMPLE : GL.GL_TEXTURE_2D;
            gl.glFramebufferTexture2D(GL.GL_FRAMEBUFFER, GL.GL_DEPTH_ATTACHMENT, target, object, 0);
        }
        // Restore OpenGL state
        gl.glBindFramebuffer(GL.GL_FRAMEBUFFER, 0);
    }
    
    public void bind(GL2GL3 gl) {
        bind(gl, GL.GL_FRAMEBUFFER);
    }
    
    public void bindRead(GL2GL3 gl) {
        bind(gl, GL.GL_READ_FRAMEBUFFER);
    }
    
    public void bindDraw(GL2GL3 gl) {
        bind(gl, GL.GL_DRAW_FRAMEBUFFER);
    }
    
    private void bind(GL2GL3 gl, int target) {
        if (isFBO()) {
            gl.glBindFramebuffer(target, fbo.id());
        } else /* type == Type.DEFAULT */ {
            gl.glBindFramebuffer(target, 0);
        }
    }
    
    public void unbind(GL2GL3 gl) {
        unbind(gl, GL.GL_FRAMEBUFFER);
    }
    
    public void unbindRead(GL2GL3 gl) {
        unbind(gl, GL.GL_READ_FRAMEBUFFER);
    }
    
    public void unbindDraw(GL2GL3 gl) {
        unbind(gl, GL.GL_DRAW_FRAMEBUFFER);
    }
    
    private void unbind(GL2GL3 gl, int target) {
        gl.glBindFramebuffer(target, 0);
    }
    
    public void reshape(GL2GL3 gl, int width, int height) {
        if (type == Type.FBO) {
            destroyAttachments(gl);
            for (Map.Entry<Integer, Attachment> ca : colorAttachments.entrySet()) {
                Attachment attachment = ca.getValue();
                if (!attachment.isOwned()) {
                    continue;
                }
                attachment = newColorAttachment(gl, ca.getKey(), attachment.getType(), width, height, samples, attachment.getFormat());
                ca.setValue(attachment);
            }
            if (depthAttachment != null) {
                if (depthAttachment.isOwned()) {
                    depthAttachment = newDepthAttachment(gl, depthAttachment.getType(), width, height, samples, depthAttachment.getFormat());
                }
            }
        }
        this.width = width;
        this.height = height;
    }
    
    public void destroy(GL2GL3 gl) {
        destroyAttachments(gl);
        gl.glDeleteFramebuffers(1, new int[] { fbo.release() }, 0);
    }
    
    private void destroyAttachments(GL2GL3 gl) {
        for (Attachment attachment : colorAttachments.values()) {
            if (attachment.isOwned()) {
                attachment.destroy(gl);
            }
        }
        if (depthAttachment != null) {
            if (depthAttachment.isOwned()) {
                depthAttachment.destroy(gl);
            }
        }
    }
    
    public enum AttachmentType {
        RENDERBUFFER, TEXTURE
    }
    
    public static class Attachment {
        
        private AttachmentType type;
        private GLObject object;
        private int glObject;
        private int format;
        
        public Attachment(AttachmentType type, GLObject object, int format) {
            this.type = type;
            this.object = object;
            this.format = format;
        }
        
        public Attachment(AttachmentType type, int object, int format) {
            this.glObject = object;
            this.type = type;
            this.format = format;
        }

        public int getAttachmentObject() {
            if (object != null) {
                return object.id();
            } else {
                return glObject;
            }
        }

        public AttachmentType getType() {
            return type;
        }
        
        private void setObject(int object) {
            this.glObject = object;
        }
        
        public boolean isRenderbuffer() {
            return type == AttachmentType.RENDERBUFFER;
        }
        
        public boolean isTexture() {
            return type == AttachmentType.TEXTURE;
        }
        
        private boolean isOwned() {
            return object != null;
        }
        
        public int getFormat() {
            return format;
        }
        
        public void destroy(GL2GL3 gl) {
            if (object == null) {
                throw new UnsupportedOperationException("Can not destroy not owned attachment");
            }
            if (isRenderbuffer()) {
                gl.glDeleteRenderbuffers(1, new int[] { object.release() }, 0);
            } else /* type == Type.TEXTURE */ {
                gl.glDeleteTextures(1, new int[] { object.release() }, 0);
            }
        }
        
    }
    
}
