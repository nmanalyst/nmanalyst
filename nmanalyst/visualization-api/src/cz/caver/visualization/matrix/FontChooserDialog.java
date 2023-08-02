/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.visualization.matrix;

/**
 *
 * @author Pierre
 */
import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

public class FontChooserDialog extends JDialog {

    private boolean confirmed = false;
    private JComboBox<String> fontNameInput;
    private JComboBox<Integer> fontSizeInput;
    private JComboBox<String> fontStyleInput;

    public FontChooserDialog(Frame parentFrame) {
        super(parentFrame, "Font Chooser", true);

        // Add font names
        GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
        String[] fontNames = ge.getAvailableFontFamilyNames();
        fontNameInput = new JComboBox<>(fontNames);

        // Add font sizes
        Integer[] fontSizes = new Integer[30];
        for (int i = 0; i < fontSizes.length; i++) {
            fontSizes[i] = i + 10;
        }
        fontSizeInput = new JComboBox<>(fontSizes);

        // Add font styles
        String[] fontStyles = {"Plain", "Bold", "Italic", "Bold Italic"};
        fontStyleInput = new JComboBox<>(fontStyles);

        JButton okButton = new JButton("OK");
        okButton.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                confirmed = true;
                dispose();
            }
        });

        JButton cancelButton = new JButton("Cancel");
        cancelButton.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });

        JPanel inputPanel = new JPanel();
        inputPanel.add(new JLabel("Font:"));
        inputPanel.add(fontNameInput);
        inputPanel.add(new JLabel("Size:"));
        inputPanel.add(fontSizeInput);
        inputPanel.add(new JLabel("Style:"));
        inputPanel.add(fontStyleInput);

        JPanel buttonPanel = new JPanel();
        buttonPanel.add(okButton);
        buttonPanel.add(cancelButton);

        Container contentPane = getContentPane();
        contentPane.setLayout(new BorderLayout());
        contentPane.add(inputPanel, BorderLayout.CENTER);
        contentPane.add(buttonPanel, BorderLayout.PAGE_END);
        pack();
        setLocationRelativeTo(parentFrame);
    }

    public Font showDialog() {
        confirmed = false;
        setVisible(true);
        if (confirmed) {
            String fontName = (String) fontNameInput.getSelectedItem();
            int fontSize = (Integer) fontSizeInput.getSelectedItem();
            String fontStyleStr = (String) fontStyleInput.getSelectedItem();
            int fontStyle;
            if ("Bold".equals(fontStyleStr)) {
                fontStyle = Font.BOLD;
            } else if ("Italic".equals(fontStyleStr)) {
                fontStyle = Font.ITALIC;
            } else if ("Bold Italic".equals(fontStyleStr)) {
                fontStyle = Font.BOLD | Font.ITALIC;
            } else {
                fontStyle = Font.PLAIN;
            }
            return new Font(fontName, fontStyle, fontSize);
        } else {
            return null;
        }
    }
}

