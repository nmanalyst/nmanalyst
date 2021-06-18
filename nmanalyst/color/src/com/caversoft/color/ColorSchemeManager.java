package com.caversoft.color;

import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.configuration.Configuration;
import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.core.utilities.resources.ResourceUtils;
import com.caversoft.core.utilities.xml.XMLUtils;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JOptionPane;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.TransformerException;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;
import org.w3c.dom.DOMException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * Manager of all available color schemes. It should be used as service through
 * standard NetBeans service provide and no other instances should be created.
 * Manager is responsible for all actions with color schemes such as load, save,
 * export, import, delete and add. It also supports notifications via
 * {@link ColorSchemeListener}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author Jan Stourac <author21@nmanalyst.invalid>
 * @author Henrich Lauko <author22@nmanalyst.invalid>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = ColorSchemeManager.class)
public class ColorSchemeManager {

    // TODO cannot use Log module since it depends on Color (us)
    private Logger log = Logger.getLogger(getClass().getName());
    
    private static final String GLOBAL_COLOR_SCHEME_NAME = "/resources/xml/colorSchemes.xml";
    public static final String USER_COLOR_SCHEME_FILE = "userColors.xml";
    private static final String COLOR_SCHEME_VERSION_2_0 = "2.0";
    public static final String XSD_LOCAL = "/resources/xml/colorSchemes.xsd";
    
    private final String userColorsDir;
    private final ColorSchemeNameComparator schemeNameComparator;
    /**
     * Registered color schemes, mapped by their coloring type and strategy
     * names.
     */
    private final Map<String, Map<String, SortedMap<String, ColorScheme>>> colorSchemes;
    private final List<ColorSchemeListener> listeners;

    public static ColorSchemeManager getDefault() {
        return Lookup.getDefault().lookup(ColorSchemeManager.class);
    }
    
    public ColorSchemeManager() {
        colorSchemes = new HashMap<>();
        listeners = new ArrayList<>();
        schemeNameComparator = new ColorSchemeNameComparator();

        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        userColorsDir = (String) configuration.getParameter("CAVER_COLORS_DIR");
        
        loadGlobalSchemes();
    }

    /**
     * Adds a color scheme.
     *
     * @param scheme color scheme to be added
     */
    public void addColorScheme(ColorScheme scheme) {
        Map<String, SortedMap<String, ColorScheme>> typeSchemes
                = colorSchemes.computeIfAbsent(scheme.getColoringTypeName(), k -> new HashMap<>());
        
        Map<String, ColorScheme> strategySchemes
                = typeSchemes.computeIfAbsent(scheme.getColoringStrategyName(), k -> new TreeMap<>(schemeNameComparator));
        
        ColorScheme oldScheme = strategySchemes.putIfAbsent(scheme.getName(), scheme);
        if (oldScheme == null) {
            fireColorSchemeAdded(scheme.getName());
        } else {
            log.log(Level.SEVERE, "Color scheme {0} is already present", scheme.getName());
        }
    }

    private SortedMap<String, ColorScheme> getStrategyColorSchemes(ColoringStrategy strategy) {
        return getStrategyColorSchemes(strategy.getType().getName(), strategy.getName());
    }
    
    private SortedMap<String, ColorScheme> getStrategyColorSchemes(String coloringType, String strategy) {
        if (colorSchemes.get(coloringType) == null
                || colorSchemes.get(coloringType).get(strategy) == null) {
            return Collections.emptySortedMap();
        }
        return colorSchemes.get(coloringType).get(strategy);
    }

    /**
     * Returns default color scheme for the coloring {@code strategy}.
     * <p>
     * TODO think about using Optional
     *
     * @param strategy
     * 
     * @return default (first in the list) color scheme for the strategy, or
     *   {@code null} if there are no schemes associated with the strategy
     */
    public ColorScheme getDefaultColorScheme(ColoringStrategy strategy) {
        return getDefaultColorScheme(strategy.getType(), strategy.getName());
    }

