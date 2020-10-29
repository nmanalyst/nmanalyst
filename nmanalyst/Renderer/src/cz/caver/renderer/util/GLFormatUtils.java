package cz.caver.renderer.util;

import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GL4bc;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurcik</a>
 */
public class GLFormatUtils {
    
    public static int getBaseFormat(int format) {
        switch (format) {
            // color formats
            case GL4bc.GL_RED:
            case GL.GL_R8:
            case GL4bc.GL_R8_SNORM:
            case GL4bc.GL_R16:
            case GL.GL_R16F:
            case GL4bc.GL_R16_SNORM:
            case GL.GL_R32F:
                return GL4bc.GL_RED;
                
            case GL4bc.GL_R8I:
            case GL4bc.GL_R8UI:
            case GL4bc.GL_R16I:
            case GL4bc.GL_R16UI:
            case GL4bc.GL_R32I:
            case GL4bc.GL_R32UI:
                return GL4bc.GL_RED_INTEGER; // GL_RED might be ok
            
            case GL4bc.GL_RG:
            case GL.GL_RG8:
            case GL4bc.GL_RG8_SNORM:
            case GL4bc.GL_RG16:
            case GL.GL_RG16F:
            case GL4bc.GL_RG16_SNORM:
            case GL.GL_RG32F:
                return GL4bc.GL_RG;
            
            case GL4bc.GL_RG8I:
            case GL4bc.GL_RG8UI:
            case GL4bc.GL_RG16I:
            case GL4bc.GL_RG16UI:
            case GL4bc.GL_RG32I:
            case GL4bc.GL_RG32UI:
                return GL4bc.GL_RG_INTEGER; // GL_RG might be ok
                
            case GL.GL_RGB:
            case GL.GL_RGB8:
            case GL4bc.GL_RGB8_SNORM:
            case GL4bc.GL_RGB16:
            case GL.GL_RGB16F:
            case GL4bc.GL_RGB16_SNORM:
            case GL.GL_RGB32F:
                return GL4bc.GL_RGB;
                
            case GL4bc.GL_RGB8I:
            case GL4bc.GL_RGB8UI:
            case GL4bc.GL_RGB16I:
            case GL4bc.GL_RGB16UI:
            case GL4bc.GL_RGB32I:
            case GL4bc.GL_RGB32UI:
                return GL4bc.GL_RGB_INTEGER; // GL_RGB might be ok
            
            case GL.GL_RGBA:
            case GL.GL_RGBA8:
            case GL4bc.GL_RGBA8_SNORM:
            case GL4bc.GL_RGBA16:
            case GL.GL_RGBA16F:
            case GL4bc.GL_RGBA16_SNORM:
            case GL.GL_RGBA32F:
                return GL4bc.GL_RGBA;
            
            case GL4bc.GL_RGBA8I:
            case GL4bc.GL_RGBA8UI:
            case GL4bc.GL_RGBA16I:
            case GL4bc.GL_RGBA16UI:
            case GL4bc.GL_RGBA32I:
            case GL4bc.GL_RGBA32UI:
                return GL4bc.GL_RGBA_INTEGER; // GL_RGBA might be ok
                
            // depth formats
            case GL.GL_DEPTH_COMPONENT16:
            case GL.GL_DEPTH_COMPONENT24:
            case GL.GL_DEPTH_COMPONENT32:
            case GL4bc.GL_DEPTH_COMPONENT32F:
                return GL4bc.GL_DEPTH_COMPONENT;
            
            default:
                throw new IllegalArgumentException("Unknown format: " + format);
        }        
    }
    
    public static int getComponentCount(int format) {
        switch (getBaseFormat(format)) {
            case GL4bc.GL_RED:
            case GL4bc.GL_RED_INTEGER:
            case GL4bc.GL_DEPTH_COMPONENT:
                return 1;
                
            case GL4bc.GL_RG:
            case GL4bc.GL_RG_INTEGER:
                return 2;
                
            case GL4bc.GL_RGB:
            case GL4bc.GL_RGB_INTEGER:
                return 3;
                
            case GL4bc.GL_RGBA:
            case GL4bc.GL_RGBA_INTEGER:
                return 4;
                
            default:
                throw new IllegalArgumentException("Unknown format: " + format);
        }
    }
    
