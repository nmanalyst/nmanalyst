package cz.caver.renderer.display;

import com.caversoft.core.math.geometry.Plane;
import com.caversoft.core.math.geometry.utilities.Ray;
import com.caversoft.core.math.utilities.MatrixConverter;
import com.jogamp.opengl.fixedfunc.GLMatrixFunc;
import com.jogamp.opengl.glu.GLU;
import com.jogamp.opengl.util.PMVMatrix;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.selection.Cube;
import cz.caver.renderer.util.GLUtils;
import cz.caver.workspace.annotation.WorkspaceType;
import java.awt.Point;
import javax.vecmath.Matrix4f;
import javax.vecmath.Quat4f;
import javax.vecmath.Vector3f;

/**
 * Representation of a camera for the scene.
 */
@WorkspaceType(uuid = "c6543d78-8191-434e-92f5-27e6c25ad660",
        fieldOrder = {"center", "invZcenter", "up", "right", "look", "matrix", "rotationMatrix", "invertedRotationMatrix",
    "projMatrix", "fovy", "aspect", "near", "far", "horizontalAngle", "verticalAngle", "centerDistance",
    "ortho", "orthoYdiv2"})
public class Camera implements Cloneable {

    /**
     * Center of the projection, default settings: [0, 0, 0].
     */
    @XStreamAlias("center")
    private Vector3f center;
    @XStreamAlias("invZcenter")
    private Vector3f invZcenter;
    /**
     * Up vector of the projection, default settings: [0, 1, 0]. It has to be
     * normalized!
     */
    @XStreamAlias("up")
    private Vector3f up;
    /**
     * Right vector of projection.
     */
    @XStreamAlias("right")
    private Vector3f right;
    /**
     * "Look at" vector of projection.
     */
    @XStreamAlias("look")
    private Vector3f look;
    /**
     * 4x4 column major matrix.
     */
    @XStreamAlias("matrix")
    private Matrix4f matrix;
    /**
     * Rotation only.
     */
    @XStreamAlias("rotationMatrix")
    private Matrix4f rotationMatrix;
    @XStreamAlias("invertedRotationMatrix")
    private Matrix4f invertedRotationMatrix;
    /**
     * 4x4 projection matrix.
     */
    @XStreamAlias("projMatrix")
    private Matrix4f projMatrix;
    private transient Matrix4f projMatrix2;
    /**
     * Specifies the field of view, in degrees, in the y axis.
     */
    @XStreamAlias("fovy")
    private float fovy;
    /**
     * Fovy in x, ratio x/y.
     */
    @XStreamAlias("aspect")
    private float aspect;
    /**
     * Near clipping plane.
     */
    @XStreamAlias("near")
    private float near;
    /**
     * Far clipping plane.
     */
    @XStreamAlias("far")
    private float far;
    /**
     * Spherical angles.
     */
    @XStreamAlias("horizontalAngle")
    private float horizontalAngle;
    @XStreamAlias("verticalAngle")
    private float verticalAngle;
    /**
     * Distance from the center.
     */
    @XStreamAlias("centerDistance")
    private float centerDistance;
    /**
     * Whether the camera is in the orthographic mode.
     */
    @XStreamAlias("ortho")
    private boolean ortho;
    /**
     * Half the y-axis extent of the orthographic plane.
     */
    @XStreamAlias("orthoYdiv2")
    private float orthoYdiv2;

    public Camera() {
        center = new Vector3f(0f, 0f, 10f);
        invZcenter = new Vector3f(0f, 0f, -10f);
        up = new Vector3f(0f, 1f, 0f);
        look = new Vector3f(0, 0, -1f);
        right = new Vector3f(1f, 0, 0);

        matrix = new Matrix4f();
        rotationMatrix = new Matrix4f();
        rotationMatrix.setIdentity();
        invertedRotationMatrix = new Matrix4f();
        
        //computeMatrixFromVectors();
        computeFromRotationMatrix();

        fovy = 60f;
        aspect = 4f / 3f;
        near = 1f;
        far = 1000f;

        horizontalAngle = 3f * (float) Math.PI * .5f;
        verticalAngle = 0f;
        centerDistance = 10f;

        ortho = false;
        orthoYdiv2 = 10f;
        
        // set default also for the projection matrix
        updateProjectionMatrix();
    }

    /**
     * Returns the major 4x4 matrix.
     *
     * @return major matrix
     */
    public Matrix4f getMatrix() {
        return matrix;
    }

