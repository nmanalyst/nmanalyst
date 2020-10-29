/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package com.caversoft.core.utilities.reporting;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.Properties;
import javax.activation.DataHandler;
import javax.activation.DataSource;
import javax.activation.FileDataSource;
import javax.mail.BodyPart;
import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.Multipart;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.AddressException;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeBodyPart;
import javax.mail.internet.MimeMessage;
import javax.mail.internet.MimeMultipart;
import javax.swing.JOptionPane;

/**
 *A class for sending report e-mails.
 * 
 * @author Katarina Furmanova <author03@nmanalyst.invalid>
 */
public class ErrorReporting {
    /*
     * E-mail addres to which the reports are sent.
     */
    private static final String SEND_TO_EMAIL = "x+4256572892430@mail.asana.com";
      

    /**
     * Method for sending email with bug report.
     *
     * @param subject subject of the e-mail
     * @param description text body of the e-mail
     * @param stack exception stack trace
     * @param attachStack idicates whether stack trace should be attached
     * @param log application log
     * @param attachLog idicates whether application log should be attached
     * @return true if e-mail was successfully sent, false otherwise
     */
    public static boolean sendReport(String subject, String description, String stack, boolean attachStack, String log, boolean attachLog) {
        Charset charset = Charset.forName("US-ASCII");
        File logFile = new File("log.txt");
        if (attachLog) {
            try (BufferedWriter writer = Files.newBufferedWriter(logFile.toPath(), charset)) {
                writer.write(log, 0, log.length());
            } catch (IOException x) {
                System.err.format("IOException: %s%n", x);
            }
        }
        File reportFile = new File("stack_trace.txt");
        if (attachStack) {
            try (BufferedWriter writer = Files.newBufferedWriter(reportFile.toPath(), charset)) {
                writer.write(stack, 0, stack.length());
            } catch (IOException x) {
                System.err.format("IOException: %s%n", x);
            }
        }


        // Recipient's email ID needs to be mentioned.
        String to = SEND_TO_EMAIL;

        // TODO email
        String from = "";

        // TODO SMTP server
        String host = "";//"smtp.gmail.com";

        //TODO password
        String pass = "";


        // Get system properties
        Properties props = System.getProperties();
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.host", host);
        props.put("mail.smtp.user", from);
        props.put("mail.smtp.password", pass);
        props.put("mail.smtp.port", "587");
        props.put("mail.smtp.auth", "true");

        Session session = Session.getDefaultInstance(props);
        MimeMessage message = new MimeMessage(session);

        try {
            message.setFrom(new InternetAddress(from));
            message.addRecipient(Message.RecipientType.TO, new InternetAddress(to));

            message.setSubject(subject);
            BodyPart messageBodyPart = new MimeBodyPart();
            messageBodyPart.setText(description);
            Multipart multipart = new MimeMultipart();
            multipart.addBodyPart(messageBodyPart);
            if (attachStack) {
                messageBodyPart = new MimeBodyPart();
                DataSource source = new FileDataSource(reportFile);
                messageBodyPart.setDataHandler(new DataHandler(source));
                messageBodyPart.setFileName(reportFile.getName());
                multipart.addBodyPart(messageBodyPart);
            }
            if (attachLog) {
                messageBodyPart = new MimeBodyPart();
                DataSource source = new FileDataSource(logFile);
                messageBodyPart.setDataHandler(new DataHandler(source));
                messageBodyPart.setFileName(logFile.getName());
                multipart.addBodyPart(messageBodyPart);
            }


            message.setContent(multipart);

            Transport transport = session.getTransport("smtp");
            transport.connect(host, from, pass);
            transport.sendMessage(message, message.getAllRecipients());
            transport.close();
            reportFile.delete();
            logFile.delete();
            return true;
        } catch (AddressException ae) {
            JOptionPane.showMessageDialog(null, "Your report message could not be delivered.", "Sending failed!", JOptionPane.ERROR_MESSAGE);
            reportFile.delete();
            logFile.delete();
            return false;
        } catch (MessagingException me) {
            JOptionPane.showMessageDialog(null, "Your report message could not be delivered.", "Sending failed!", JOptionPane.ERROR_MESSAGE);
            reportFile.delete();
            logFile.delete();
            return false;
        }
    }
}
