package cz.caver.renderer.util;

import cz.caver.renderer.objects.GLObject;

/**
 * Occlusion map parameters.    
 */
public class AOTexture {

    /**
     * Ambient occlusion textures.
     */
    private GLObject sphereTexture;
    private GLObject cylinderTexture;
    /**
     * Number of patches in one row.
     */
    private int spherePatchesCount, cylinderPatchesCount;
    /**
     * Atom patch size in texture space.
     */
    private float spherePatchSize, cylinderPatchSize;
    /**
     * Atom patch size in pixels.
     */
    private float spherePatchPixelSize, cylinderPatchPixelSize;

    public AOTexture(GLObject sphereTexture, int spherePatchesCount, float spherePatchSize,
            GLObject cylinderTexture, int cylinderPatchesCount, float cylinderPatchSize) {
        this.sphereTexture = sphereTexture;
        this.spherePatchesCount = spherePatchesCount;
        this.spherePatchSize = spherePatchSize;
        spherePatchPixelSize = AOBuilder.TEXTURE_SIZE / (float) spherePatchesCount;

        this.cylinderTexture = cylinderTexture;
        this.cylinderPatchesCount = cylinderPatchesCount;
        this.cylinderPatchSize = cylinderPatchSize;
        cylinderPatchPixelSize = AOBuilder.TEXTURE_SIZE / (float) cylinderPatchesCount;
    }

    public int getSphereTexture() {
        return sphereTexture.id();
    }

    public float getSpherePatchSize() {
        return spherePatchSize;
    }

    public int getSphereRowPatchesCount() {
        return spherePatchesCount;
    }

    public float getSpherePatchPixelSize() {
        return spherePatchPixelSize;
    }

    public int getCylinderTexture() {
        return cylinderTexture.id();
    }

    public float getCylinderPatchSize() {
        return cylinderPatchSize;
    }

    public int getCylinderRowPatchesCount() {
        return cylinderPatchesCount;
    }

    public float getCylinderPatchPixelSize() {
        return cylinderPatchPixelSize;
    }

    public void deleteGLTextures() {
        if (sphereTexture != null) {
            sphereTexture = null;
        }
        if (cylinderTexture != null) {
            cylinderTexture = null;
        }
    }
}