    /**
     * Returns default color scheme for the {@code type} and the
     * {@code strategy} given as its name.
     * <p>
     * TODO think about using Optional
     *
     * @param strategy
     * 
     * @return default (first in the list) color scheme for the strategy, or
     *   {@code null} if there are no schemes associated with the strategy
     */
    public ColorScheme getDefaultColorScheme(ColoringType type, String strategy) {
        return getDefaultColorScheme(type.getName(), strategy);
    }
    
    /**
     * Returns default color scheme for the {@code coloringType} and the
     * {@code strategy}, both given as their name.
     * <p>
     * TODO think about using Optional
     *
     * @param strategy
     * 
     * @return default (first in the list) color scheme for the strategy, or
     *   {@code null} if there are no schemes associated with the strategy
     */
    public ColorScheme getDefaultColorScheme(String coloringType, String strategy) {
        if (colorSchemes.get(coloringType) == null || colorSchemes.get(coloringType).get(strategy) == null) {
            return null;
        } else {
            return colorSchemes.get(coloringType).get(strategy).get(ColorScheme.DEFAULT_NAME);
        }
    }

    /**
     * Returns all registered color schemes for given coloring strategy.
     *
     * @param strategy coloring strategy
     * @return all color schemes registered for given strategy
     */
    public Collection<ColorScheme> getColorSchemes(ColoringStrategy strategy) {
        return Collections.unmodifiableCollection(getStrategyColorSchemes(strategy).values());
    }

    public Collection<ColorScheme> getColorSchemes(ColoringType type, String strategy) {
        return Collections.unmodifiableCollection(getStrategyColorSchemes(type.getName(), strategy).values());
    }
    
    /**
     * Returns color scheme associated with specified strategy and with
     * specified name.
     *
     * @param strategy
     * @param name
     * 
     * @return color scheme or {@code null} if does not exists
     */
    public ColorScheme getColorScheme(ColoringStrategy strategy, String name) {
        return getStrategyColorSchemes(strategy).get(name);
    }

    /**
     * Returns color scheme associated with specified strategy and with
     * specified name.
     *
     * @param coloringType
     * @param strategy
     * @param name
     * 
     * @return color scheme or {@code null} if does not exists
     */
    public ColorScheme getColorScheme(String coloringType, String strategy, String name) {
        return getStrategyColorSchemes(coloringType, strategy).get(name);
    }

    public void removeColorScheme(ColorScheme scheme) {
        Map<String, SortedMap<String, ColorScheme>> typeSchemes = colorSchemes.get(scheme.getColoringTypeName());
        if (typeSchemes == null) {
            return;
        }
        SortedMap<String, ColorScheme> strategySchemes = typeSchemes.get(scheme.getColoringStrategyName());
        if (strategySchemes == null) {
            return;
        }
        ColorScheme removed = strategySchemes.remove(scheme.getName());
        if (removed != null) {
            fireColorSchemeRemoved(removed.getName());
        }
    }
    
    /**
     * Returns true when scheme name is not used or is used by user defined
     * scheme.
     *
     * @param coloringStrategy
     * @param schemeName
     * @return
     */
    public boolean isUserColorSchemeName(ColoringStrategy coloringStrategy, String schemeName) {
        final ColorScheme scheme = getColorScheme(coloringStrategy, schemeName);
        return scheme == null || isUserColorScheme(scheme);
    }

    /**
     * Returns true when scheme is user-defined.
     *
     * @param scheme
     * @return
     */
    public boolean isUserColorScheme(ColorScheme scheme) {
        return scheme.getType().equals(ColorScheme.SchemeType.USER);
    }

    /**
     * Registers a new color scheme.
     *
     * @param scheme color scheme to be registered
     * 
     * @throws UserColorSchemeException
     */
    public void removeUserColorScheme(ColorScheme scheme) throws UserColorSchemeException {
        if (scheme == null) {
            throw new UserColorSchemeException("Color scheme does not exist!");
        }
        if (!isUserColorScheme(scheme)) {
            throw new UserColorSchemeException("Unable to remove built-in color schemes!");
        }
        
        removeColorScheme(scheme);
        saveUserColorSchemes();
    }

