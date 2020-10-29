package cz.caver.renderer.renderable;

import com.caversoft.structure.Structure;
import com.caversoft.structure.boundingbox.StructureBoundingBox;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;

/**
 * Class that represents transformable object. <<adapter>>
 */
public class Transformable {

    /**
     * Activity flag (if true and not locked, object can be transformed.
     */
    private boolean active;
    /**
     * Locked flag. If true, no transformation is performed.
     */
    private boolean locked;
    /**
     * User translation.
     */
    private Vector3f translation;
    protected Vector3f sceneCenter = new Vector3f();
    /**
     * User Rotation.
     */
    private Matrix4f rotation;
    /**
     * Vector for translation the object to the center.
     */
    private Vector3f centeringTranslation;
    /**
     * Matrix representing applied transformation.
     */
    private Matrix4f transformation;
    /**
     * Bounding box of the structure
     */
    private StructureBoundingBox boundingBox;
    
    public Transformable() {
        active = false;
        locked = false;
        translation = new Vector3f(0, 0, 0);
        rotation = new Matrix4f();
        rotation.setIdentity();
        centeringTranslation = new Vector3f(0, 0, 0);
        transformation = new Matrix4f();
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public boolean isLocked() {
        return locked;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    /**
     * Calculates the bounding box and a translation which equals to the
     * centering translation of given structure (translation that moves the
     * selection to the center of the coordinate system). This translation is
     * applied before rendering and before any other user defined
     * transformations.
     *
     * @param structure
     */
    public void calculateBoundingBoxAndCenteringTranslation(Structure structure) {
        boundingBox = new StructureBoundingBox(structure.getAtoms());
        centeringTranslation = boundingBox.getCenter();
        centeringTranslation.negate();
        updateTransformation();
    }

    public StructureBoundingBox getBoundingBox() {
        return boundingBox;
    }

    /**
     * Computes the final transformation matrix.
     */
    private void updateTransformation() {
        transformation.setIdentity();

        Matrix4f mUserTranslation = new Matrix4f();
        mUserTranslation.setIdentity();
        Vector3f tmp = new Vector3f(translation);
        tmp.sub(sceneCenter);
        mUserTranslation.setTranslation(tmp);
        mUserTranslation.transpose();

        Matrix4f mCenteringTranslation = new Matrix4f();
        mCenteringTranslation.setIdentity();
        mCenteringTranslation.setTranslation(centeringTranslation);
        mCenteringTranslation.transpose();

//        Matrix4f mRotation = new Matrix4f(rotation);
//        mRotation.transpose();

        // FIXME inverse of the rotation is already set
        transformation.mul(mCenteringTranslation);
        transformation.mul(rotation);
        transformation.mul(mUserTranslation);
    }

    /**
     * @return defined rotation
     */
    public Matrix4f getRotation() {
        return rotation;
    }

    /**
     * Sets user defined rotation which is applied before each rendering.
     *
     * @param rotation defined rotation
     */
    public void setRotation(Matrix4f rotation) {
        this.rotation.set(rotation);
        updateTransformation();
    }

    /**
     * @return defined translation
     */
    public Vector3f getTranslation() {
        return translation;
    }

    /**
     * Sets user defined translation which is applied before each rendering.
     *
     * @param translation defined translation
     */
    public void setTranslation(Vector3f translation) {
        this.translation = translation;
        updateTransformation();
    }
    
    public Vector3f getSceneCenter() {
        return sceneCenter;
    }
    
    /**
     * Sets scene center in order to enable zooming to objects of interest.
     * See {@link #updateTransformation()}.
     * <p>
     * FIXME implement in release3 as camera movement
     * 
     * @param sceneCenter 
     */
    public void setSceneCenter(Vector3f sceneCenter) {
        this.sceneCenter = sceneCenter;
        updateTransformation();
    }
    
    public Vector3f getCenteringTranslation() {
        return centeringTranslation;
    }
    
    /**
     * Sets the translation which equals to the centering translation of given
     * structure (translation that moves the structure to the center of the
     * coordinate system).
     *
     * @param centeringTranslation centering vector
     */
    public void setCenteringTranslation(Vector3f centeringTranslation) {
        this.centeringTranslation = centeringTranslation;
        updateTransformation();
    }
    
    /**
     * Returns the final transformation matrix.
     *
     * @return final transformation matrix
     */
    public Matrix4f getTransformation() {
        return transformation;
    }

    public void setTransformation(Matrix4f transformation) {
        this.transformation = transformation;
    }
    
}
