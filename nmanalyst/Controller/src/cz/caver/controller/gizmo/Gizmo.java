package cz.caver.controller.gizmo;

import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;

/**
 *
 */
public class Gizmo {

    public enum State {

        DEFAULT,
        TRANSLATE_X,
        TRANSLATE_Y,
        TRANSLATE_Z,
        ROTATE_X,
        ROTATE_Y,
        ROTATE_Z,
        TRANSLATE_XY,
        TRANSLATE_YZ,
        TRANSLATE_ZX
    }
    public enum Type{
        PORE, INTRAMOLECULAR, OTHER
    }
    
    public static final float SIZE = .25f;
    public static final float ARROW_BASE = SIZE;
    public static final float ARROW_LENGTH = SIZE * .2f;
    public static final float ARROW_RADIUS = SIZE * .05f;
    public static final float CIRCLE_RADIUS = SIZE * .8f;
    public static final float TRANSLATE_SQUARE_SIZE = SIZE * .3f;
    public static final float ACTIVE_SITE_GIZMO_SCALE = .5f;
    private Vector3f center;
    private State state = State.DEFAULT;
    private Type type = Type.OTHER;
    //perspective scaling
    private float scale = 1f;
    private boolean active = false;
    private boolean visible = false;
    //for mouse manipulation
    private float startingDistance, distance, startingSecondaryDistance, secondaryDistance;
    private float startingAngle, angle;
    private Matrix4f startingRotation = new Matrix4f();
    private Vector3f startingTranslation = new Vector3f();
    private Matrix4f startingInverseTransformation = new Matrix4f();
    private boolean selected = false;

    public Gizmo(Vector3f center) {
        this.center = center;
    }
    public Gizmo(Vector3f center, Type type) {
        this.center = center;
        this.type = type;
    }

    public boolean isActive() {
        return active;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    public boolean isSelected() {
        return this.selected;
    }

    public void setActive(boolean state) {
        this.active = state;
    }

    public Type getType() {
        return type;
    }

    public void setType(Type type) {
        this.type = type;
    }
    
    public boolean isVisible() {
        return visible;
    }

    public void setVisible(boolean state) {
        this.visible = state;
    }

    public State getState() {
        return state;
    }

    public void setState(State state) {
        this.state = state;
    }

    public void setScale(float scale) {
        this.scale = scale;
    }

    public float getScale() {
        return scale;
    }

    public Vector3f getCenter() {
        return center;
    }

    public void setCenter(Vector3f center) {
        this.center = center;
    }

    public float getStartingAngle() {
        return startingAngle;
    }

    public void setStartingAngle(float startingAngle) {
        this.startingAngle = startingAngle;
    }

    public float getStartingDistance() {
        return startingDistance;
    }

    public void setStartingDistance(float startingDistance) {
        this.startingDistance = startingDistance;
    }

    public float getStartingSecondaryDistance() {
        return startingSecondaryDistance;
    }

    public void setStartingSecondaryDistance(float startingSecondaryDistance) {
        this.startingSecondaryDistance = startingSecondaryDistance;
    }

    public void computeAngle(float currentAngle) {
        angle = currentAngle - startingAngle;
    }

    public void computeDistance(float currentDistance) {
        distance = currentDistance - startingDistance;
    }

    public void computeSecondaryDistance(float currentSecondaryDistance) {
        secondaryDistance = currentSecondaryDistance - startingSecondaryDistance;
    }

    public float getAngle() {
        return angle;
    }

    public float getDistance() {
        return distance;
    }

    public float getSecondaryDistance() {
        return secondaryDistance;
    }

    public Matrix4f getStartingRotation() {
        return startingRotation;
    }

    public void setStartingRotation(Matrix4f startingRotation) {
        this.startingRotation = startingRotation;
    }

    public Matrix4f getStartingInverseTransformation() {
        return startingInverseTransformation;
    }

    public void setStartingInverseTransformation(Matrix4f startingInverseTransformation) {
        this.startingInverseTransformation = startingInverseTransformation;
    }

    public Vector3f getStartingTranslation() {
        return startingTranslation;
    }

    public void setStartingTranslation(Vector3f startingTranslation) {
        this.startingTranslation = startingTranslation;
    }
}
