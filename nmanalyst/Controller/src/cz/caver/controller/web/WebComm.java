package cz.caver.controller.web;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.StringReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.UnknownHostException;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.openide.util.Exceptions;
import org.w3c.dom.Document;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class WebComm {

    /**
     *
     * @param xmlString
     * @return
     */
    public static Document loadXml(String xmlString) {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        DocumentBuilder builder;
        try {
            builder = factory.newDocumentBuilder();
            Document document = builder.parse(new InputSource(new StringReader(xmlString)));

            return document;
        } catch (ParserConfigurationException | SAXException | IOException e) {
            Exceptions.printStackTrace(e);
        }

        return null;
    }

    public static Document sendGetRequestGetXml(String targetURL, String urlParameters) throws Exception {
        return WebComm.sendRequestGetXml(targetURL, "GET", urlParameters);
    }

    public static Document sendPostRequestGetXml(String targetURL, String urlParameters) throws Exception {
        return WebComm.sendRequestGetXml(targetURL, "POST", urlParameters);
    }

    public static Document sendRequestGetXml(String targetURL, String method, String urlParameters) throws Exception {
        return WebComm.loadXml(sendRequest(targetURL, method, urlParameters));
    }

    public static String sendGetRequest(String targetURL, String urlParameters) throws Exception {
        return WebComm.sendRequest(targetURL, "GET", urlParameters);
    }

    public static String sendPostRequest(String targetURL, String urlParameters) throws Exception {
        return WebComm.sendRequest(targetURL, "POST", urlParameters);
    }

    public static String sendRequest(String targetURL, String method, String urlParameters) throws Exception {
        URL url;
        HttpURLConnection connection = null;
        try {
            //String urlData = targetURL + urlParameters;

            //Create connection
            url = new URL(targetURL);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod(method);
            connection.setRequestProperty("Content-Type",
                    "application/x-www-form-urlencoded");

            connection.setRequestProperty("Content-Length", ""
                    + Integer.toString(urlParameters.getBytes().length));
            connection.setRequestProperty("Content-Language", "en-US");

            connection.setUseCaches(false);
            connection.setDoInput(true);
            connection.setDoOutput(true);

            try (DataOutputStream wr = new DataOutputStream(
                    connection.getOutputStream())) {
                wr.writeBytes(urlParameters);
                wr.flush();
            }

            //Get Response	
            InputStream is = connection.getInputStream();
            StringBuilder response;
            try (BufferedReader rd = new BufferedReader(new InputStreamReader(is))) {
                String line;
                response = new StringBuilder();
                while ((line = rd.readLine()) != null) {
                    response.append(line);
                    response.append('\r');
                }
            }

            String result = response.toString();

            return result;

        } catch (UnknownHostException e) {
            connection = null;            
            throw e;
        } catch (Exception e) {
            connection = null;
            System.err.println(e.toString());
            return null;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    public static void printDocument(Document doc, OutputStream out) throws IOException, TransformerException {
        TransformerFactory tf = TransformerFactory.newInstance();
        Transformer transformer = tf.newTransformer();
        transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no");
        transformer.setOutputProperty(OutputKeys.METHOD, "xml");
        transformer.setOutputProperty(OutputKeys.INDENT, "yes");
        transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
        transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4");

        transformer.transform(new DOMSource(doc),
                new StreamResult(new OutputStreamWriter(out, "UTF-8")));
    }

    public static String printDocument(Document doc) {
        OutputStream out = new ByteArrayOutputStream();
        try {
            WebComm.printDocument(doc, out);
        } catch (IOException | TransformerException exc) {
            Exceptions.printStackTrace(exc);
        }
        return out.toString();
    }
}
