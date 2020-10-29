package cz.caver.gui.utilities;

import java.awt.Font;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButton;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.JSeparator;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;
import javax.swing.plaf.FontUIResource;
import javax.swing.plaf.basic.BasicOptionPaneUI;

/**
 * Look and Feel utilities.
 * 
 * @see http://stackoverflow.com/questions/3907047/how-to-change-the-default-font-size-in-the-swing-gtk-lookandfeel/3964997
 * @see http://www.programcreek.com/java-api-examples/index.php?source_dir=vsim-master/src/main/java/cl/almejo/vsim/GTKHelper.java
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class LookAndFeelUtils {

    public static final String GTK_LOOK_AND_FEEL_ID = "GTK";
    
    private static JOptionPane optionPane;
    
    public static boolean isGTKLookAndFeel() {
        LookAndFeel laf = UIManager.getLookAndFeel();
        
        return laf != null && GTK_LOOK_AND_FEEL_ID.equals(laf.getID());
    }
    
    public static void customizeGTKLookAndFeel() throws Exception {
        LookAndFeel laf = UIManager.getLookAndFeel();
        if (laf == null || !GTK_LOOK_AND_FEEL_ID.equals(laf.getID())) {
            // do nothing when GTK LaF is not set
            return;
        }
        
        // not clean but works
        new JFrame();
        new JDialog();
        new JPanel();
        new JLabel();
        new JButton();
        new JComboBox<Object>();
        new JRadioButton();
        new JCheckBox();
        new JTextArea();
        new JTextField();
        new JList<Object>();
        new JTable();
        new JToggleButton();
        new JSpinner();
        new JSlider();
        new JTabbedPane();
        new JMenu();
        new JMenuBar();
        new JMenuItem();
        new JCheckBoxMenuItem();
        new JRadioButtonMenuItem();
        new JToolBar();
        
        Object styleFactory;
        Field styleFactoryField = laf.getClass().getDeclaredField("styleFactory");
        styleFactoryField.setAccessible(true);
        styleFactory = styleFactoryField.get(laf);

        Field defaultFontField = styleFactory.getClass().getDeclaredField("defaultFont");
        defaultFontField.setAccessible(true);
        Font defaultFont = (Font) defaultFontField.get(styleFactory);
        if (defaultFont.getSize() >= 15) {
            Font newFont = defaultFont.deriveFont(defaultFont.getSize() - 2f);
            FontUIResource newFontUI = new FontUIResource(newFont);
            defaultFontField.set(styleFactory, newFontUI);
            // set titled border font
            UIManager.put("TitledBorder.font", newFont);
        }

        Field stylesCacheField = styleFactory.getClass().getDeclaredField("stylesCache");
        stylesCacheField.setAccessible(true);
        Object stylesCache = stylesCacheField.get(styleFactory);
        Map<?, ?> stylesMap = (Map<?, ?>) stylesCache;
        for (Object mo : stylesMap.values()) {
            Field f = mo.getClass().getDeclaredField("font");
            f.setAccessible(true);
            Font fo = (Font) f.get(mo);
            if (fo.getSize() >= 15) {
                f.set(mo, fo.deriveFont(fo.getSize() - 2f));
            }
        }
        
        // fix popup frames
        Object popupStyle = getGTKStyle(styleFactory, new JPopupMenu(), "POPUP_MENU");
        fixGTKThickness(popupStyle, "xThickness");
        fixGTKThickness(popupStyle, "yThickness");
        
        // fix separators
        Object separatorStyle = getGTKStyle(styleFactory, new JSeparator(), "POPUP_MENU_SEPARATOR");
        fixGTKThickness(separatorStyle, "yThickness");
    }
    
    private static Object getGTKStyle(Object styleFactory, JComponent component, String regionName) throws Exception {
        // create the region object 
        Class<?> regionClass = Class.forName("javax.swing.plaf.synth.Region");
        Field field = regionClass.getField(regionName);
        Object region = field.get(regionClass);

        // get and return the style 
        Class<?> styleFactoryClass = styleFactory.getClass();
        Method method = styleFactoryClass.getMethod("getStyle", JComponent.class, regionClass);
        method.setAccessible(true);
        
        return method.invoke(styleFactory, component, region);
    }
    
    private static void fixGTKThickness(Object style, String fieldName) throws Exception {
        Field field = style.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.setInt(style, Math.max(1, field.getInt(style)));
    }

    public static Icon getOptionPaneErrorIcon() throws Exception {
        if (!isGTKLookAndFeel()) {
            return UIManager.getIcon("OptionPane.errorIcon");
        }
        
        // get icon from GTK style
        if (optionPane == null) {
            optionPane = new JOptionPane();
        }
        
        Method getIconForTypeMethod = BasicOptionPaneUI.class.getDeclaredMethod("getIconForType", int.class);
        getIconForTypeMethod.setAccessible(true);
        
        return (Icon) getIconForTypeMethod.invoke(optionPane.getUI(), JOptionPane.ERROR_MESSAGE);
    }
    
}