    public static int getBaseType(int format) {
        switch (format) {
            // color formats
            case GL4bc.GL_RED:
            case GL.GL_R8:
            case GL4bc.GL_R16:
            case GL4bc.GL_RG:
            case GL.GL_RG8:
            case GL4bc.GL_RG16:
            case GL4bc.GL_RGB:
            case GL.GL_RGB8:
            case GL4bc.GL_RGB16:
            case GL.GL_RGBA:
            case GL.GL_RGBA8:
            case GL4bc.GL_RGBA16:
                return GL.GL_UNSIGNED_BYTE;
                
            case GL4bc.GL_R8_SNORM:
            case GL4bc.GL_R16_SNORM:
            case GL4bc.GL_RG8_SNORM:
            case GL4bc.GL_RG16_SNORM:
            case GL4bc.GL_RGB8_SNORM:
            case GL4bc.GL_RGB16_SNORM:
            case GL4bc.GL_RGBA8_SNORM:
            case GL4bc.GL_RGBA16_SNORM:
                return GL4bc.GL_INT;
            
            case GL.GL_R16F:
            case GL.GL_R32F:
            case GL.GL_RG16F:
            case GL.GL_RG32F:
            case GL.GL_RGB16F:
            case GL.GL_RGB32F:
            case GL.GL_RGBA16F:
            case GL.GL_RGBA32F:
                return GL.GL_FLOAT;
            
            case GL4bc.GL_R8I:
            case GL4bc.GL_R16I:
            case GL4bc.GL_R32I:
            case GL4bc.GL_RG8I:
            case GL4bc.GL_RG16I:
            case GL4bc.GL_RG32I:
            case GL4bc.GL_RGB8I:
            case GL4bc.GL_RGB16I:
            case GL4bc.GL_RGB32I:
            case GL4bc.GL_RGBA8I:
            case GL4bc.GL_RGBA16I:
            case GL4bc.GL_RGBA32I:
                return GL4bc.GL_INT;
            
            case GL4bc.GL_R8UI:
            case GL4bc.GL_R16UI:
            case GL4bc.GL_R32UI:
            case GL4bc.GL_RG8UI:
            case GL4bc.GL_RG16UI:
            case GL4bc.GL_RG32UI:
            case GL4bc.GL_RGB8UI:
            case GL4bc.GL_RGB16UI:
            case GL4bc.GL_RGB32UI:
            case GL4bc.GL_RGBA8UI:
            case GL4bc.GL_RGBA16UI:
            case GL4bc.GL_RGBA32UI:
                return GL.GL_UNSIGNED_INT;
            
            // depth formats
            case GL.GL_DEPTH_COMPONENT16:
            case GL.GL_DEPTH_COMPONENT24:
            case GL.GL_DEPTH_COMPONENT32:
                return GL.GL_UNSIGNED_BYTE;
            
            case GL4bc.GL_DEPTH_COMPONENT32F:
                return GL.GL_FLOAT;
                
            default:
                throw new IllegalArgumentException("Unknown format: " + format);
        }  
    }
    
    public static void testFormats(GL2GL3 gl) {
        int[] formats = {
            GL4bc.GL_RED,
            GL.GL_R8,
            GL4bc.GL_R16,
            GL4bc.GL_RG,
            GL.GL_RG8,
            GL4bc.GL_RG16,
            GL4bc.GL_RGB,
            GL.GL_RGB8,
            GL4bc.GL_RGB16,
            GL.GL_RGBA,
            GL.GL_RGBA8,
            GL4bc.GL_RGBA16,
                
            GL4bc.GL_R8_SNORM,
            GL4bc.GL_R16_SNORM,
            GL4bc.GL_RG8_SNORM,
            GL4bc.GL_RG16_SNORM,
            GL4bc.GL_RGB8_SNORM,
            GL4bc.GL_RGB16_SNORM,
            GL4bc.GL_RGBA8_SNORM,
            GL4bc.GL_RGBA16_SNORM,
            
            GL.GL_R16F,
            GL.GL_R32F,
            GL.GL_RG16F,
            GL.GL_RG32F,
            GL.GL_RGB16F,
            GL.GL_RGB32F,
            GL.GL_RGBA16F,
            GL.GL_RGBA32F,
            
            GL4bc.GL_R8I,
            GL4bc.GL_R16I,
            GL4bc.GL_R32I,
            GL4bc.GL_RG8I,
            GL4bc.GL_RG16I,
            GL4bc.GL_RG32I,
            GL4bc.GL_RGB8I,
            GL4bc.GL_RGB16I,
            GL4bc.GL_RGB32I,
            GL4bc.GL_RGBA8I,
            GL4bc.GL_RGBA16I,
            GL4bc.GL_RGBA32I,
            
            GL4bc.GL_R8UI,
            GL4bc.GL_R16UI,
            GL4bc.GL_R32UI,
            GL4bc.GL_RG8UI,
            GL4bc.GL_RG16UI,
            GL4bc.GL_RG32UI,
            GL4bc.GL_RGB8UI,
            GL4bc.GL_RGB16UI,
            GL4bc.GL_RGB32UI,
            GL4bc.GL_RGBA8UI,
            GL4bc.GL_RGBA16UI,
            GL4bc.GL_RGBA32UI,
            
            // depth formats
            GL.GL_DEPTH_COMPONENT16,
            GL.GL_DEPTH_COMPONENT24,
            GL.GL_DEPTH_COMPONENT32,
            GL4bc.GL_DEPTH_COMPONENT32F
        };
        
        Logger log = Logger.getLogger(GLFormatUtils.class.getName());
        
        for (int format : formats) {
            int textures[] = new int[1];
            gl.glGenTextures(1, textures, 0);
            gl.glBindTexture(GL.GL_TEXTURE_2D, textures[0]);
            
            int baseFormat = getBaseFormat(format);
            int type = getBaseType(format);
            gl.glTexImage2D(GL.GL_TEXTURE_2D, 0, format, 64, 64, 0, baseFormat, type, null);
            
            int error = gl.glGetError();
            if (error != GL.GL_NO_ERROR) {
                log.log(Level.SEVERE, "Failed to create texture for format: {0}. Error: {1}. Base format: {2}, type: {3}",
                        new Object[] { format, error, baseFormat, type });
            } else {
                log.log(Level.INFO, "Created texture for format: {0}", format);
            }
            
            gl.glBindTexture(GL.GL_TEXTURE_2D, 0);
            gl.glDeleteTextures(1, textures, 0);
        }
    }
    
}