    public void removeUserColorScheme(ColoringStrategy strategy, String name) throws UserColorSchemeException {
        removeUserColorScheme(getColorScheme(strategy, name));
    }

    /**
     * Save user defined scheme to scheme collection.
     *
     * @param strategy
     * @param name name of the scheme
     * @param colors color differences against default scheme
     * 
     * @throws UserColorSchemeException
     */
    public void saveUserColorScheme(ColoringStrategy strategy, String name, Map<Integer, Color> colors) throws UserColorSchemeException {
        if (!isUserColorSchemeName(strategy, name)) {
            throw new UserColorSchemeException("Cannot ovewrite built-in color scheme!");
        }

        ColorScheme colorScheme = new ColorScheme.Builder(name)
                .ancestor(getDefaultColorScheme(strategy))
                .schemeType(ColorScheme.SchemeType.USER)
                .coloringStrategy(strategy.getName())
                .coloringType(strategy.getType().getName())
                .colors(colors)
                .build();

        addColorScheme(colorScheme);
        saveUserColorSchemes();
    }

    /**
     * Load schemes from specified file.
     *
     * @param file
     * @return schemes
     */
    public List<ColorScheme> importSchemes(File file) {
        if (file.exists()) {
            try {
                return loadSchemes(new FileInputStream(file), ColorScheme.SchemeType.USER);
            } catch (FileNotFoundException ex) {
                log.log(Level.SEVERE, "Failed to import schemes", ex);
            }
        }
        return null;
    }

    public void loadColorSchemes(String resource) {
        URL url = ResourceUtils.getSystemResource(resource);
        if (url == null) {
            log.log(Level.SEVERE, "Failed to load color schemes. Resource {0} not found", resource);
            return;
        }
        try {
            loadSchemes(url.openStream(), ColorScheme.SchemeType.BUILTIN);
        } catch (IOException ex) {
            log.log(Level.SEVERE, "Failed to load color schemes. Reading " + resource + " failed", ex);
        }
    }
    
    private void loadGlobalSchemes() {
        // directory for user color schemes is created if not already exists
        File colorsDir = new File(userColorsDir);
        if (!colorsDir.exists()) {
            colorsDir.mkdir();
        }
        
        // load built-in color schemes
        loadSchemes(ColorSchemeManager.class.getResourceAsStream(GLOBAL_COLOR_SCHEME_NAME),
                ColorScheme.SchemeType.BUILTIN);

        // load user color schemes
        File userColors = new File(userColorsDir, USER_COLOR_SCHEME_FILE);
        if (userColors.exists()) {
            try {
                loadSchemes(new FileInputStream(userColors), ColorScheme.SchemeType.USER);
            } catch (FileNotFoundException ex) {
                log.log(Level.SEVERE, "Failed to load schemes", ex);
            }
        }
    }

    private List<ColorScheme> loadSchemes(InputStream is, ColorScheme.SchemeType schemeType) {
        List<ColorScheme.Builder> schemes = new ArrayList<>(parseSchemes(is, schemeType));
        List<ColorScheme.Builder> toRemove = new ArrayList<>();
        
        for (ColorScheme.Builder s : schemes) {
            if (s.getName().equals(ColorScheme.DEFAULT_NAME)) {
                addColorScheme(s.build());
                toRemove.add(s);
            }
        }
        schemes.removeAll(toRemove);

        boolean collision = false;
        for (ColorScheme.Builder s : schemes) {
            if (getColorScheme(s.getColoringType(), s.getColoringStrategy(), s.getName()) != null) { //ak sa s uz nachadza v user schemach
                collision = true;
                break;
            }
        }

        if (collision) {
            int reply = JOptionPane.showConfirmDialog(null, "Some of your schemes will be overwritten. Would you like to continue?", "Schemes conflict", JOptionPane.YES_NO_OPTION);
            if (reply == JOptionPane.YES_OPTION) {
                return addSchemes(schemes);
            }
        } else {
            return addSchemes(schemes);
        }
        
        return null;
    }

