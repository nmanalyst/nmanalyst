package cz.caver.tunnelgraph.template;

import com.caversoft.log.Log;
import com.thoughtworks.xstream.XStream;
import com.thoughtworks.xstream.converters.basic.AbstractSingleValueConverter;
import com.thoughtworks.xstream.converters.reflection.PureJavaReflectionProvider;
import com.thoughtworks.xstream.io.xml.DomDriver;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.apache.commons.io.FilenameUtils;
import org.jfree.chart.plot.PlotOrientation;
import org.openide.modules.Places;

/**
 * TODO comment
 * 
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public class TemplateManager {

    private static final Log log = new Log(TemplateManager.class);
    
    private static final String GRAPH_TEMPLATES_DIR = "graphTemplates";
    private static final String TEMPLATE_ALIAS = "GraphTemplate";
    
    /**
     * Instance.
     */
    private static TemplateManager instance;
    
    private Map<Template, String> templates = new HashMap<>();
    private File templateDir;

    private TemplateManager() throws TemplateManagerException {
        InputStream is = null;
        try {
            XStream xs = getXStream();
            templateDir = getTemplateDir();

            File[] xmlFiles = templateDir.listFiles((dir, name) -> {
                return "xml".equals(FilenameUtils.getExtension(name).toLowerCase());
            });
            
            for (File file : xmlFiles) {
                is = new FileInputStream(file);

                try {
                    Object obj = xs.fromXML(is);
                    if (obj != null && obj instanceof Template) {
                        Template template = (Template) obj;
                        templates.put(template, file.getName());
                    }
                } catch (com.thoughtworks.xstream.io.StreamException ex) {
                    // bad file format
                    log.error(ex);
                }
            }

            if (templates.size() == 0) {
                newTemplate("default");
            }
        } catch (Exception ex) {
            throw new TemplateManagerException(ex);
        } finally {
            if (is != null) {
                try {
                    is.close();
                } catch (IOException ex) {
                    throw new TemplateManagerException("Cannot close input stream", ex);
                }
            }
        }
    }

    public static TemplateManager getInstance() throws TemplateManagerException {
        if (instance == null) {
            instance = new TemplateManager();
        }
        return instance;
    }

    public Set<Template> getTemplates() throws TemplateManagerException {
        return templates.keySet();
    }

    public Template getTemplateByName(String name) {
        if (name == null || name.equals("")) {
            throw new IllegalArgumentException("name is null nor empty");
        }

        for (Template template : templates.keySet()) {
            if (name.equals(template.getName())) {
                return template;
            }
        }

        return null;
    }

    public Template newTemplate(String name) throws TemplateManagerException {
        if (name == null || name.equals("")) {
            throw new IllegalArgumentException("name is null nor empty");
        }

        Template template = new Template(name);

        if (templates.containsKey(template)) {
            throw new IllegalArgumentException("template name already used");
        }

        File newTemplateFile = createTemplateFile(name);
        writeTemplate(newTemplateFile, template);

        templates.put(template, newTemplateFile.getName());
        return template;
    }

    public Template cloneTemplate(Template templateToClone, String name) throws TemplateManagerException {
        if (templateToClone == null) {
            throw new IllegalArgumentException("template is null.");
        }

        if (name == null || name.equals("")) {
            throw new IllegalArgumentException("name is null nor empty");
        }

        Template template = templateToClone.clone(name);

        if (templates.containsKey(template)) {
            throw new IllegalArgumentException("template name already used");
        }

        File newTemplateFile = createTemplateFile(name);
        writeTemplate(newTemplateFile, template);

        templates.put(template, newTemplateFile.getName());

        return template;
    }

    public void removeTemplate(Template template) throws TemplateManagerException {
        if (template == null) {
            throw new IllegalArgumentException("template is null");
        }
        if (!templates.containsKey(template)) {
            throw new IllegalArgumentException("unknown template");
        }
        removeTemplateFile(templates.get(template));
        templates.remove(template);
    }

    public void saveTemplate(Template template) throws TemplateManagerException {
        File templateFile = new File(templateDir, templates.get(template));
        writeTemplate(templateFile, template);
    }

    public void renameTemplate(Template template, String name) throws TemplateManagerException {
        if (name == null || name.equals("")) {
            throw new IllegalArgumentException("name is null or empty");
        }

        File templateFile = createTemplateFile(name);
        writeTemplate(templateFile, template.clone(name));

        removeTemplateFile(templates.get(template));
        templates.remove(template);

        template.setName(name);
        templates.put(template, templateFile.getName());

    }

    private void writeTemplate(File file, Template template) throws TemplateManagerException {
        XStream xs = getXStream();

        String xml = xs.toXML(template);
        OutputStream outputStream;
        try {
            outputStream = new FileOutputStream(file);
        } catch (IOException ex) {
            throw new TemplateManagerException("Cannot get output stream", ex);
        }

        DataOutputStream dataOutputStream = new DataOutputStream(outputStream);
        try {
            dataOutputStream.writeBytes(xml);
        } catch (IOException ex) {
            throw new TemplateManagerException("Cannot write data to template file", ex);
        } finally {
            try {
                outputStream.close();
            } catch (IOException ex) {
                throw new TemplateManagerException("Cannot close output stream", ex);
            }
        }
    }

    private File createTemplateFile(String templateName) {
        String name = validateFileName(templateName);

        File templateFile = new File(templateDir, name + ".xml");
        if (name.equals("") || templateFile.exists()) {
            name = Integer.toString(templateName.hashCode());
            templateFile = new File(templateDir, name + ".xml");
        }

        return templateFile;
    }

    private void removeTemplateFile(String name) throws TemplateManagerException {
        File template = new File(templateDir, name);
        if (!template.delete()) {
            throw new TemplateManagerException("File with template cannot be deleted");
        }
    }

    private XStream getXStream() {
        XStream xs = new XStream(new PureJavaReflectionProvider(), new DomDriver());
        
        xs.alias(TEMPLATE_ALIAS, Template.class);
        xs.registerConverter(new PlotOrientationConverter());
        
        return xs;
    }

    private File getTemplateDir() throws IOException {
        File dir = new File(Places.getUserDirectory(), GRAPH_TEMPLATES_DIR);
        if (!dir.exists()) {
            dir.mkdir();
        }
        return dir;
    }

    private String validateFileName(String name) {
        return name.replaceAll("[^a-zA-Z0-9_-]", "");
    }
    
    private static class PlotOrientationConverter extends AbstractSingleValueConverter {

        private static final String HORIZONTAL = "HORIZONTAL";
        private static final String VERTICAL = "VERTICAL";
        
        @SuppressWarnings("rawtypes")
        @Override
        public boolean canConvert(Class type) {
            return PlotOrientation.class.equals(type);
        }

        @Override
        public Object fromString(String string) {
            return HORIZONTAL.equals(string) ? PlotOrientation.HORIZONTAL : PlotOrientation.VERTICAL;
        }

        @Override
        public String toString(Object obj) {
            return PlotOrientation.HORIZONTAL.equals(obj) ? HORIZONTAL : VERTICAL;
        }
        
    }
    
}
