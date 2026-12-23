package com.gotremi.core.pdf.util;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Generador autónomo de códigos QR (ISO/IEC 18004, modo Byte, ECC Level L, Versiones 1..9)
 * que produce SVG inline compatible con OpenHTMLtoPDF / BatikSVGDrawer sin dependencias externas.
 */
public final class QrCodeSvgGenerator {

    private static final int[] ECC_PER_BLOCK_L = {0, 7, 10, 15, 20, 26, 18, 20, 24, 30};
    private static final int[] NUM_BLOCKS_L = {0, 1, 1, 1, 1, 1, 2, 2, 2, 2};
    private static final int[] DATA_CODEWORDS_L = {0, 19, 34, 55, 80, 108, 136, 156, 194, 232};
    private static final int[][] ALIGNMENT_CENTERS = {
            {},
            {},
            {6, 18},
            {6, 22},
            {6, 26},
            {6, 30},
            {6, 34},
            {6, 22, 38},
            {6, 24, 42},
            {6, 26, 46}
    };

    private QrCodeSvgGenerator() {
    }

    /**
     * Genera un elemento SVG inline para el contenido indicado.
     */
    public static String generateSvg(String content, int pixelSize) {
        if (content == null || content.isBlank()) {
            return "";
        }
        byte[] rawBytes = content.getBytes(StandardCharsets.UTF_8);
        int version = selectVersion(rawBytes.length);
        int size = version * 4 + 17;

        byte[] dataCodewords = encodeDataBytes(rawBytes, DATA_CODEWORDS_L[version]);
        byte[] interleaved = interleaveWithEcc(dataCodewords, NUM_BLOCKS_L[version], ECC_PER_BLOCK_L[version]);

        boolean[][] modules = new boolean[size][size];
        boolean[][] isFunction = new boolean[size][size];

        drawFunctionPatterns(modules, isFunction, version, size);
        drawCodewords(modules, isFunction, interleaved, size);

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
            applyMask(modules, isFunction, mask, size);
        }

        applyMask(modules, isFunction, bestMask, size);
        drawFormatBits(modules, isFunction, bestMask, size);

