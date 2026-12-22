package dev.aqua.client.social.ui;

import java.util.Arrays;

/**
 * A small QR code: version 1 (21 x 21), error correction Q, alphanumeric, which holds the 15
 * characters of an Aqua code. Follows ISO/IEC 18004.
 */
public final class QrCode {
    public static final int SIZE = 21;
    private static final String CHARS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:";
    private static final int DATA = 13, CHECK = 13;

    private QrCode() {}

    /** Dark modules by row and column. */
    public static boolean[][] encode(String text) {
        if (text.length() > 16) {
            throw new IllegalArgumentException("Too long");
        }
        StringBuilder bits = new StringBuilder("0010");
        bits(bits, text.length(), 9);
        for (int i = 0; i < text.length(); i += 2) {
            if (i + 1 < text.length()) {
                bits(bits, at(text, i) * 45 + at(text, i + 1), 11);
            } else {
                bits(bits, at(text, i), 6);
            }
        }
        bits(bits, 0, Math.min(4, DATA * 8 - bits.length()));
        while (bits.length() % 8 != 0) {
            bits.append('0');
        }
        for (int pad = 0xEC; bits.length() < DATA * 8; pad ^= 0xEC ^ 0x11) {
            bits(bits, pad, 8);
        }
        int[] all = new int[DATA + CHECK];
        for (int i = 0; i < DATA; i++) {
            all[i] = Integer.parseInt(bits.substring(i * 8, i * 8 + 8), 2);
        }
        System.arraycopy(correction(Arrays.copyOf(all, DATA)), 0, all, DATA, CHECK);
        boolean[][] best = null;
        int least = Integer.MAX_VALUE;
        for (int mask = 0; mask < 8; mask++) {
            boolean[][] m = build(all, mask);
            int p = penalty(m);
            if (p < least) {
                least = p;
                best = m;
            }
        }
        return best;
    }

    private static int at(String s, int i) {
        int v = CHARS.indexOf(s.charAt(i));
        if (v < 0) {
            throw new IllegalArgumentException("Not a QR letter: " + s.charAt(i));
        }
        return v;
    }

    private static void bits(StringBuilder b, int v, int n) {
        for (int i = n - 1; i >= 0; i--) {
            b.append((v >> i & 1) == 1 ? '1' : '0');
        }
    }

    private static int times(int a, int b) {
        int r = 0;
        for (int i = 7; i >= 0; i--) {
            r = r << 1 ^ (r >>> 7) * 0x11D;
            r ^= (b >>> i & 1) * a;
        }
        return r;
    }

    private static int[] correction(int[] data) {
        int[] gen = new int[CHECK];
        gen[CHECK - 1] = 1;
        int root = 1;
        for (int i = 0; i < CHECK; i++) {
            for (int j = 0; j < CHECK; j++) {
                gen[j] = times(gen[j], root) ^ (j + 1 < CHECK ? gen[j + 1] : 0);
            }
            root = times(root, 2);
        }
        int[] rem = new int[CHECK];
        for (int d : data) {
            int f = d ^ rem[0];
            System.arraycopy(rem, 1, rem, 0, CHECK - 1);
            rem[CHECK - 1] = 0;
            for (int i = 0; i < CHECK; i++) {
                rem[i] ^= times(gen[i], f);
            }
        }
        return rem;
    }

    private static boolean[][] build(int[] words, int mask) {
        boolean[][] m = new boolean[SIZE][SIZE];
        boolean[][] fixed = new boolean[SIZE][SIZE];
        for (int[] c : new int[][]{{3, 3}, {3, SIZE - 4}, {SIZE - 4, 3}}) {
            for (int r = -4; r <= 4; r++) {
                for (int q = -4; q <= 4; q++) {
                    int y = c[0] + r, x = c[1] + q;
                    if (y >= 0 && x >= 0 && y < SIZE && x < SIZE) {
                        int d = Math.max(Math.abs(r), Math.abs(q));
                        m[y][x] = d != 2 && d != 4;
                        fixed[y][x] = true;
                    }
                }
            }
        }
        for (int i = 8; i < SIZE - 8; i++) {
            m[6][i] = m[i][6] = i % 2 == 0;
            fixed[6][i] = fixed[i][6] = true;
        }
        // Format: level Q (3) and the mask, protected by a BCH code.
        int f = 3 << 3 | mask;
        int rem = f;
        for (int i = 0; i < 10; i++) {
            rem = rem << 1 ^ (rem >>> 9) * 0x537;
        }
        int format = (f << 10 | rem) ^ 0x5412;
        for (int i = 0; i < 15; i++) {
            boolean on = (format >> i & 1) == 1;
            int[] a = i < 6 ? new int[]{i, 8} : i == 6 ? new int[]{7, 8} : i == 7 ? new int[]{8, 8} : i == 8 ? new int[]{8, 7} : new int[]{8, 14 - i};
            int[] b = i < 8 ? new int[]{8, SIZE - 1 - i} : new int[]{SIZE - 15 + i, 8};
            m[a[0]][a[1]] = m[b[0]][b[1]] = on;
            fixed[a[0]][a[1]] = fixed[b[0]][b[1]] = true;
        }
        m[SIZE - 8][8] = true;
        fixed[SIZE - 8][8] = true;
        int bit = 0;
        for (int right = SIZE - 1; right >= 1; right -= 2) {
            if (right == 6) {
                right = 5;
            }
            for (int v = 0; v < SIZE; v++) {
                for (int j = 0; j < 2; j++) {
                    int x = right - j;
                    int y = (right + 1 & 2) == 0 ? SIZE - 1 - v : v;
                    if (!fixed[y][x]) {
                        boolean on = bit < words.length * 8 && (words[bit >> 3] >> (7 - (bit & 7)) & 1) == 1;
                        bit++;
                        m[y][x] = on ^ masked(mask, x, y);
                    }
                }
            }
        }
        return m;
    }

    private static boolean masked(int mask, int x, int y) {
        return switch (mask) {
            case 0 -> (x + y) % 2 == 0;
            case 1 -> y % 2 == 0;
            case 2 -> x % 3 == 0;
            case 3 -> (x + y) % 3 == 0;
            case 4 -> (x / 3 + y / 2) % 2 == 0;
            case 5 -> x * y % 2 + x * y % 3 == 0;
            case 6 -> (x * y % 2 + x * y % 3) % 2 == 0;
            default -> ((x + y) % 2 + x * y % 3) % 2 == 0;
        };
    }

    private static int penalty(boolean[][] m) {
        int p = 0, dark = 0;
        for (int i = 0; i < SIZE; i++) {
            for (int way = 0; way < 2; way++) {
                int run = 1;
                for (int j = 0; j < SIZE; j++) {
                    boolean v = way == 0 ? m[i][j] : m[j][i];
                    if (way == 0 && v) {
                        dark++;
                    }
                    boolean same = j > 0 && v == (way == 0 ? m[i][j - 1] : m[j - 1][i]);
                    run = same ? run + 1 : 1;
                    p += run == 5 ? 3 : run > 5 ? 1 : 0;
                }
            }
        }
        for (int y = 0; y + 1 < SIZE; y++) {
            for (int x = 0; x + 1 < SIZE; x++) {
                if (m[y][x] == m[y][x + 1] && m[y][x] == m[y + 1][x] && m[y][x] == m[y + 1][x + 1]) {
                    p += 3;
                }
            }
        }
        return p + Math.abs(dark * 20 - SIZE * SIZE * 10) / (SIZE * SIZE) * 10;
    }
}