    public Matrix4f getRotationMatrix() {
        return rotationMatrix;
    }
    
    /**
     * Returns the projection matrix.
     *
     * @return projection matrix
     */
    public Matrix4f getProjectionMatrix() {
        return projMatrix;
    }
    
    public Matrix4f getProjectionMatrix2() {
        return projMatrix2;
    }

    public void setProjectionMatrix2(Matrix4f projection) {
        projMatrix.set(projection);
        projMatrix.transpose();
        projMatrix2.set(projection);
    }
    
    /**
     * Returns the center of projection.
     *
     * @return center of projection
     */
    public Vector3f getPos() {
        return center;
    }

    public Vector3f getInvZPos() {
        return invZcenter;
    }

    /**
     * Sets the new position of projection center.
     *
     * @param target new position of center of projection
     */
    public void setPos(Vector3f target) {

        Vector3f cameraPos = new Vector3f(1, 0, 0);
        this.getMatrix().transform(cameraPos);
        cameraPos.scale(centerDistance);

        look.x = target.x - this.center.x;
        look.y = target.y - this.center.y;
        look.z = target.z - this.center.z;

        look.normalize();

        //look = new Vector3f(center);
        //look.negate();
        //center.scale(centerDistance);

        //up.cross(look, right);


//        
//        this.look.x = cameraPos.x - center.x;
//        this.look.y = cameraPos.y - center.y;
//        this.look.z = cameraPos.z - center.z;
//        this.look.normalize();
//        
//        System.out.println(cameraPos);

        computeFromRotationMatrix();
        //computeMatrixFromVectors();
    }

    /**
     * Returns the right vector of projection.
     *
     * @return right vector
     */
    public Vector3f getRightV() {
        return right;
    }

    /**
     * Returns the "look at" vector of projection.
     *
     * @return look vector
     */
    public Vector3f getLookV() {
        return look;
    }

    /**
     * Returns the up vector of projection.
     *
     * @return up vector
     */
    public Vector3f getUpV() {
        return up;
    }

    /**
     * Shifts the camera forward by the delta parameter.
     *
     * @param delta step for shifting
     */
    public void moveForward(float delta) {
        //Vector3f forward = getForwardVector();
        center.x += delta * look.x;
        center.y += delta * look.y;
        center.z += delta * look.z;

        //... and recompute matrix;
        computeMatrixFromVectors();
    }

    /**
     * Shifts the camera to the right by the delta parameter.
     *
     * @param delta step for shifting
     */
    public void moveRight(float delta) {
        center.x += delta * right.x;
        center.y += delta * right.y;
        center.z += delta * right.z;

        //... and recompute matrix;
        computeMatrixFromVectors();
    }

    public void setHorizontalAngle(float horizontalAngle) {
        this.horizontalAngle = horizontalAngle;
    }

    public void setVerticalAngle(float verticalAngle) {
        this.verticalAngle = verticalAngle;
    }

    /**
     * Shifts the camera up by the delta parameter.
     *
     * @param delta step for shifting
     */
    public void moveUp(float delta) {
        center.x += delta * up.x;
        center.y += delta * up.y;
        center.z += delta * up.z;

        //... and recompute matrix;
        computeMatrixFromVectors();
    }

    /**
     * Updates the current projection matrix.
     */
    public void updateProjectionMatrix() {
        // set projection matrix
        PMVMatrix projection = new PMVMatrix();
        projection.glMatrixMode(GLMatrixFunc.GL_PROJECTION);
        projection.glLoadIdentity();
        if (!ortho) {
            projection.gluPerspective(fovy, aspect, near, far);
        } else {
            projection.glOrthof(-orthoYdiv2 * aspect, orthoYdiv2 * aspect, -orthoYdiv2, orthoYdiv2, near, far);
        }

        // take the matrix back
        float[] projMatrixF = new float[16];
        projection.multPMvMatrixf(projMatrixF, 0);

        projMatrix = new Matrix4f(projMatrixF);
        projMatrix2 = GLUtils.newMatrix4f(projMatrixF);
    }

    public Matrix4f getInvertedRotationMatrix() {
        return invertedRotationMatrix;
    }

    public void setRotationMatrixTo(Matrix4f rotationMatrix) {
        this.rotationMatrix.set(rotationMatrix);
    }

    public void setRotationMatrixTo(Quat4f rotationQuaternion) {
        this.rotationMatrix.set(rotationQuaternion);
    }

    public void setRotationMatrixToIdentity() {
        this.rotationMatrix.setIdentity();
    }

