package com.funwindo.service;

import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java ISO/IEC 18004 QR Code generator (Versions 1-10, Byte Mode, EC Level M).
 * Produces crisp SVG and PNG outputs with zero external runtime dependencies.
 */
@Service
public class QrCodeService {

    // Total data codewords and EC codewords per block for EC Level M, Versions 1..10
    private static final int[] TOTAL_CODEWORDS = {0, 26, 44, 70, 100, 134, 172, 196, 242, 292, 346};
    private static final int[] EC_CODEWORDS_PER_BLOCK = {0, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26};
    private static final int[] NUM_EC_BLOCKS = {0, 1, 1, 1, 2, 2, 4, 4, 4, 5, 5};

    private static final int[][] ALIGNMENT_POSITIONS = {
            {},
            {},
            {6, 18},
            {6, 22},
            {6, 26},
            {6, 30},
            {6, 34},
            {6, 22, 38},
            {6, 24, 42},
            {6, 26, 46},
            {6, 28, 50}
    };

    public boolean[][] encodeMatrix(String text) {
        byte[] data = text.getBytes(StandardCharsets.UTF_8);
        int version = selectVersion(data.length);
        int size = version * 4 + 17;

        int totalCodewords = TOTAL_CODEWORDS[version];
        int numBlocks = NUM_EC_BLOCKS[version];
        int ecPerBlock = EC_CODEWORDS_PER_BLOCK[version];
        int dataCodewordsCount = totalCodewords - numBlocks * ecPerBlock;

        // Build bit stream: 4-bit mode (0100 = Byte), 8-bit length (for V1-9; V10 also uses 8-bit in byte mode), data, terminator, padding
        int charCountBits = version <= 9 ? 8 : 16;
        BitBuffer bb = new BitBuffer();
        bb.appendBits(0b0100, 4);
        bb.appendBits(data.length, charCountBits);
        for (byte b : data) {
            bb.appendBits(b & 0xFF, 8);
        }
        int capacityBits = dataCodewordsCount * 8;
        int terminatorLen = Math.min(4, capacityBits - bb.bitLength);
        bb.appendBits(0, terminatorLen);
        while (bb.bitLength % 8 != 0) {
            bb.appendBits(0, 1);
        }
        boolean padToggle = true;
        while (bb.bitLength < capacityBits) {
            bb.appendBits(padToggle ? 0xEC : 0x11, 8);
            padToggle = !padToggle;
        }
        byte[] rawData = bb.toByteArray();

        // Split into blocks & compute Reed-Solomon EC
        int shortBlockDataLen = dataCodewordsCount / numBlocks;
        int numShortBlocks = numBlocks - (dataCodewordsCount % numBlocks);
        byte[][] dataBlocks = new byte[numBlocks][];
        byte[][] ecBlocks = new byte[numBlocks][];
        int offset = 0;
        byte[] rsDivisor = reedSolomonComputeDivisor(ecPerBlock);
        for (int i = 0; i < numBlocks; i++) {
            int len = shortBlockDataLen + (i >= numShortBlocks ? 1 : 0);
            dataBlocks[i] = new byte[len];
            System.arraycopy(rawData, offset, dataBlocks[i], 0, len);
            offset += len;
            ecBlocks[i] = reedSolomonComputeRemainder(dataBlocks[i], rsDivisor);
        }

        // Interleave data and EC codewords
        byte[] finalCodewords = new byte[totalCodewords];
        int idx = 0;
        int maxDataLen = shortBlockDataLen + (numShortBlocks < numBlocks ? 1 : 0);
        for (int col = 0; col < maxDataLen; col++) {
            for (int b = 0; b < numBlocks; b++) {
                if (col < dataBlocks[b].length) {
                    finalCodewords[idx++] = dataBlocks[b][col];
                }
            }
        }
        for (int col = 0; col < ecPerBlock; col++) {
            for (int b = 0; b < numBlocks; b++) {
                finalCodewords[idx++] = ecBlocks[b][col];
            }
        }

        boolean[][] modules = new boolean[size][size];
        boolean[][] isFunction = new boolean[size][size];

        drawFunctionPatterns(modules, isFunction, version, size);
        drawCodewords(modules, isFunction, finalCodewords, size);

        // Choose best mask (0..7)
        int bestMask = 0;
        int bestPenalty = Integer.MAX_VALUE;
        for (int mask = 0; mask < 8; mask++) {
            applyMask(modules, isFunction, mask, size);
            drawFormatBits(modules, isFunction, mask, size);
            int penalty = computePenalty(modules, size);
            if (penalty < bestPenalty) {
                bestPenalty = penalty;
                bestMask = mask;
            }
            applyMask(modules, isFunction, mask, size); // un-mask
        }
        applyMask(modules, isFunction, bestMask, size);
        drawFormatBits(modules, isFunction, bestMask, size);
        return modules;
    }

