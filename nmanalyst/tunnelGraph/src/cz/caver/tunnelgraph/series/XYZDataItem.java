package cz.caver.tunnelgraph.series;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public class XYZDataItem implements Comparable<XYZDataItem>, Cloneable {

    private Number x;
    private Number y;
    private Number z;

    public XYZDataItem(Number x, Number y, Number z) {
        if (x == null) {
            throw new IllegalArgumentException("x");
        }

        this.x = x;
        this.y = y;
        this.z = z;
    }

    public XYZDataItem(double x, double y, double z) {
        this(new Double(x), new Double(y), new Double(z));
    }

    public Number getX() {
        return x;
    }

    public double getXValue() {
        return x.doubleValue();
    }

    public Number getY() {
        return y;
    }

    public double getYValue() {
        return y.doubleValue();
    }

    public Number getZ() {
        return z;
    }

    public double getZValue() {
        return z.doubleValue();
    }

    public void setX(Number x) {
        if (x == null) {
            throw new IllegalArgumentException("x");
        }

        this.x = x;
    }

    public void setX(double x) {
        this.x = new Double(x);
    }

    public void setY(Number y) {
        if (y == null) {
            throw new IllegalArgumentException("y");
        }

        this.y = y;
    }

    public void setY(double y) {
        this.y = new Double(y);
    }

    public void setZ(Number z) {
        if (z == null) {
            throw new IllegalArgumentException("z");
        }

        this.z = z;
    }

    public void setZ(double z) {
        this.z = new Double(z);
    }

    @Override
    public int compareTo(XYZDataItem item) {
        if (item == null) {
            throw new IllegalArgumentException("item");
        }

        return (int) Math.signum(getXValue() - item.getXValue());
    }

    @Override
    protected Object clone() throws CloneNotSupportedException {
        return new XYZDataItem(x, y, z);
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == this) {
            return true;
        }

        if (!(obj instanceof XYZDataItem)) {
            return false;
        }

        XYZDataItem item = (XYZDataItem) obj;

        return x.equals(item.x) && y.equals(item.y) && z.equals(item.z);
    }

    //FIXME: TODO!!
    @Override
    public int hashCode() {
        return super.hashCode();
    }
}