    public Point projectPointToScreen(Vector3f v, int width, int height) {
        return projectPointToScreen(v, width, height, null);
    }
    
    public Point projectPointToScreen(Vector3f v, int width, int height, RenderableStructure rs) {
        GLU glu = new GLU();

        Matrix4f m;
        if (rs == null) {
            m = new Matrix4f();
        } else {
            m = new Matrix4f(rs.getTransformation());
        }
        m.mul(matrix);

        float[] modelMatrixValues = MatrixConverter.toFloatArray(m);
        float[] projMatrixValues = MatrixConverter.toFloatArray(projMatrix);
        float[] computedPoint = new float[3];
        int[] viewport = {0, 0, width, height};

        glu.gluProject(v.x, v.y, v.z, modelMatrixValues, 0, projMatrixValues, 0, viewport, 0, computedPoint, 0);

        Point result = new Point((int) computedPoint[0], height - (int) computedPoint[1]);

        return result;
    }

    public Ray computeRay(int x, int y, int width, int height) {

        Ray r;
        if (!this.isOrtho()) {
            GLU glu = new GLU();
            Matrix4f viewMatrix = matrix;
            float[] modelMatrixValues = MatrixConverter.toFloatArray(viewMatrix);
            float[] projMatrixValues = MatrixConverter.toFloatArray(projMatrix);
            float[] computedPoint = new float[3];
            int[] viewport = {0, 0, width, height};

            glu.gluUnProject(x, height - y, 1.0f, modelMatrixValues, 0,
                    projMatrixValues, 0, viewport, 0, computedPoint, 0);

            Vector3f position = new Vector3f(getInvZPos());
            Vector3f direction = new Vector3f(computedPoint);
            direction.sub(position);
            direction.normalize();

//            float dx = (float) (Math.tan(this.getFovyRadians() * 0.5f) * ((float) x / ((float) width * 0.5f) - 1.0f) * this.getAspect());
//            float dy = (float) (Math.tan(this.getFovyRadians() * 0.5f) * (1.0f - (float) y / ((float) height * 0.5f)));
//
//            Vector3f vAtNear = new Vector3f(dx * this.getNearPlane(), dy * this.getNearPlane(), this.getNearPlane());
//            Vector3f vAtFar = new Vector3f(dx * this.getFarPlane(), dy * this.getFarPlane(), this.getFarPlane());
//
//            Vector3f v = new Vector3f();
//            v.sub(vAtFar, vAtNear);
//            v.normalize();
//            v.z = -v.z;//lebo je otocene frustum
//            this.getRotationMatrix().transform(v);
//            r = new Ray(this.getInvZPos(), v);
            r = new Ray(position, direction);
        } else {
            float dx = ((float) x / ((float) width * 0.5f) - 1.0f) * this.getOrthoYdiv2() * this.getAspect();
            float dy = ((float) y / ((float) height * 0.5f) - 1.0f) * -this.getOrthoYdiv2();
            // data/rendering LHS / RHS problem
            Vector3f p = new Vector3f(this.getInvZPos());
            Vector3f vr = new Vector3f(this.getRightV());
            // data/rendering LHS / RHS problem
            vr.z = -vr.z;
            vr.scale(dx);
            Vector3f vu = new Vector3f(this.getUpV());
            vu.scale(dy);
            // data/rendering LHS / RHS problem
            vu.z = -vu.z;
            p.add(vu);
            p.add(vr);
            Vector3f v = new Vector3f(0f, 0f, -1f);
            this.getRotationMatrix().transform(v);
            r = new Ray(p, v);
        }

        return r;
    }