    /**
     * Finds, loads and registers color schemes in given file.
     *
     * @param filePath path to XML file with color schemes
     */
    private Collection<ColorScheme.Builder> parseSchemes(InputStream is, ColorScheme.SchemeType schemeType) {
        Collection<ColorScheme.Builder> schemes = new ArrayList<>();
        
        try {
            DocumentBuilder db = XMLUtils.newBuilder();
            
            // parse documents using builder to get DOM representation of the XML files
            Document doc = db.parse(is);
            Element root = doc.getDocumentElement();
            
            // get and check document version
            String version = root.getAttribute("version");
            if (version == null || !version.equals(COLOR_SCHEME_VERSION_2_0)) {
                // no version element, version is < 2.0
                log.warning("Could not load color schemes since version < 2.0");
                return Collections.emptyList();
            }
            
            // color schemes for the strategy are found and registered
            NodeList colorSchemeNodes = root.getElementsByTagName("scheme");
            if (colorSchemeNodes != null && colorSchemeNodes.getLength() > 0) {
                for (int i = 0; i < colorSchemeNodes.getLength(); i++) {
                    Element scheme = (Element) colorSchemeNodes.item(i);
                    ColorScheme.Builder colorScheme = new ColorScheme.Builder(scheme.getAttribute("name"))
                            .schemeType(schemeType)
                            .coloringStrategy(scheme.getAttribute("strategy"))
                            .coloringType(scheme.getAttribute("type"));

                    NodeList colorsNodeList = scheme.getElementsByTagName("color");
                    for (int j = 0; j < colorsNodeList.getLength(); j++) {
                        Element atom = (Element) colorsNodeList.item(j);
                        Color color = new Color(
                                Float.parseFloat(atom.getAttribute("r")),
                                Float.parseFloat(atom.getAttribute("g")),
                                Float.parseFloat(atom.getAttribute("b")));
                        colorScheme.color(Integer.parseInt(atom.getAttribute("id")), color);
                    }
                    schemes.add(colorScheme);
                }
            }
        } catch (ParserConfigurationException | SAXException | IOException ex) {
            log.log(Level.SEVERE, "Failed to load color scheme", ex);
            Dialogs.showMessageDialog("The color scheme file seems to be corrupted. Color schemes were not loaded.", JOptionPane.ERROR_MESSAGE);
        }
        
        return schemes;
    }

    public void exportScheme(String name, ColoringStrategy strategy, Map<Integer, Color> colors, File outputFile) throws UserColorSchemeException {
        ColorScheme colorScheme = new ColorScheme.Builder(name)
                .ancestor(getDefaultColorScheme(strategy))
                .schemeType(ColorScheme.SchemeType.USER)
                .coloringStrategy(strategy.getName())
                .coloringType(strategy.getType().getName())
                .colors(colors)
                .build();

        addColorScheme(colorScheme);
        
        try {
            if (!outputFile.exists()) {
                outputFile.createNewFile();
            }
            saveUserColorScheme(name, new FileOutputStream(outputFile));
        } catch (IOException ex) {
            throw new UserColorSchemeException("Unable to save user schemes. Reason: " + ex.getMessage(), ex);
        }
    }

    /**
     * Save all user defined color schemes to specified file.
     *
     * @throws UserColorSchemeException
     */
    public synchronized void saveUserColorSchemes() throws UserColorSchemeException {
        try {
            File outputFile = new File(userColorsDir, USER_COLOR_SCHEME_FILE);

            if (!outputFile.exists()) {
                outputFile.createNewFile();
            }

            saveUserColorScheme(null, new FileOutputStream(outputFile));
        } catch (IOException ex) {
            throw new UserColorSchemeException("Unable to save user schemes. Reason: " + ex.getMessage(), ex);
        }
    }

