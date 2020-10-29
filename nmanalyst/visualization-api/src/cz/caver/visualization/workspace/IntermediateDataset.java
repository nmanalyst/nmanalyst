package cz.caver.visualization.workspace;

import static cz.caver.visualization.dataset.DefaultDataset.EXPORT_DELIMETER;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.openide.util.Exceptions;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;

public class IntermediateDataset {

    public List<IntermediateDataItem> intermediateDataItems = new ArrayList<>();

    public IntermediateDataset(File file) {
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            boolean readingHeader = true;
            // mapping
            Map<GenericProperty, Integer> propertyMapping = new HashMap<>();
            Map<String, Integer> extraMapping = new HashMap<>();

            while ((line = br.readLine()) != null) {
                if (readingHeader) {
                    String[] propertyNames = line.split(EXPORT_DELIMETER);

                    int index = 0;
                    for (String propertyName : propertyNames) {
                        GenericProperty property = PropertyController_OLD.getDefault().findProperty(propertyName);
                        if (property != null) {
                            propertyMapping.put(property, index);
                        } else {
                            extraMapping.put(propertyName, index);
                        }
                        index++;
                    }
                    readingHeader = false;
                } else {
                    IntermediateDataItem item = new IntermediateDataItem();
                    intermediateDataItems.add(item);
                    String[] values = line.split(EXPORT_DELIMETER);
                    
                    for (GenericProperty property : propertyMapping.keySet()) {
                        item.properties.put(property, values[propertyMapping.get(property)]);
                    }
                    for (String property : extraMapping.keySet()) {
                        item.extra.put(property, values[extraMapping.get(property)]);
                    }
                }
            }

        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }
    }
}