    public Cube computeSelectionFrustum(int x1, int y1, int x2, int y2, int viewportWidth, int viewportHeight) {
        y1 = viewportHeight - y1;
        y2 = viewportHeight - y2;
        GLU glu = new GLU();
        Matrix4f viewMatrix = matrix;
        float[] viewMatrixValues = MatrixConverter.toFloatArray(viewMatrix);
        float[] projMatrixValues = MatrixConverter.toFloatArray(projMatrix);
        float[] leftTopPoint = new float[3];
        float[] rightTopPoint = new float[3];
        float[] rightBottomPoint = new float[3];
        float[] leftBottomPoint = new float[3];
        float[] leftTopFarPoint = new float[3];
        float[] rightTopFarPoint = new float[3];
        float[] rightBottomFarPoint = new float[3];
        float[] leftBottomFarPoint = new float[3];
        int[] viewport = {0, 0, viewportWidth, viewportHeight};

        glu.gluUnProject(x1, y1, 0.0f, viewMatrixValues, 0, projMatrixValues, 0, viewport, 0, leftTopPoint, 0);
        glu.gluUnProject(x2, y1, 0.0f, viewMatrixValues, 0, projMatrixValues, 0, viewport, 0, rightTopPoint, 0);
        glu.gluUnProject(x2, y2, 0.0f, viewMatrixValues, 0, projMatrixValues, 0, viewport, 0, rightBottomPoint, 0);
        glu.gluUnProject(x1, y2, 0.0f, viewMatrixValues, 0, projMatrixValues, 0, viewport, 0, leftBottomPoint, 0);
        glu.gluUnProject(x1, y1, 1.0f, viewMatrixValues, 0, projMatrixValues, 0, viewport, 0, leftTopFarPoint, 0);
        glu.gluUnProject(x2, y1, 1.0f, viewMatrixValues, 0, projMatrixValues, 0, viewport, 0, rightTopFarPoint, 0);
        glu.gluUnProject(x2, y2, 1.0f, viewMatrixValues, 0, projMatrixValues, 0, viewport, 0, rightBottomFarPoint, 0);
        glu.gluUnProject(x1, y2, 1.0f, viewMatrixValues, 0, projMatrixValues, 0, viewport, 0, leftBottomFarPoint, 0);

        Vector3f leftTop = new Vector3f(leftTopPoint);
        Vector3f rightBottom = new Vector3f(rightBottomPoint);
        Vector3f rightTop = new Vector3f(rightTopPoint);
        Vector3f leftBottom = new Vector3f(leftBottomPoint);

        Vector3f leftTopFar = new Vector3f(leftTopFarPoint);
        Vector3f rightBottomFar = new Vector3f(rightBottomFarPoint);
        Vector3f rightTopFar = new Vector3f(rightTopFarPoint);
        Vector3f leftBottomFar = new Vector3f(leftBottomFarPoint);

        Vector3f v1 = new Vector3f(leftBottom);
        v1.sub(leftTop);
        Vector3f v2 = new Vector3f(rightTop);
        v2.sub(leftTop);
        Vector3f v3 = new Vector3f(leftTopFar);
        v3.sub(leftTop);
        Vector3f v4 = new Vector3f(rightTopFar);
        v4.sub(rightBottomFar);
        Vector3f v5 = new Vector3f(leftBottomFar);
        v5.sub(rightBottomFar);
        Vector3f v6 = new Vector3f(rightBottom);
        v6.sub(rightBottomFar);

        //direction of normal
        Vector3f rightNormal = new Vector3f();
        rightNormal.cross(v1, v3);
        rightNormal.normalize();
        Vector3f leftNormal = new Vector3f();
        leftNormal.cross(v6, v4);
        leftNormal.normalize();
        Vector3f frontNormal = new Vector3f();
        frontNormal.cross(v2, v1);
        frontNormal.normalize();
        Vector3f backwardNormal = new Vector3f();
        backwardNormal.cross(v4, v5);
        backwardNormal.normalize();
        Vector3f upNormal = new Vector3f();
        upNormal.cross(v5, v6);
        upNormal.normalize();
        Vector3f bottomNormal = new Vector3f();
        bottomNormal.cross(v3, v2);
        bottomNormal.normalize();

        Plane[] planes = new Plane[6];
        planes[0] = new Plane(leftTop, rightNormal);
        planes[1] = new Plane(leftTop, bottomNormal);
        planes[2] = new Plane(leftTop, frontNormal);
        planes[3] = new Plane(rightBottomFar, leftNormal);
        planes[4] = new Plane(rightBottomFar, upNormal);
        planes[5] = new Plane(rightBottomFar, backwardNormal);

        return new Cube(planes);
    }

