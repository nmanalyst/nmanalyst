package com.caversoft.core.utilities.xml;

import java.io.InputStream;
import java.io.OutputStream;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerConfigurationException;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import org.w3c.dom.Document;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

/**
 * Class contains useful utilities for using XML in standardized way.
 *
 * @author <a href="mailto:author21@nmanalyst.invalid">Jan Štourač</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class XMLUtils {

    /**
     * Creates new non-validating XML document builder.
     * 
     * @return non-validating XML document builder
     * 
     * @throws ParserConfigurationException
     * @throws SAXException 
     */
    public static DocumentBuilder newBuilder() throws ParserConfigurationException, SAXException {
        return newBuilder(null);
    }
    
    /**
     * Create a new XML document builder. The builder is a validating builder
     * when a schema is provided using nom-{@code null schemaIn}.
     * 
     * @param schemaIn schema input stream or {@code null}
     * 
     * @return XML document builder
     * 
     * @throws ParserConfigurationException
     * @throws SAXException 
     */
    public static DocumentBuilder newBuilder(InputStream schemaIn) throws ParserConfigurationException, SAXException {
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        
        dbf.setNamespaceAware(true);
        if (schemaIn != null) {
            SchemaFactory sf = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
            Schema schema = sf.newSchema(new StreamSource(schemaIn));
            dbf.setSchema(schema);
        }

        // using factory to get an instance of document builder
        DocumentBuilder db = dbf.newDocumentBuilder();
        db.setErrorHandler(new ErrorHandler() {
            @Override
            public void warning(SAXParseException exception) throws SAXException {
                throw new SAXException(exception);
            }

            @Override
            public void error(SAXParseException exception) throws SAXException {
                throw new SAXException(exception);
            }

            @Override
            public void fatalError(SAXParseException exception) throws SAXException {
                throw new SAXException(exception);
            }
        });
        
        return db;
    }

    /**
     * Save formatted XML file to specified output stream.
     *
     * @param doc
     * @param out
     * @throws TransformerConfigurationException
     * @throws TransformerException
     */
    public static void saveXML(Document doc, OutputStream out) throws TransformerConfigurationException, TransformerException {
        DOMSource source = new DOMSource(doc);
        StreamResult result = new StreamResult(out);
        Transformer transformer = getTransformer();
        transformer.transform(source, result);
    }

    /**
     * Get initialized and configured XML tranformer.
     *
     * @return
     * @throws TransformerConfigurationException
     */
    public static Transformer getTransformer() throws TransformerConfigurationException {
        TransformerFactory transformerFactory = TransformerFactory.newInstance();
        Transformer transformer = transformerFactory.newTransformer();
        transformer.setOutputProperty(OutputKeys.INDENT, "yes");
        transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4");
        return transformer;
    }
    
}