    public String toSvg(String payload, int pixelSize) {
        boolean[][] matrix = encodeMatrix(payload);
        int n = matrix.length;
        int quiet = 4;
        int total = n + quiet * 2;
        StringBuilder sb = new StringBuilder();
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ")
          .append(total).append(" ").append(total)
          .append("\" width=\"").append(pixelSize).append("\" height=\"").append(pixelSize)
          .append("\" shape-rendering=\"crispEdges\">");
        sb.append("<rect width=\"100%\" height=\"100%\" fill=\"#ffffff\"/>");
        sb.append("<path d=\"");
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (matrix[y][x]) {
                    sb.append("M").append(x + quiet).append(",").append(y + quiet).append("h1v1h-1z");
                }
            }
        }
        sb.append("\" fill=\"#0f172a\"/>");
        sb.append("</svg>");
        return sb.toString();
    }

    public byte[] toPngBytes(String payload, int imageSize) {
        boolean[][] matrix = encodeMatrix(payload);
        int n = matrix.length;
        int quiet = 4;
        int total = n + quiet * 2;
        int scale = Math.max(4, imageSize / total);
        int dim = total * scale;

        BufferedImage img = new BufferedImage(dim, dim, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, dim, dim);
        g.setColor(new Color(15, 23, 42));
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (matrix[y][x]) {
                    g.fillRect((x + quiet) * scale, (y + quiet) * scale, scale, scale);
                }
            }
        }
        g.dispose();

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(img, "png", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate QR PNG", e);
        }
    }

    private int selectVersion(int byteLen) {
        for (int v = 1; v <= 10; v++) {
            int dataCodewords = TOTAL_CODEWORDS[v] - NUM_EC_BLOCKS[v] * EC_CODEWORDS_PER_BLOCK[v];
            int headerBits = 4 + (v <= 9 ? 8 : 16);
            int availableBytes = (dataCodewords * 8 - headerBits) / 8;
            if (byteLen <= availableBytes) {
                return v;
            }
        }
        throw new IllegalArgumentException("QR payload exceeds supported length: " + byteLen);
    }

    private void drawFunctionPatterns(boolean[][] modules, boolean[][] isFunction, int version, int size) {
        for (int i = 0; i < size; i++) {
            setFunction(modules, isFunction, 6, i, i % 2 == 0);
            setFunction(modules, isFunction, i, 6, i % 2 == 0);
        }
        drawFinderPattern(modules, isFunction, 3, 3, size);
        drawFinderPattern(modules, isFunction, size - 4, 3, size);
        drawFinderPattern(modules, isFunction, 3, size - 4, size);

        int[] alignPos = ALIGNMENT_POSITIONS[version];
        for (int i = 0; i < alignPos.length; i++) {
            for (int j = 0; j < alignPos.length; j++) {
                if ((i == 0 && j == 0) || (i == 0 && j == alignPos.length - 1) || (i == alignPos.length - 1 && j == 0)) {
                    continue;
                }
                drawAlignmentPattern(modules, isFunction, alignPos[i], alignPos[j]);
            }
        }

        // Reserve format bits & dark module
        for (int i = 0; i <= 8; i++) {
            if (i != 6) {
                setFunction(modules, isFunction, 8, i, false);
                setFunction(modules, isFunction, i, 8, false);
            }
        }
        for (int i = size - 8; i < size; i++) {
            setFunction(modules, isFunction, 8, i, false);
            setFunction(modules, isFunction, i, 8, false);
        }
        setFunction(modules, isFunction, 8, size - 8, true);

        if (version >= 7) {
            int rem = version;
            for (int i = 0; i < 12; i++) {
                rem = (rem << 1) ^ ((rem >>> 11) * 0x1F25);
            }
            int bits = (version << 12) | rem;
            for (int i = 0; i < 18; i++) {
                boolean bit = ((bits >>> i) & 1) != 0;
                int a = size - 11 + i % 3;
                int b = i / 3;
                setFunction(modules, isFunction, b, a, bit);
                setFunction(modules, isFunction, a, b, bit);
            }
        }
    }

    private void drawFinderPattern(boolean[][] modules, boolean[][] isFunction, int cx, int cy, int size) {
        for (int dy = -4; dy <= 4; dy++) {
            for (int dx = -4; dx <= 4; dx++) {
                int x = cx + dx;
                int y = cy + dy;
                if (x >= 0 && x < size && y >= 0 && y < size) {
                    int dist = Math.max(Math.abs(dx), Math.abs(dy));
                    setFunction(modules, isFunction, x, y, dist != 2 && dist != 4);
                }
            }
        }
    }

    private void drawAlignmentPattern(boolean[][] modules, boolean[][] isFunction, int cx, int cy) {
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                setFunction(modules, isFunction, cx + dx, cy + dy, Math.max(Math.abs(dx), Math.abs(dy)) != 1);
            }
        }
    }

    private void setFunction(boolean[][] modules, boolean[][] isFunction, int x, int y, boolean dark) {
        modules[y][x] = dark;
        isFunction[y][x] = true;
    }

    private void drawCodewords(boolean[][] modules, boolean[][] isFunction, byte[] data, int size) {
        int bitIdx = 0;
        for (int right = size - 1; right >= 1; right -= 2) {
            if (right == 6) right = 5;
            for (int vert = 0; vert < size; vert++) {
                for (int j = 0; j < 2; j++) {
                    int x = right - j;
                    boolean upward = ((right + 1) & 2) == 0;
                    int y = upward ? size - 1 - vert : vert;
                    if (!isFunction[y][x] && bitIdx < data.length * 8) {
                        modules[y][x] = ((data[bitIdx >>> 3] >>> (7 - (bitIdx & 7))) & 1) != 0;
                        bitIdx++;
                    }
                }
            }
        }
    }

    private void applyMask(boolean[][] modules, boolean[][] isFunction, int mask, int size) {
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (isFunction[y][x]) continue;
                boolean invert = switch (mask) {
                    case 0 -> (x + y) % 2 == 0;
                    case 1 -> y % 2 == 0;
                    case 2 -> x % 3 == 0;
                    case 3 -> (x + y) % 3 == 0;
                    case 4 -> (x / 3 + y / 2) % 2 == 0;
                    case 5 -> (x * y) % 2 + (x * y) % 3 == 0;
                    case 6 -> ((x * y) % 2 + (x * y) % 3) % 2 == 0;
                    case 7 -> ((x + y) % 2 + (x * y) % 3) % 2 == 0;
                    default -> false;
                };
                if (invert) {
                    modules[y][x] = !modules[y][x];
                }
            }
        }
    }

    private void drawFormatBits(boolean[][] modules, boolean[][] isFunction, int mask, int size) {
        // EC Level M = 00
        int data = (0b00 << 3) | mask;
        int rem = data;
        for (int i = 0; i < 10; i++) {
            rem = (rem << 1) ^ ((rem >>> 9) * 0x537);
        }
        int bits = ((data << 10) | rem) ^ 0x5412;

        for (int i = 0; i <= 5; i++) setFunction(modules, isFunction, 8, i, ((bits >>> i) & 1) != 0);
        setFunction(modules, isFunction, 8, 7, ((bits >>> 6) & 1) != 0);
        setFunction(modules, isFunction, 8, 8, ((bits >>> 7) & 1) != 0);
        setFunction(modules, isFunction, 7, 8, ((bits >>> 8) & 1) != 0);
        for (int i = 9; i < 15; i++) setFunction(modules, isFunction, 14 - i, 8, ((bits >>> i) & 1) != 0);

        for (int i = 0; i < 8; i++) setFunction(modules, isFunction, size - 1 - i, 8, ((bits >>> i) & 1) != 0);
        for (int i = 8; i < 15; i++) setFunction(modules, isFunction, 8, size - 15 + i, ((bits >>> i) & 1) != 0);
    }

    private int computePenalty(boolean[][] m, int size) {
        int penalty = 0;
        for (int y = 0; y < size; y++) {
            int runLen = 1;
            for (int x = 1; x < size; x++) {
                if (m[y][x] == m[y][x - 1]) {
                    runLen++;
                    if (runLen == 5) penalty += 3;
                    else if (runLen > 5) penalty += 1;
                } else {
                    runLen = 1;
                }
            }
        }
        for (int x = 0; x < size; x++) {
            int runLen = 1;
            for (int y = 1; y < size; y++) {
                if (m[y][x] == m[y - 1][x]) {
                    runLen++;
                    if (runLen == 5) penalty += 3;
                    else if (runLen > 5) penalty += 1;
                } else {
                    runLen = 1;
                }
            }
        }
        for (int y = 0; y < size - 1; y++) {
            for (int x = 0; x < size - 1; x++) {
                boolean c = m[y][x];
                if (c == m[y][x + 1] && c == m[y + 1][x] && c == m[y + 1][x + 1]) {
                    penalty += 3;
                }
            }
        }
        return penalty;
    }

    private byte[] reedSolomonComputeDivisor(int degree) {
        byte[] result = new byte[degree];
        result[degree - 1] = 1;
        int root = 1;
        for (int i = 0; i < degree; i++) {
            for (int j = 0; j < result.length; j++) {
                result[j] = (byte) reedSolomonMultiply(result[j] & 0xFF, root);
                if (j + 1 < result.length) {
                    result[j] ^= result[j + 1];
                }
            }
            root = reedSolomonMultiply(root, 0x02);
        }
        return result;
    }

    private byte[] reedSolomonComputeRemainder(byte[] data, byte[] divisor) {
        byte[] result = new byte[divisor.length];
        for (byte b : data) {
            int factor = (b ^ result[0]) & 0xFF;
            System.arraycopy(result, 1, result, 0, result.length - 1);
            result[result.length - 1] = 0;
            for (int i = 0; i < result.length; i++) {
                result[i] ^= (byte) reedSolomonMultiply(divisor[i] & 0xFF, factor);
            }
        }
        return result;
    }

    private int reedSolomonMultiply(int x, int y) {
        int z = 0;
        for (int i = 7; i >= 0; i--) {
            z = (z << 1) ^ ((z >>> 7) * 0x11D);
            z ^= ((y >>> i) & 1) * x;
        }
        return z;
    }

    private static final class BitBuffer {
        private final List<Byte> bytes = new ArrayList<>();
        private int bitLength = 0;

        void appendBits(int val, int len) {
            for (int i = len - 1; i >= 0; i--) {
                if (bitLength % 8 == 0) bytes.add((byte) 0);
                int idx = bitLength / 8;
                int bit = (val >>> i) & 1;
                bytes.set(idx, (byte) (bytes.get(idx) | (bit << (7 - (bitLength % 8)))));
                bitLength++;
            }
        }

        byte[] toByteArray() {
            byte[] out = new byte[bytes.size()];
            for (int i = 0; i < bytes.size(); i++) out[i] = bytes.get(i);
            return out;
        }
    }
}