    /**
     * Creates the major matrix.
     */
    private void computeMatrixFromVectors() {
        //matrix is z-inverted, rotation matrix is z-inverted
        matrix.m00 = right.x;
        matrix.m01 = up.x;
        matrix.m02 = -look.x;
        matrix.m03 = 0f;

        matrix.m10 = right.y;
        matrix.m11 = up.y;
        matrix.m12 = -look.y;
        matrix.m13 = 0f;

//        matrix.m20 = right.z;
//        matrix.m21 = up.z;
//        matrix.m22 = -look.z;
//        matrix.m23 = 0f;

        matrix.m20 = -right.z;
        matrix.m21 = -up.z;
        matrix.m22 = look.z;
        matrix.m23 = 0f;

        matrix.m30 = -(right.dot(center));
        matrix.m31 = -(up.dot(center));
        matrix.m32 = look.dot(center);
        matrix.m33 = 1f;

        //matrix.getRotationScale(rotationMatrix);
        rotationMatrix.m00 = right.x;
        rotationMatrix.m01 = up.x;
        rotationMatrix.m02 = -look.x;
        rotationMatrix.m03 = 0f;

        rotationMatrix.m10 = right.y;
        rotationMatrix.m11 = up.y;
        rotationMatrix.m12 = -look.y;
        rotationMatrix.m13 = 0f;

//        rotationMatrix.m20 = right.z;
//        rotationMatrix.m21 = up.z;
//        rotationMatrix.m22 = -look.z;
//        rotationMatrix.m23 = 0f;

        rotationMatrix.m20 = -right.z;
        rotationMatrix.m21 = -up.z;
        rotationMatrix.m22 = look.z;
        rotationMatrix.m23 = 0f;

        rotationMatrix.m30 = 0f;
        rotationMatrix.m31 = 0f;
        rotationMatrix.m32 = 0f;
        rotationMatrix.m33 = 1f;

        invertedRotationMatrix.set(rotationMatrix);
        //invertedRotationMatrix.invert();
        invertedRotationMatrix.transpose();

        invZcenter.set(center.x, center.y, -center.z);
    }

    /**
     * Sets the camera vectors.
     */
    public void compute() {
        //computeFromAngles();
        computeFromRotationMatrix();
    }

    public float getCenterDistance() {
        return centerDistance;
    }

    /**
     * Computes the values using camera rotation matrix.
     */
    public void computeFromRotationMatrix() {
        invertedRotationMatrix.set(rotationMatrix);
        //invertedRotationMatrix.invert();
        invertedRotationMatrix.transpose();

        matrix.set(rotationMatrix);

        right.set(matrix.m00, matrix.m10, -matrix.m20);
        up.set(matrix.m01, matrix.m11, -matrix.m21);
        look.set(-matrix.m02, -matrix.m12, matrix.m22);

        center.set(look);
        center.scale(-centerDistance);

        matrix.m30 = -(right.dot(center));
        matrix.m31 = -(up.dot(center));
        matrix.m32 = look.dot(center);
        matrix.m33 = 1f;

        invZcenter.set(center.x, center.y, -center.z);

        double fovyDiv2Rad = Math.PI * fovy / 360.0;
        orthoYdiv2 = (float) Math.tan(fovyDiv2Rad) * centerDistance;
        orthoYdiv2 = Math.max(orthoYdiv2, near);
    }

    /**
     * Sets the camera vectors using the spherical angles and center distance.
     */
    public void computeFromAngles() {
        float horCos = (float) Math.cos(horizontalAngle);
        float horSin = (float) Math.sin(horizontalAngle);
        float verCos = (float) Math.cos(verticalAngle);
        float verSin = (float) Math.sin(verticalAngle);

        center.x = horCos * verCos;
        center.z = horSin * verCos;
        center.y = verSin;

        look = new Vector3f(center);
        look.negate();
        center.scale(centerDistance);

        double fovyDiv2Rad = Math.PI * fovy / 360.0;
        orthoYdiv2 = (float) Math.tan(fovyDiv2Rad) * centerDistance;
        orthoYdiv2 = Math.max(orthoYdiv2, near);

        right.x = -horSin;
        right.z = horCos;
        right.y = 0f;

        up.cross(look, right);
        computeMatrixFromVectors();
    }

    public boolean isOrtho() {
        return ortho;
    }

    public void setOrtho(boolean ortho) {
        this.ortho = ortho;
    }
    
    /**
     * Returns the field of view in degrees.
     *
     * @return fovy in degrees
     */
    public float getFovy() {
        return fovy;
    }

    public float getFovxRadians() {
        return (float) (2f * Math.atan(aspect * Math.tan(0.5f * getFovyRadians())));
    }
    
    /**
     * Returns the field of view in radians.
     *
     * @return fovy in radians
     */
    public float getFovyRadians() {
        return (float) Math.toRadians(fovy);
    }

    /**
     * Returns the aspect of projection.
     *
     * @return aspect
     */
    public float getAspect() {
        return aspect;
    }

    /**
     * Returns the far clipping plane.
     *
     * @return far clipping plane
     */
    public float getFarPlane() {
        return far;
    }

