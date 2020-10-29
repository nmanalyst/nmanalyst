/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.renderer.util;

import com.caversoft.structure.Structure;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.renderable.RenderableStructure;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector3f;
import org.openide.util.lookup.ServiceProvider;

@ServiceProvider(service = SquaresManager.class)
public class SquaresManager {

    static public class Square implements Comparable<Square> {

        private Vector3f position;
        private Vector3f normal;
        private Vector3f color;
        private float alpha;
        private float halfSideLength;
        private float cameraSqrDist = .0f;

        public Square(Vector3f position, Vector3f normal, Vector3f color, float alpha, float halfSideLength) {
            this.position = position;
            this.normal = normal;
            this.color = color;
            this.alpha = alpha;
            this.halfSideLength = halfSideLength;
        }

        public float getAlpha() {
            return alpha;
        }

        public Vector3f getColor() {
            return color;
        }

        public Vector3f getNormal() {
            return normal;
        }

        public Vector3f getPosition() {
            return position;
        }

        public float getHalfSideLength() {
            return halfSideLength;
        }

        public void updateCameraDist(Vector3f transformedCameraPos) {
            Vector3f cameraDir = new Vector3f(transformedCameraPos);
            cameraDir.sub(position);
            cameraSqrDist = cameraDir.lengthSquared();
        }

        @Override
        public int compareTo(Square other) {
            if (this.cameraSqrDist == other.cameraSqrDist) {
                return 0;
            } else {
                return (this.cameraSqrDist) > other.cameraSqrDist ? -1 : 1;
            }
        }
    }
    private Map<Structure, List<Square>> squareMap = new HashMap<Structure, List<Square>>();

    public void addSquareList(Structure structure, List<Square> list) {
        squareMap.put(structure, list);
    }

    public void removeSquareList(Structure structure) {
        if (squareMap.containsKey(structure)) {
            squareMap.remove(structure);
        }
    }

    public List<Square> getSquareList(Structure structure) {
        return squareMap.get(structure);
    }

    public void sort(RenderableStructure structure, Camera camera) {
        List<Square> list = getSquareList(structure.getStructure());
        if (list == null) {
            return;
        }
        Vector3f transformedCameraPos = new Vector3f(camera.getInvZPos());
        structure.getTransformation().transform(transformedCameraPos);
        for (Square square : list) {
            square.updateCameraDist(transformedCameraPos);
        }
        Collections.sort(list);
    }
}
