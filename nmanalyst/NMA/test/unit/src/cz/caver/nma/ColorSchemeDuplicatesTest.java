package cz.caver.nma;

import java.io.InputStream;
import java.io.StringReader;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import static org.junit.Assert.assertTrue;
import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/**
 * No colour scheme is defined twice across the scheme files the colour controllers load into the one shared
 * ColorSchemeManager. A second definition of a scheme named Default is refused there and logged as an error at every
 * start, whatever its colours.
 *
 * @author pierreb
 */
public class ColorSchemeDuplicatesTest {

    /** The scheme files of the color, structure and tunnel modules, as their code names them. */
    private static final String[] SCHEME_FILES = {
        "resources/xml/colorSchemes.xml",
        "com/caversoft/structure/resources/color/colorSchemes.xml",
        "com/caversoft/tunnel/resources/color/colorSchemes.xml"
    };

    @Test
    public void noSchemeIsDefinedTwice() throws Exception {
        Map<String, List<String>> where = new TreeMap<>();
        int files = 0;
        for (String name : SCHEME_FILES) {
            for (URL url : Collections.list(getClass().getClassLoader().getResources(name))) {
                files++;
                NodeList schemes = parse(url).getElementsByTagName("scheme");
                for (int i = 0; i < schemes.getLength(); i++) {
                    Element s = (Element) schemes.item(i);
                    String key = s.getAttribute("type") + " / " + s.getAttribute("strategy") + " / " + s.getAttribute("name");
                    where.computeIfAbsent(key, k -> new ArrayList<>()).add(url.toString());
                }
            }
        }
        assertTrue("found " + files + " scheme files, expected at least " + SCHEME_FILES.length, files >= SCHEME_FILES.length);
        List<String> twice = new ArrayList<>();
        for (Map.Entry<String, List<String>> e : where.entrySet()) {
            if (e.getValue().size() > 1) {
                twice.add(e.getKey() + " in " + e.getValue());
            }
        }
        assertTrue(twice.size() + " schemes defined more than once:\n  " + String.join("\n  ", twice), twice.isEmpty());
    }

    private static org.w3c.dom.Document parse(URL url) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setValidating(false);
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        DocumentBuilder builder = factory.newDocumentBuilder();
        builder.setEntityResolver((publicId, systemId) -> new InputSource(new StringReader("")));
        try (InputStream in = url.openStream()) {
            return builder.parse(in);
        }
    }
}