    /**
     * Returns the near clipping plane.
     *
     * @return near clipping plane
     */
    public float getNearPlane() {
        return near;
    }

    public float getNearRight() {
        return aspect * getNearTop();
    }
    
    public float getNearLeft() {
        return -1f * getNearRight();
    }
    
    public float getNearTop() {
        if (ortho) {
            return orthoYdiv2;
        } else {
            float yTan = (float) Math.tan(getFovyRadians() / 2f);
            return yTan * near;
        }
    }
    
    public float getNearBottom() {
        return -1f * getNearTop();
    }
    
    public float getOrthoYdiv2() {
        return orthoYdiv2;
    }

    /**
     * Moves the camera to the position according to parameters defining the
     * moving step.
     *
     * @param right step right
     * @param up step up
     * @param forward step forward
     */
    //TODO: This method has zero usages! Can it be removed? What is actually being used to move camera?
    public void moveCamera(float right, float up, float forward) {
        moveForward(forward);
        moveRight(right);
        moveUp(up);
    }

    public void addCenterDistance(float delta) {
        centerDistance += delta;
        if (centerDistance < 0f) {
            centerDistance = 0f;
        }
    }

    /**
     * Adds to the horizontal angle.
     *
     * @param delta Should be < 2 pi in its absolute value
     */
    public void addHorizontalAngle(float delta) {
        horizontalAngle += delta;
        if (horizontalAngle >= 2f * Math.PI) {
            horizontalAngle -= 2f * Math.PI;
        } else if (horizontalAngle < 0f) {
            horizontalAngle += 2f * Math.PI;
        }
    }

    /**
     * Adds to the vertical angle.
     *
     * @param delta Should be < 2 pi in its absolute value
     */
    public void addVerticalAngle(float delta) {
        verticalAngle += delta;
        if (verticalAngle > .5f * (float) Math.PI) {
            verticalAngle = .5f * (float) Math.PI;
        } else if (verticalAngle < -.5f * (float) Math.PI) {
            verticalAngle = -.5f * (float) Math.PI;
        }
    }

    public void setCenterDistance(float centerDistance) {
        this.centerDistance = centerDistance;
    }
    
    /**
     * Sets the value of aspect.
     *
     * @param aspect aspect of projection
     */
    public void setAspect(float aspect) {
        this.aspect = aspect;
    }

//    /**
//     * Zoom the camera.
//     *
//     * @param points
//     */
//    public void zoom(List<Vector3f> points) {
//        // inspirace: RenderManager.fitCameraOnStructure()
//        float dist = 10f;
//
//        Vector3f structPos = renderableStructure.getTranslation();
//        float structCenterDist = structPos.length();
//        if (structCenterDist > 0f) {
//            float hAngle = (float) Math.atan2(structPos.z, structPos.x);
//            double planarR = (float) Math.sqrt(structPos.x * structPos.x + structPos.z * structPos.z);
//            float vAngle = (float) Math.atan2(structPos.y, planarR);
//
//            camera.setHorizontalAngle(hAngle);
//            camera.setVerticalAngle(vAngle);
//        }
//
//        camera.setCenterDistance((structCenterDist + dist));
//        camera.computeFromAngles();
//
//        refresh();
//        Plane plane = BestFitPlane.FindLLSQPlane(points);
//        
//        Vector3f pos = plane.getCenter();
//        Vector3f normal = plane.getNormal();
//        normal.normalize();
//        
//        float dist = 5f;
//        pos.x -= normal.x * dist;
//        pos.y -= normal.y * dist;
//        pos.z -= normal.z * dist;
//        
//        //this.center = pos;
//        //this.look = new Vector3f(-normal.x, -normal.y, -normal.z);
//        this.center = pos;
//        this.computeMatrixFromVectors();               
//    }

//    @Override
//    public Camera clone() {
//        try {
//            Camera camera = (Camera) super.clone();
//            
//            camera.center = new Vector3f(center);
//            camera.invZcenter = new Vector3f(invZcenter);
//            camera.up = new Vector3f(up);
//            camera.look = new Vector3f(look);
//            camera.right = new Vector3f(right);
//            camera.matrix = new Matrix4f(matrix);
//            camera.rotationMatrix = new Matrix4f(rotationMatrix);
//            camera.invertedRotationMatrix = new Matrix4f(invertedRotationMatrix);
//            camera.projMatrix = new Matrix4f(projMatrix);
//            
//            return camera;
//        } catch (CloneNotSupportedException ex) {
//            throw new Error("Assertion failure"); // never happens
//        }
//    }
    
}