        int border = 2;
        int viewSize = size + border * 2;
        StringBuilder path = new StringBuilder();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (modules[y][x]) {
                    path.append('M').append(x + border).append(',').append(y + border)
                            .append("h1v1h-1z");
                }
            }
        }

        return "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"" + pixelSize + "\" height=\"" + pixelSize
                + "\" viewBox=\"0 0 " + viewSize + " " + viewSize + "\" shape-rendering=\"crispEdges\">"
                + "<rect width=\"100%\" height=\"100%\" fill=\"#ffffff\"/>"
                + "<path d=\"" + path + "\" fill=\"#133842\"/>"
                + "</svg>";
    }

    private static int selectVersion(int byteLen) {
        for (int v = 1; v <= 9; v++) {
            int dataBits = 4 + 8 + byteLen * 8;
            if (dataBits <= DATA_CODEWORDS_L[v] * 8) {
                return v;
            }
        }
        throw new IllegalArgumentException("Contenido QR excede la capacidad máxima (230 bytes): " + byteLen);
    }

    private static byte[] encodeDataBytes(byte[] rawBytes, int totalDataBytes) {
        List<Integer> bits = new ArrayList<>(totalDataBytes * 8);
        appendBits(0b0100, 4, bits);
        appendBits(rawBytes.length, 8, bits);
        for (byte b : rawBytes) {
            appendBits(b & 0xFF, 8, bits);
        }
        int capacityBits = totalDataBytes * 8;
        int terminatorLen = Math.min(4, capacityBits - bits.size());
        appendBits(0, terminatorLen, bits);
        while (bits.size() % 8 != 0) {
            bits.add(0);
        }

        byte[] out = new byte[totalDataBytes];
        int byteCount = bits.size() / 8;
        for (int i = 0; i < byteCount; i++) {
            int val = 0;
            for (int b = 0; b < 8; b++) {
                val = (val << 1) | bits.get(i * 8 + b);
            }
            out[i] = (byte) val;
        }
        for (int i = byteCount; i < totalDataBytes; i++) {
            out[i] = (byte) (((i - byteCount) % 2 == 0) ? 0xEC : 0x11);
        }
        return out;
    }

    private static void appendBits(int val, int len, List<Integer> bits) {
        for (int i = len - 1; i >= 0; i--) {
            bits.add((val >>> i) & 1);
        }
    }

    private static byte[] interleaveWithEcc(byte[] data, int numBlocks, int eccLen) {
        int blockDataLen = data.length / numBlocks;
        byte[][] dataBlocks = new byte[numBlocks][blockDataLen];
        byte[][] eccBlocks = new byte[numBlocks][eccLen];
        int[] rsDiv = reedSolomonComputeDivisor(eccLen);

        for (int b = 0; b < numBlocks; b++) {
            System.arraycopy(data, b * blockDataLen, dataBlocks[b], 0, blockDataLen);
            eccBlocks[b] = reedSolomonComputeRemainder(dataBlocks[b], rsDiv);
        }

        byte[] result = new byte[data.length + numBlocks * eccLen];
        int idx = 0;
        for (int i = 0; i < blockDataLen; i++) {
            for (int b = 0; b < numBlocks; b++) {
                result[idx++] = dataBlocks[b][i];
            }
        }
        for (int i = 0; i < eccLen; i++) {
            for (int b = 0; b < numBlocks; b++) {
                result[idx++] = eccBlocks[b][i];
            }
        }
        return result;
    }

    private static int[] reedSolomonComputeDivisor(int degree) {
        int[] result = new int[degree];
        result[degree - 1] = 1;
        int root = 1;
        for (int i = 0; i < degree; i++) {
            for (int j = 0; j < degree; j++) {
                result[j] = reedSolomonMultiply(result[j], root);
                if (j + 1 < degree) {
                    result[j] ^= result[j + 1];
                }
            }
            root = reedSolomonMultiply(root, 0x02);
        }
        return result;
    }

    private static byte[] reedSolomonComputeRemainder(byte[] data, int[] divisor) {
        byte[] result = new byte[divisor.length];
        for (byte b : data) {
            int factor = (b ^ result[0]) & 0xFF;
            System.arraycopy(result, 1, result, 0, result.length - 1);
            result[result.length - 1] = 0;
            for (int i = 0; i < divisor.length; i++) {
                result[i] ^= (byte) reedSolomonMultiply(divisor[i], factor);
            }
        }
        return result;
    }

    private static int reedSolomonMultiply(int x, int y) {
        int z = 0;
        for (int i = 7; i >= 0; i--) {
            z = (z << 1) ^ ((z >>> 7) * 0x11D);
            z ^= ((y >>> i) & 1) * x;
        }
        return z;
    }

    private static void drawFunctionPatterns(boolean[][] modules, boolean[][] isFunc, int version, int size) {
        for (int i = 0; i < size; i++) {
            setFunctionModule(modules, isFunc, 6, i, i % 2 == 0);
            setFunctionModule(modules, isFunc, i, 6, i % 2 == 0);
        }

        drawFinderPattern(modules, isFunc, 3, 3, size);
        drawFinderPattern(modules, isFunc, size - 4, 3, size);
        drawFinderPattern(modules, isFunc, 3, size - 4, size);

        int[] align = ALIGNMENT_CENTERS[version];
        for (int i = 0; i < align.length; i++) {
            for (int j = 0; j < align.length; j++) {
                if ((i == 0 && j == 0) || (i == 0 && j == align.length - 1) || (i == align.length - 1 && j == 0)) {
                    continue;
                }
                drawAlignmentPattern(modules, isFunc, align[i], align[j]);
            }
        }

        drawFormatBits(modules, isFunc, 0, size);
        drawVersionBits(modules, isFunc, version, size);
    }

    private static void drawFinderPattern(boolean[][] modules, boolean[][] isFunc, int cx, int cy, int size) {
        for (int dy = -4; dy <= 4; dy++) {
            for (int dx = -4; dx <= 4; dx++) {
                int x = cx + dx;
                int y = cy + dy;
                if (x >= 0 && x < size && y >= 0 && y < size) {
                    int dist = Math.max(Math.abs(dx), Math.abs(dy));
                    setFunctionModule(modules, isFunc, x, y, dist != 2 && dist != 4);
                }
            }
        }
    }

    private static void drawAlignmentPattern(boolean[][] modules, boolean[][] isFunc, int cx, int cy) {
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                setFunctionModule(modules, isFunc, cx + dx, cy + dy, Math.max(Math.abs(dx), Math.abs(dy)) != 1);
            }
        }
    }

    private static void drawFormatBits(boolean[][] modules, boolean[][] isFunc, int mask, int size) {
        // ECC Level L = 01
        int data = (0b01 << 3) | mask;
        int rem = data;
        for (int i = 0; i < 10; i++) {
            rem = (rem << 1) ^ ((rem >>> 9) * 0x537);
        }
        int bits = ((data << 10) | rem) ^ 0x5412;

        for (int i = 0; i <= 5; i++) {
            setFunctionModule(modules, isFunc, 8, i, ((bits >>> i) & 1) != 0);
        }
        setFunctionModule(modules, isFunc, 8, 7, ((bits >>> 6) & 1) != 0);
        setFunctionModule(modules, isFunc, 8, 8, ((bits >>> 7) & 1) != 0);
        setFunctionModule(modules, isFunc, 7, 8, ((bits >>> 8) & 1) != 0);
        for (int i = 9; i < 15; i++) {
            setFunctionModule(modules, isFunc, 14 - i, 8, ((bits >>> i) & 1) != 0);
        }

        for (int i = 0; i < 8; i++) {
            setFunctionModule(modules, isFunc, size - 1 - i, 8, ((bits >>> i) & 1) != 0);
        }
        for (int i = 8; i < 15; i++) {
            setFunctionModule(modules, isFunc, 8, size - 15 + i, ((bits >>> i) & 1) != 0);
        }
        setFunctionModule(modules, isFunc, 8, size - 8, true);
    }

    private static void drawVersionBits(boolean[][] modules, boolean[][] isFunc, int version, int size) {
        if (version < 7) {
            return;
        }
        int rem = version;
        for (int i = 0; i < 12; i++) {
            rem = (rem << 1) ^ ((rem >>> 11) * 0x1F25);
        }
        int bits = (version << 12) | rem;
        for (int i = 0; i < 18; i++) {
            boolean bit = ((bits >>> i) & 1) != 0;
            int a = size - 11 + i % 3;
            int b = i / 3;
            setFunctionModule(modules, isFunc, a, b, bit);
            setFunctionModule(modules, isFunc, b, a, bit);
        }
    }

    private static void setFunctionModule(boolean[][] modules, boolean[][] isFunc, int x, int y, boolean dark) {
        modules[y][x] = dark;
        isFunc[y][x] = true;
    }

    private static void drawCodewords(boolean[][] modules, boolean[][] isFunc, byte[] data, int size) {
        int i = 0;
        int totalBits = data.length * 8;
        for (int right = size - 1; right >= 1; right -= 2) {
            if (right == 6) {
                right = 5;
            }
            for (int vert = 0; vert < size; vert++) {
                for (int j = 0; j < 2; j++) {
                    int x = right - j;
                    boolean upward = ((right + 1) & 2) == 0;
                    int y = upward ? size - 1 - vert : vert;
                    if (!isFunc[y][x] && i < totalBits) {
                        modules[y][x] = (((data[i >>> 3] & 0xFF) >>> (7 - (i & 7))) & 1) != 0;
                        i++;
                    }
                }
            }
        }
    }

    private static void applyMask(boolean[][] modules, boolean[][] isFunc, int mask, int size) {
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (!isFunc[y][x] && shouldInvert(mask, x, y)) {
                    modules[y][x] = !modules[y][x];
                }
            }
        }
    }

    private static boolean shouldInvert(int mask, int x, int y) {
        return switch (mask) {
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
    }

    private static int computePenalty(boolean[][] modules, int size) {
        int penalty = 0;
        for (int y = 0; y < size; y++) {
            int runLen = 1;
            for (int x = 1; x < size; x++) {
                if (modules[y][x] == modules[y][x - 1]) {
                    runLen++;
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5);
                    runLen = 1;
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5);
        }
        for (int x = 0; x < size; x++) {
            int runLen = 1;
            for (int y = 1; y < size; y++) {
                if (modules[y][x] == modules[y - 1][x]) {
                    runLen++;
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5);
                    runLen = 1;
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5);
        }
        for (int y = 0; y < size - 1; y++) {
            for (int x = 0; x < size - 1; x++) {
                boolean c = modules[y][x];
                if (c == modules[y][x + 1] && c == modules[y + 1][x] && c == modules[y + 1][x + 1]) {
                    penalty += 3;
                }
            }
        }
        int darkCount = 0;
        for (boolean[] row : modules) {
            for (boolean b : row) {
                if (b) darkCount++;
            }
        }
        int total = size * size;
        int k = Math.abs(darkCount * 20 - total * 10) / total;
        penalty += k * 10;
        return penalty;
    }
}
