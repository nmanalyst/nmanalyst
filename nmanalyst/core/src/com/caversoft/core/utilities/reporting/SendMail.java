package com.caversoft.core.utilities.reporting;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.swing.JOptionPane;
import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.http.HttpResponse;
import org.apache.http.HttpStatus;
import org.apache.http.client.HttpClient;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.ContentType;
import org.apache.http.entity.mime.MultipartEntityBuilder;
import org.apache.http.impl.client.HttpClientBuilder;

/**
 * This class supports sending an error report to Asana using CAVER web server
 * ({@code www.caver.cz}).
 * 
 * @author <a href="author03@nmanalyst.invalid">Katarína Furmanová</a>
 * @author <a href="author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class SendMail {

    private static final String REPORT_SERVICE_URL = "https://www.caver.cz/report.php";
    
    private static Logger logger = Logger.getLogger(SendMail.class.getName());
    
    public static boolean send(String subject, String description, String email,
            Map<Integer, String> stackTraces, String log, boolean attachLog) {
        
        // create temporary report directory
        File reportDir;
        try {
            reportDir = Files.createTempDirectory("report").toFile();
        } catch (IOException ex) {
            logger.log(Level.SEVERE, "Unexpected error."
                    + " Failed to create temporary report directory", ex);
            return false;
        }
        
        List<File> files = new ArrayList<>();
        
        Charset charset = Charset.forName("UTF-8");
        File logFile = new File(reportDir, "log.txt");
        if (attachLog) {
            try (BufferedWriter writer = Files.newBufferedWriter(logFile.toPath(), charset)) {
                writer.write(log, 0, log.length());
                files.add(logFile);
            } catch (IOException ex) {
                logger.log(Level.SEVERE, "Unexpected error", ex);
            }
        }
        
        Optional.ofNullable(stackTraces)
                .orElse(Collections.emptyMap())
                .forEach((i, st) -> {
            // write stack trace file per record
            File reportFile = new File(reportDir, "stack_trace." + i + ".txt");
            try (BufferedWriter writer = Files.newBufferedWriter(reportFile.toPath(), charset)) {
                writer.write(st, 0, st.length());
                files.add(reportFile);
            } catch (IOException ex) {
                logger.log(Level.SEVERE, "Unexpected error", ex);
            }
        });

        File attachmentZip = new File(reportDir, "attachment.zip");
        try {
            FileInputStream[] ins = new FileInputStream[files.size()];
            for (int i = 0; i < files.size(); i++) {
                ins[i] = new FileInputStream(files.get(i));
            }
            try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(attachmentZip))) {
                for (int i = 0; i < ins.length; i++) {
                    ZipEntry entry = new ZipEntry(files.get(i).getName());
                    zos.putNextEntry(entry);
                    int count;
                    byte[] buffer = new byte[512];
                    while ((count = ins[i].read(buffer)) != -1) {
                        zos.write(buffer, 0, count);
                    }
                    // prevent escaping from loop when some close fails
                    IOUtils.closeQuietly(ins[i]);
                }
            }
            
            HttpClient client = HttpClientBuilder.create().build();
            MultipartEntityBuilder entity = MultipartEntityBuilder.create()
                        // auth token (same for all instances, just simple auth mechanism for random bots)
                        .addTextBody("auth", "REMOVED-IN-PUBLIC-COPY")
                        .addTextBody("subject", subject)
                        // prevents BAD REQUEST response from service
                        .addTextBody("msg", StringUtils.defaultIfBlank(description, "(empty)"))
                        .addTextBody("email", StringUtils.defaultIfBlank(email, "(empty)"));
            if (attachmentZip.exists()) {
                entity.addBinaryBody("attachment", attachmentZip, ContentType.create("application/zip"), "attachement.zip");
            }

            HttpPost request = new HttpPost(REPORT_SERVICE_URL);
            request.setEntity(entity.build());
            
            HttpResponse response = client.execute(request);

            // AJ: probably no need to get content of response
//            StringWriter writer = new StringWriter();
//            IOUtils.copy(response.getEntity().getContent(), writer, StandardCharsets.US_ASCII);

            int status = response.getStatusLine().getStatusCode();
            if (status != HttpStatus.SC_OK) {
                logger.log(Level.SEVERE, "Report request failed on the server with return code: {0}", status);
                JOptionPane.showMessageDialog(null, "Your report message could not be delivered.", "Sending failed!", JOptionPane.ERROR_MESSAGE);
                return false;
            } else {
                return true;
            }
        } catch (IOException | UnsupportedOperationException ex) {
            logger.log(Level.SEVERE, "Failed to send the report", ex);
            JOptionPane.showMessageDialog(null, "Your report message could not be delivered.", "Sending failed!", JOptionPane.ERROR_MESSAGE);
            return false;
        } finally {
            // delete all files, if any
            files.forEach(File::delete);
            if (attachmentZip.exists()) {
                attachmentZip.delete();
            }
            // delete temporary report directory
            reportDir.delete();
        }

    }

}
