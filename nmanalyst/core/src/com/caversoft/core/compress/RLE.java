package com.caversoft.core.compress;

import gnu.trove.list.array.TByteArrayList;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class RLE {
    
    public static byte[] encode(byte[] data) {
        // resizable array backed byte array
        TByteArrayList bytes = new TByteArrayList(data.length / 2);
        for (int i = 0; i < data.length; i++) {
            int runLength = 1;
            while (runLength < 255 && i + 1 < data.length && data[i] == data[i + 1]) {
                runLength++;
                i++;
            }
            bytes.add((byte) runLength);
            bytes.add(data[i]);
        }
        return bytes.toArray();
    }
    
    public static byte[] decode(byte[] data) {
        // resizable array backed byte array
        TByteArrayList bytes = new TByteArrayList(2 * data.length);
        for (int i = 0; i < data.length; i += 2) {
            int runLength = data[i] & 0xff;
            byte value = data[i + 1];
            for (int j = 0; j < runLength; j++) {
                bytes.add(value);
            }
        }
        return bytes.toArray();
    }
    
}
