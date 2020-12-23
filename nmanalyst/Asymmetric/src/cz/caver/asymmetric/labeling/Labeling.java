package cz.caver.asymmetric.labeling;

import cz.caver.asymmetric.macrogrid.MacroGrid;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author Adam Jurčík <author06@nmanalyst.invalid>
 */
public class Labeling {

    private Label labeling[][][];
    private LabelService labelService;

    private static class LabelService {

        private int nextLabelId = 1;
        private List<LabelClass> classes = new ArrayList<>();
        private Map<Label, LabelClass> labels = new HashMap<>();

        public Label createLabel() {
            Label label = new Label(nextLabelId);
            LabelClass clazz = new LabelClass(label);
            // register new label
            classes.add(clazz);
            labels.put(label, clazz);
            // increment next unused label ID
            nextLabelId++;
            return label;
        }

        public Label getOrMergeLabel(Label first, Label second) {
            Label label;
            if (first.equals(second)) {
                label = first;
            } else {
                label = mergeLabels(second, first);
            }
            return label;
        }

        public Label mergeLabels(Label first, Label second) {
            LabelClass firstClass = labels.get(first);
            LabelClass secondClass = labels.get(second);

            if (!firstClass.equals(secondClass)) {
                firstClass.merge(secondClass);
                for (Label label : secondClass) {
                    labels.put(label, firstClass);
                }
                classes.remove(secondClass);
            }

            return firstClass.first();
        }

        public Label mergeLabels(Label first, Label second, Label third) {
            return mergeLabels(mergeLabels(first, second), third);
        }

        public int getLabelCount() {
            return classes.size();
        }

        public Label getRepresentant(Label label) {
            return labels.get(label).first();
        }

        public void resolveLabels() {
            labels.clear();
            // sort label classes by area descending
            Collections.sort(classes, new Comparator<LabelClass>() {
                @Override
                public int compare(LabelClass left, LabelClass right) {
                    int leftArea = left.getArea();
                    int rightArea = right.getArea();
                    if (leftArea > rightArea) {
                        return -1;
                    } else if (leftArea == rightArea) {
                        return 0;
                    } else {
                        return 1;
                    }
                }
            });

            // relabel labels and put front to the map
            int labelId = 1;
            for (LabelClass clazz : classes) {
                clazz.resolve(labelId);
                labelId++;
            }
        }
    }

    public void compute(MacroGrid grid) {
        labelService = new LabelService();
        labeling = new Label[grid.getVoxelsCount().x][grid.getVoxelsCount().y][grid.getVoxelsCount().z];
        for (int x = 0; x < grid.getVoxelsCount().x; x++) {
            for (int y = 0; y < grid.getVoxelsCount().y; y++) {
                for (int z = 0; z < grid.getVoxelsCount().z; z++) {
                    // ignore pixels from frontground
                    boolean value = grid.getVoxel(x, y, z);
                    if (value == false) {
                        continue;
                    }
                    // get neighbouring values and compute the label
                    labeling[x][y][z] = computeLabel(
                            x > 1 ? labeling[x - 1][y][z] : null,
                            y > 1 ? labeling[x][y - 1][z] : null,
                            z > 1 ? labeling[x][y][z - 1] : null);
                    labeling[x][y][z].increment();
                }
            }
        }

        for (int x = 0; x < grid.getVoxelsCount().x; x++) {
            for (int y = 0; y < grid.getVoxelsCount().y; y++) {
                for (int z = 0; z < grid.getVoxelsCount().z; z++) {
                    if (labeling[x][y][z] != null) {
                        labeling[x][y][z] = labelService.getRepresentant(labeling[x][y][z]);
                    }
                }
            }
        }

        // resolve labels
        labelService.resolveLabels();
    }

    private Label computeLabel(Label left, Label bottom, Label front) {
        // choose label for voxel from left, top or front neighbour
        Label label;

        // all same
        if (left != null && bottom != null && front != null) {
            if (front.equals(bottom) && bottom.equals(left)) {
                label = front;
            } else {
                label = labelService.mergeLabels(left, bottom, front);
            }
        } else if (left != null && bottom != null && front == null) {
            label = labelService.getOrMergeLabel(left, bottom);
        } else if (left != null && bottom == null && front != null) {
            label = labelService.getOrMergeLabel(left, front);
        } else if (left == null && bottom != null && front != null) {
            label = labelService.getOrMergeLabel(bottom, front);
        } else if (left != null && bottom == null && front == null) {
            label = left;
        } else if (left == null && bottom != null && front == null) {
            label = bottom;
        } else if (left == null && bottom == null && front != null) {
            label = front;
        } else {
            label = labelService.createLabel();
        }
        return label;
    }

    public int getLabelCount() {
        return labelService.getLabelCount();
    }

    public Label getLabel(int x, int y, int z) {
        return labeling[x][y][z];
    }
}
