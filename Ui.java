package de.aaron.auktion.client;

import net.minecraft.client.gui.DrawContext;

/** Gemeinsame Zeichenhilfen (Verlauf, Rahmen, Karten) fuer die Menues. */
final class Ui {
    static final int BORDER = 0xFFC9963A;
    static final int CARD = 0x90100810;
    static final int CARD_EDGE = 0x30F2C94C;
    static final int BG_TOP = 0xF0221238;
    static final int BG_BOTTOM = 0xF03A1218;

    private Ui() {
    }

    static int lerp(int a, int b, float t) {
        int r = 0;
        for (int sh = 0; sh <= 24; sh += 8) {
            int ca = (a >> sh) & 0xFF, cb = (b >> sh) & 0xFF;
            r |= (Math.round(ca + (cb - ca) * t) & 0xFF) << sh;
        }
        return r;
    }

    static void gradient(DrawContext c, int x1, int y1, int x2, int y2, int top, int bottom) {
        int h = y2 - y1;
        for (int i = 0; i < h; i++) {
            c.fill(x1, y1 + i, x2, y1 + i + 1, lerp(top, bottom, i / (float) Math.max(1, h - 1)));
        }
    }

    static void card(DrawContext c, int x1, int y1, int x2, int y2) {
        c.fill(x1 + 1, y1, x2 - 1, y2, CARD);
        c.fill(x1, y1 + 1, x1 + 1, y2 - 1, CARD);
        c.fill(x2 - 1, y1 + 1, x2, y2 - 1, CARD);
        c.fill(x1 + 1, y1, x2 - 1, y1 + 1, CARD_EDGE);
        c.fill(x1 + 1, y2 - 1, x2 - 1, y2, CARD_EDGE);
        c.fill(x1, y1 + 1, x1 + 1, y2 - 1, CARD_EDGE);
        c.fill(x2 - 1, y1 + 1, x2, y2 - 1, CARD_EDGE);
    }

    static void panel(DrawContext c, int px, int py, int pw, int ph) {
        gradient(c, px, py, px + pw, py + ph, BG_TOP, BG_BOTTOM);
        gradient(c, px + 1, py + 1, px + pw - 1, py + 46, 0x40F2C94C, 0x00F2C94C);
        java.util.Random rnd = new java.util.Random(42);
        for (int i = 0; i < 30; i++) {
            int sx = px + 4 + rnd.nextInt(Math.max(1, pw - 8));
            int sy = py + 4 + rnd.nextInt(Math.max(1, ph - 8));
            int col = rnd.nextInt(4) == 0 ? 0x60F2C94C : 0x30FFFFFF;
            c.fill(sx, sy, sx + 1, sy + 1, col);
        }
        c.fill(px, py, px + pw, py + 1, BORDER);
        c.fill(px, py + ph - 1, px + pw, py + ph, BORDER);
        c.fill(px, py, px + 1, py + ph, BORDER);
        c.fill(px + pw - 1, py, px + pw, py + ph, BORDER);
        int in = 2;
        c.fill(px + in, py + in, px + pw - in, py + in + 1, CARD_EDGE);
        c.fill(px + in, py + ph - in - 1, px + pw - in, py + ph - in, CARD_EDGE);
        c.fill(px + in, py + in, px + in + 1, py + ph - in, CARD_EDGE);
        c.fill(px + pw - in - 1, py + in, px + pw - in, py + ph - in, CARD_EDGE);
    }
}