    /**
     * Write a user defined color scheme to specified stream - if name is null
     * method stores all schemes.
     *
     * @param out a stream where the color scheme XML will be output
     * 
     * @throws UserColorSchemeException
     */
    private synchronized void saveUserColorScheme(String name, OutputStream out) throws UserColorSchemeException {
        try {
            Document doc = XMLUtils.newBuilder(getLocalXsd()).newDocument();
            
            Element root = doc.createElement("root");
            // add (optional) version attribute, since CA 2.0
            root.setAttribute("version", COLOR_SCHEME_VERSION_2_0);
            
            doc.appendChild(root);
            
            for (Map<String, SortedMap<String, ColorScheme>> typeSchemes : colorSchemes.values()) {
                for (Map<String, ColorScheme> strategySchemes : typeSchemes.values()) {
                    for (ColorScheme scheme : strategySchemes.values()) {
                        if (scheme.getType() != ColorScheme.SchemeType.USER) {
                            continue;
                        }
                        if (name != null && !scheme.getName().equals(name)) {
                            continue;
                        }

                        root.appendChild(schemeToXML(doc, scheme));
                    }
                }
            }
            
            XMLUtils.saveXML(doc, out);
        } catch (ParserConfigurationException | SAXException | DOMException | TransformerException ex) {
            throw new UserColorSchemeException("Unable to save user schemes. Reason: " + ex.getMessage(), ex);
        }
    }

    /**
     * Convert color scheme to XML representation.
     *
     * @param document original document (used for creation of elements)
     * @param scheme
     * @return
     */
    private Element schemeToXML(Document document, ColorScheme scheme) {
        Element se = document.createElement("scheme");
        se.setAttribute("name", scheme.getName());
        se.setAttribute("strategy", scheme.getColoringStrategyName());
        se.setAttribute("type", scheme.getColoringTypeName());

        for (Map.Entry<Integer, Color> c : scheme.getColorDifferences().entrySet()) {
            Element ce = document.createElement("color");
            ce.setAttribute("id", c.getKey().toString());
            ce.setAttribute("r", Float.toString(c.getValue().getR()));
            ce.setAttribute("g", Float.toString(c.getValue().getG()));
            ce.setAttribute("b", Float.toString(c.getValue().getB()));
            se.appendChild(ce);
        }

        return se;
    }

    /**
     * Adds listener to event fired when anything with color schemes had
     * changed.
     *
     * @param listener
     */
    public void addListener(ColorSchemeListener listener) {
        listeners.add(listener);
    }

    private void fireColorSchemeAdded(String name) {
        for (ColorSchemeListener listener : listeners) {
            listener.colorSchemeAdded(name);
        }
    }

    private void fireColorSchemeRemoved(String name) {
        for (ColorSchemeListener listener : listeners) {
            listener.colorSchemeRemoved(name);
        }
    }

    private InputStream getLocalXsd() {
        return getClass().getResourceAsStream(XSD_LOCAL);
    }

    private List<ColorScheme> addSchemes(Collection<ColorScheme.Builder> schemes) {
        List<ColorScheme> registered = new ArrayList<>();
        for (ColorScheme.Builder s : schemes) {
            s.ancestor(getDefaultColorScheme(s.getColoringType(), s.getColoringStrategy()));
            ColorScheme scheme = s.build();
            addColorScheme(scheme);
            registered.add(scheme);
        }
        return registered;
    }

    /**
     * Comparator of color scheme names. This comparator prefer default name for
     * color scheme.
     */
    private class ColorSchemeNameComparator implements Comparator<String> {

        @Override
        public int compare(String o1, String o2) {
            int ret = o1.compareToIgnoreCase(o2);

            if (ret == 0) {
                return ret;
            }

            if (o1.equals(ColorScheme.DEFAULT_NAME)) {
                return -1;
            }

            if (o2.equals(ColorScheme.DEFAULT_NAME)) {
                return 1;
            }

            return ret;
        }
    }
    
}
