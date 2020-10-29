package com.caversoft.loader.gromacs;

import com.caversoft.core.lang.PrimitiveConstants;
import com.caversoft.loader.FormatException;
import com.caversoft.structure.io.AtomPositionsInput;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 * Input stream for reading XTC Gromacs trajectory files.
 * <p>
 * TODO doubles
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class XTCInputStream implements AtomPositionsInput, AutoCloseable {

    /**
     * Data input.
     */
    private DataInputStream in;
    /**
     * Compressed data.
     */
    private int[] compressedCoordsData;
    
    public XTCInputStream(InputStream is) {
        in = new DataInputStream(is);
    }
    
    @Override
    public List<Vector3f> readPositions() throws IOException {
        // int magic
        in.skipBytes(PrimitiveConstants.SIZE_INT);
        // int atomCount
        in.skipBytes(PrimitiveConstants.SIZE_INT);
        // int simulationStep
        in.skipBytes(PrimitiveConstants.SIZE_INT);
        // float simulationTime
        in.skipBytes(PrimitiveConstants.SIZE_FLOAT);

        // float box[3][3]
        in.skipBytes(3 * 3 * PrimitiveConstants.SIZE_FLOAT);

        return readXtc3dfcoords();
    }

    private static final int XTC_MAGICINTS[] = {
        0, 0, 0, 0, 0, 0, 0, 0, 0, 8, 10, 12, 16, 20, 25, 32, 40, 50, 64,
        80, 101, 128, 161, 203, 256, 322, 406, 512, 645, 812, 1024, 1290,
        1625, 2048, 2580, 3250, 4096, 5060, 6501, 8192, 10321, 13003, 16384,
        20642, 26007, 32768, 41285, 52015, 65536, 82570, 104031, 131072,
        165140, 208063, 262144, 330280, 416127, 524287, 660561, 832255,
        1048576, 1321122, 1664510, 2097152, 2642245, 3329021, 4194304,
        5284491, 6658042, 8388607, 10568983, 13316085, 16777216
    };
    
    private static final int FIRSTIDX = 9;

    private List<Vector3f> readXtc3dfcoords() throws FormatException, IOException {
        int size = 0;
        float precision;

        List<Integer> buf = new ArrayList<>(3);

        int minint[] = new int[3];
        int maxint[] = new int[3];
        int smallidx;

        int sizeint[] = new int[3];
        int sizesmall[] = new int[3];
        int bitsizeint[] = new int[3];
        int size3;
        int flag, k;
        int small, smaller, i, is_smaller, run;
        int tmp;
        int thiscoord[] = new int[3];
        int prevcoord[] = new int[3];

        int lsize;
        int bitsize;
        float inv_precision;

        List<Float> result = new ArrayList<>();
        
        lsize = in.readInt();

        if (size != 0 && lsize != size) {
            System.err.println("size lsize error");
            throw new FormatException();
        }

        size = lsize;
        size3 = size * 3;

        if (size <= 9) {
            for (int a = 0; a < size; a++) {
                result.add(in.readFloat());
            }

            List<Vector3f> coordinates = new ArrayList<>();
            for (int a = 0; a < size3; a += 3) {
                coordinates.add(new Vector3f(result.get(a) * 10, result.get(a + 1) * 10, result.get(a + 2) * 10));
            }

            return coordinates;
        }
        precision = in.readFloat();

        buf.add(0);
        buf.add(0);
        buf.add(0);

        minint[0] = in.readInt();
        minint[1] = in.readInt();
        minint[2] = in.readInt();
        maxint[0] = in.readInt();
        maxint[1] = in.readInt();
        maxint[2] = in.readInt();

        sizeint[0] = maxint[0] - minint[0] + 1;
        sizeint[1] = maxint[1] - minint[1] + 1;
        sizeint[2] = maxint[2] - minint[2] + 1;

        /* check if one of the sizes is to big to be multiplied */
        if ((sizeint[0] | sizeint[1] | sizeint[2]) > 0xffffff) {
            bitsizeint[0] = sizeofint(sizeint[0]);
            bitsizeint[1] = sizeofint(sizeint[1]);
            bitsizeint[2] = sizeofint(sizeint[2]);
            bitsize = 0; /* flag the use of large sizes */

        } else {
            bitsize = sizeofints(3, sizeint);
        }

        smallidx = in.readInt();

        smaller = XTC_MAGICINTS[FIRSTIDX > smallidx - 1 ? FIRSTIDX : smallidx - 1] / 2;
        small = XTC_MAGICINTS[smallidx] / 2;
        sizesmall[0] = sizesmall[1] = sizesmall[2] = XTC_MAGICINTS[smallidx];

        buf.set(0, in.readInt());

        compressedCoordsData = new int[buf.get(0)];

        for (int b = 0; b < compressedCoordsData.length; b++) {
            compressedCoordsData[b] = in.readByte() & 0xff;
        }

        // docist modulo
        if (buf.get(0) % 4 > 0) {
            in.skipBytes(4 - (buf.get(0) % 4));
        }

        buf.set(0, 0);
        buf.set(1, 0);
        buf.set(2, 0);

        inv_precision = 1.0f / precision;
        run = 0;
        i = 0;

        while (i < lsize) {
            if (bitsize == 0) {
                thiscoord[0] = receivebits(buf, bitsizeint[0]);
                thiscoord[1] = receivebits(buf, bitsizeint[1]);
                thiscoord[2] = receivebits(buf, bitsizeint[2]);
            } else {
                receiveints(buf, 3, bitsize, sizeint, thiscoord);
            }

            i++;

            thiscoord[0] += minint[0];
            thiscoord[1] += minint[1];
            thiscoord[2] += minint[2];

            prevcoord[0] = thiscoord[0];
            prevcoord[1] = thiscoord[1];
            prevcoord[2] = thiscoord[2];

            flag = receivebits(buf, 1);
            is_smaller = 0;
            if (flag == 1) {
                run = receivebits(buf, 5);
                is_smaller = run % 3;
                run -= is_smaller;
                is_smaller--;
            }
            if (run > 0) {
                for (k = 0; k < run; k += 3) {
                    receiveints(buf, 3, smallidx, sizesmall, thiscoord);
                    i++;

                    thiscoord[0] += prevcoord[0] - small;
                    thiscoord[1] += prevcoord[1] - small;
                    thiscoord[2] += prevcoord[2] - small;
                    if (k == 0) {
                        /* interchange first with second atom for better
                         * compression of water molecules
                         */
                        tmp = thiscoord[0];
                        thiscoord[0] = prevcoord[0];
                        prevcoord[0] = tmp;
                        tmp = thiscoord[1];
                        thiscoord[1] = prevcoord[1];
                        prevcoord[1] = tmp;
                        tmp = thiscoord[2];
                        thiscoord[2] = prevcoord[2];
                        prevcoord[2] = tmp;

                        result.add(prevcoord[0] * inv_precision);
                        result.add(prevcoord[1] * inv_precision);
                        result.add(prevcoord[2] * inv_precision);
                    } else {
                        prevcoord[0] = thiscoord[0];
                        prevcoord[1] = thiscoord[1];
                        prevcoord[2] = thiscoord[2];
                    }
                    result.add(thiscoord[0] * inv_precision);
                    result.add(thiscoord[1] * inv_precision);
                    result.add(thiscoord[2] * inv_precision);
                }
            } else {
                result.add(thiscoord[0] * inv_precision);
                result.add(thiscoord[1] * inv_precision);
                result.add(thiscoord[2] * inv_precision);
            }
            smallidx += is_smaller;
            if (is_smaller < 0) {
                small = smaller;
                if (smallidx > FIRSTIDX) {
                    smaller = XTC_MAGICINTS[smallidx - 1] / 2;
                } else {
                    smaller = 0;
                }
            } else if (is_smaller > 0) {
                smaller = small;
                small = XTC_MAGICINTS[smallidx] / 2;
            }
            sizesmall[0] = sizesmall[1] = sizesmall[2] = XTC_MAGICINTS[smallidx];
        }

//            for (Float r : result) {
//                System.out.print(r + "|");
//            }
//            System.out.println();
        List<Vector3f> coordinates = new ArrayList<>();
        for (int a = 0; a < size3; a += 3) {
            coordinates.add(new Vector3f(result.get(a) * 10, result.get(a + 1) * 10, result.get(a + 2) * 10));
        }

        return coordinates;
    }

    private void receiveints(List<Integer> buf, int nints, int nbits, int[] sizes, int[] nums) {
        try {
            int[] bytes = new int[32];
            int i, j, nbytes, p, num;

            bytes[1] = bytes[2] = bytes[3] = 0;
            nbytes = 0;
            while (nbits > 8) {
                bytes[nbytes++] = receivebits(buf, 8);
                nbits -= 8;
            }
            if (nbits > 0) {
                bytes[nbytes++] = receivebits(buf, nbits);
            }
            for (i = nints - 1; i > 0; i--) {
                num = 0;
                for (j = nbytes - 1; j >= 0; j--) {
                    num = (num << 8) | bytes[j];
                    p = num / sizes[i];
                    bytes[j] = p;
                    num = num - p * sizes[i];
                }
                nums[i] = num;
            }
            nums[0] = bytes[0] | (bytes[1] << 8) | (bytes[2] << 16) | (bytes[3] << 24);

        } catch (Exception e) {
            throw e;
        }
    }

    private int receivebits(/*int[] buf*/List<Integer> buf, int nbits) {
        int cnt, num;
        int lastbits, lastbyte;

        //unsigned char * cbuf;
        int mask = (1 << nbits) - 1;

        //tady se proste posune v tom bufferu o 3 a pokracuje se
        //s hotovymi nactenymi hodnotami. To my nepotrebujeme, mame nactena data v compressedCoordsData
        //a z puvodniho buf pole pouzivame jen prvni tri ridici hodnoty
        int[] cbuf = compressedCoordsData;

        cnt = buf.get(0);
        lastbits = buf.get(1);
        lastbyte = buf.get(2);

        num = 0;
        while (nbits >= 8) {
            lastbyte = (lastbyte << 8) | cbuf[cnt++];
            num |= (lastbyte >> lastbits) << (nbits - 8);
            nbits -= 8;
        }
        if (nbits > 0) {
            if (lastbits < nbits) {
                lastbits += 8;
                lastbyte = (lastbyte << 8) | cbuf[cnt++];
            }
            lastbits -= nbits;
            num |= (lastbyte >> lastbits) & ((1 << nbits) - 1);
        }
        num &= mask;

        buf.set(0, cnt);
        buf.set(1, lastbits);
        buf.set(2, lastbyte);
        return num;
    }

    private int sizeofints(int intsCount, int[] ints) {
        long size;
        int bytesCount = 1;
        int bitsCount = 0;
        long bytes[] = new long[32];
        int byteCount;
        long tmp;

        bytes[0] = 1;

        for (int i = 0; i < intsCount; i++) {
            tmp = 0;
            for (byteCount = 0; byteCount < bytesCount; byteCount++) {
                tmp = bytes[byteCount] * ints[i] + tmp;
                bytes[byteCount] = tmp & 0xff;
                tmp >>= 8;
            }
            while (tmp != 0) {
                bytes[byteCount] = tmp & 0xff;
                byteCount++;
                tmp >>= 8;
            }
            bytesCount = byteCount;
        }
        size = 1;
        bytesCount--;

        while (bytes[bytesCount] >= size) {
            bitsCount++;
            size *= 2;
        }

        return bitsCount + bytesCount * 8;
    }

    private int sizeofint(int size) {
        long num = 1;
        int nbits = 0;

        while (size >= num && nbits < 32) {
            nbits++;
            num <<= 1;
        }

        return nbits;
    }
    
    @Override
    public void close() throws IOException {
        if (in != null) {
            in.close();
            in = null;
        }
    }
    
}
