package cz.caver.controller.labeling;

import com.caversoft.color.Color;
import javax.vecmath.Vector3f;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class CustomPointLabel extends CustomLabel {

    private final Vector3f point;

    public CustomPointLabel(Vector3f point, String text, int fontSize, Color color) {
        super(null, text, fontSize, color);

        this.point = point;
    }

    public Vector3f getPoint() {
        return this.point;
    }

    @Override
    public int compareTo(CustomLabel o) {
        if (!(o instanceof CustomPointLabel)) {
            return -1;
        }

        Vector3f oPos = ((CustomPointLabel) o).getPoint();

        int res = Float.compare(this.getPoint().x, oPos.x);

        if (res == 0) {
            res = Float.compare(this.getPoint().y, oPos.y);
        }

        if (res == 0) {
            res = Float.compare(this.getPoint().z, oPos.z);
        }

        return res;
    }
}
