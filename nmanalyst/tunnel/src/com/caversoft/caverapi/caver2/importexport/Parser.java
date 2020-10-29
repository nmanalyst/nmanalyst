/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package com.caversoft.caverapi.caver2.importexport;

import java.text.NumberFormat;
import java.text.ParseException;
import java.util.Formatter;
import java.util.Locale;

/**
 *
 * @author Strnad
 */
public class Parser {

    public static final Locale LOCALE = Locale.US;

    public static float ParseFloat(String value) throws ParseException {
        NumberFormat nf = NumberFormat.getInstance(LOCALE);
        //Locale _locale = Locale.getDefault();
        //return Float.parseFloat(value);
        return nf.parse(value).floatValue();

        //value = value.replace('.', getSepa);

        //return Float.parseFloat(value);
    }

    public static String ExportFloat(float value) {
        StringBuilder sb = new StringBuilder();
        new Formatter(sb, LOCALE).format("%f", value);
        return sb.toString();
    }
}
