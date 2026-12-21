package de.aaron.auktion.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

public class AuctionScreen extends Screen {
    private static final int BG_TOP = 0xF0221238;
    private static final int BG_BOTTOM = 0xF03A1218;
    private static final int BORDER = 0xFFC9963A;
    private static final int CARD = 0x90100810;
    private static final int CARD_EDGE = 0x30F2C94C;
    private static final int YELLOW = 0xFFF2C94C;
    private static final int GREEN = 0xFF7BEFC8;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFAAAAAA;
    private static final int RED = 0xFFE05060;
    private static final int[] EXTENSIONS = {5, 10, 15, 30};

    private int px, py, pw, ph;
    private TextFieldWidget bidField, minField, secField, extField;
    private AuctionState.Phase shownPhase;
    private String error = "";

    public AuctionScreen() {
        super(Text.literal("Aarons Auktions"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    // ---------------- Aufbau ----------------

    @Override
    protected void init() {
        pw = Math.min(width - 20, 420);
        ph = Math.min(height - 20, 250);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        shownPhase = AuctionState.phase;

        // Einnahmen ein-/ausblenden
        addDrawableChild(ButtonWidget.builder(
                Text.literal(AuctionState.earningsHidden ? "Zeigen" : "Hide"),
                b -> {
                    AuctionState.earningsHidden = !AuctionState.earningsHidden;
                    clearAndInit();
                }).dimensions(px + 82, py + 22, 40, 14).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Schließen"), b -> close())
                .dimensions(px + pw - 78, py + ph - 26, 70, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Menü"), b -> client.setScreen(new HubScreen()))
                .dimensions(px + pw - 156, py + ph - 26, 70, 18).build());

        // Schnellschalter Auto-Werbung (ohne Text oeffnet er das Adblocker-Menue zum Eintippen)
        Text autoState = AutoAd.isEnabled() ? Text.literal("AN").formatted(Formatting.GREEN)
                : Text.literal("AUS").formatted(Formatting.RED);
        addDrawableChild(ButtonWidget.builder(Text.literal("Auto-Werbung: ").append(autoState), b -> {
            if (!AutoAd.hasText() && !AutoAd.isEnabled()) {
                client.setScreen(new AdblockScreen());
            } else {
                AutoAd.toggle();
                clearAndInit();
            }
        }).dimensions(px + pw - 262, py + ph - 26, 104, 18).build());

        if (AuctionState.phase == AuctionState.Phase.SETUP) initSetup();
        else initRunning();

        for (var e : children()) {
            if (e instanceof ButtonWidget bw) bw.setAlpha(0.7f);
        }
    }

    private void initSetup() {
        int rx = px + pw - 16;
        int y = py + 52;

        addDrawableChild(ButtonWidget.builder(
                Text.literal(AuctionState.draftItem.isEmpty() ? "Item wählen" : "Item ändern"),
                b -> client.setScreen(new ItemPickerScreen(this)))
                .dimensions(rx - 140, y, 140, 18).build());

        y += 24;
        minField = new TextFieldWidget(textRenderer, rx - 150, y, 36, 18, Text.literal("Min"));
        minField.setTextPredicate(s -> s.matches("\\d{0,4}"));
        minField.setText(String.valueOf(AuctionState.draftMinutes));
        minField.setChangedListener(s -> AuctionState.draftMinutes = parseInt(s));
        addDrawableChild(minField);
        secField = new TextFieldWidget(textRenderer, rx - 78, y, 36, 18, Text.literal("Sek"));
        secField.setTextPredicate(s -> s.matches("\\d{0,2}"));
        secField.setText(String.valueOf(AuctionState.draftSeconds));
        secField.setChangedListener(s -> AuctionState.draftSeconds = Math.min(59, parseInt(s)));
        addDrawableChild(secField);

        y += 24;
        String[] labels = {"1 Min", "5 Min", "10 Min", "30 Min", "1 h"};
        int[] mins = {1, 5, 10, 30, 60};
        for (int i = 0; i < 5; i++) {
            final int m = mins[i];
            addDrawableChild(ButtonWidget.builder(Text.literal(labels[i]), b -> {
                AuctionState.draftMinutes = m;
                AuctionState.draftSeconds = 0;
                minField.setText(String.valueOf(m));
                secField.setText("0");
            }).dimensions(rx - 5 * 46 + 4 + i * 46, y, 44, 18).build());
        }

        y += 24;
        bidField = new TextFieldWidget(textRenderer, rx - 90, y, 90, 18, Text.literal("Startgebot"));
        bidField.setTextPredicate(s -> s.matches("\\d{0,9}([.,]\\d{0,3})?[kKmMbB]?"));
        bidField.setText(String.valueOf(AuctionState.draftBid));
        bidField.setChangedListener(s -> AuctionState.draftBid = Math.max(0, AuctionState.parseBid(s)));
        addDrawableChild(bidField);

        y += 24;
        addDrawableChild(ButtonWidget.builder(onOff(AuctionState.stacking), b -> {
            AuctionState.stacking = !AuctionState.stacking;
            b.setMessage(onOff(AuctionState.stacking));
        }).dimensions(rx - 60, y, 60, 18).build());

        y += 24;
        addDrawableChild(ButtonWidget.builder(onOff(AuctionState.antiSnipe), b -> {
            AuctionState.antiSnipe = !AuctionState.antiSnipe;
            b.setMessage(onOff(AuctionState.antiSnipe));
        }).dimensions(rx - 60, y, 60, 18).build());

        y += 24;
        extField = new TextFieldWidget(textRenderer, rx - 60, y, 60, 18, Text.literal("Verlängerung"));
        extField.setTextPredicate(s -> s.matches("\\d{0,3}"));
        extField.setText(String.valueOf(AuctionState.extensionSecs));
        extField.setChangedListener(s -> AuctionState.extensionSecs = parseInt(s));
        addDrawableChild(extField);

        addDrawableChild(ButtonWidget.builder(
                Text.literal("Start").formatted(Formatting.GREEN, Formatting.BOLD), b -> {
                    String err = AuctionState.validateDraft();
                    if (err != null) {
                        error = err;
                        return;
                    }
                    error = "";
                    AuctionState.start(client);
                    clearAndInit();
                }).dimensions(px + 8, py + ph - 26, 90, 18).build());
    }

    private void initRunning() {
        int y = py + ph - 26;
        if (AuctionState.phase == AuctionState.Phase.RUNNING) {
            addDrawableChild(ButtonWidget.builder(Text.literal("Beenden").formatted(Formatting.RED),
                    b -> AuctionState.end(client, true)).dimensions(px + 8, y, 70, 18).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Bewerben"),
                    b -> AuctionState.advertise(client)).dimensions(px + 84, y, 70, 18).build());
        } else {
            addDrawableChild(ButtonWidget.builder(Text.literal("Neue Auktion").formatted(Formatting.GREEN),
                    b -> {
                        AuctionState.reset();
                        clearAndInit();
                    }).dimensions(px + 8, y, 100, 18).build());
        }
    }

    private static Text onOff(boolean v) {
        return Text.literal(v ? "AN" : "AUS").formatted(v ? Formatting.GREEN : Formatting.RED);
    }

    private static int parseInt(String s) {
        try {
            return s.isEmpty() ? 0 : Integer.parseInt(s);
        } catch (Exception e) {
            return 0;
        }
    }

    private static long parseLong(String s) {
        try {
            return s.isEmpty() ? 0 : Long.parseLong(s);
        } catch (Exception e) {
            return 0;
        }
    }

    @Override
    public void tick() {
        if (shownPhase != AuctionState.phase) clearAndInit();
    }

    // ---------------- Zeichnen ----------------

    private static int lerp(int a, int b, float t) {
        int r = 0;
        for (int sh = 0; sh <= 24; sh += 8) {
            int ca = (a >> sh) & 0xFF, cb = (b >> sh) & 0xFF;
            r |= (Math.round(ca + (cb - ca) * t) & 0xFF) << sh;
        }
        return r;
    }

    private void gradient(DrawContext c, int x1, int y1, int x2, int y2, int top, int bottom) {
        int h = y2 - y1;
        for (int i = 0; i < h; i++) {
            c.fill(x1, y1 + i, x2, y1 + i + 1, lerp(top, bottom, i / (float) Math.max(1, h - 1)));
        }
    }

    /** Karte mit abgeschnittenen Ecken (wirkt abgerundet). */
    private void card(DrawContext c, int x1, int y1, int x2, int y2) {
        c.fill(x1 + 1, y1, x2 - 1, y2, CARD);
        c.fill(x1, y1 + 1, x1 + 1, y2 - 1, CARD);
        c.fill(x2 - 1, y1 + 1, x2, y2 - 1, CARD);
        c.fill(x1 + 1, y1, x2 - 1, y1 + 1, CARD_EDGE);
        c.fill(x1 + 1, y2 - 1, x2 - 1, y2, CARD_EDGE);
        c.fill(x1, y1 + 1, x1 + 1, y2 - 1, CARD_EDGE);
        c.fill(x2 - 1, y1 + 1, x2, y2 - 1, CARD_EDGE);
    }

    @Override
    public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
        super.renderBackground(c, mouseX, mouseY, delta);
        // Farbverlauf Violett -> Dunkelrot
        gradient(c, px, py, px + pw, py + ph, BG_TOP, BG_BOTTOM);
        // goldener Glanz am oberen Rand
        gradient(c, px + 1, py + 1, px + pw - 1, py + 46, 0x40F2C94C, 0x00F2C94C);
        // Sternchen (immer gleiche Positionen)
        java.util.Random rnd = new java.util.Random(42);
        for (int i = 0; i < 45; i++) {
            int sx = px + 4 + rnd.nextInt(Math.max(1, pw - 8));
            int sy = py + 4 + rnd.nextInt(Math.max(1, ph - 8));
            int col = rnd.nextInt(4) == 0 ? 0x60F2C94C : 0x30FFFFFF;
            c.fill(sx, sy, sx + 1, sy + 1, col);
        }
        // Goldrahmen mit feiner Innenlinie
        c.fill(px, py, px + pw, py + 1, BORDER);
        c.fill(px, py + ph - 1, px + pw, py + ph, BORDER);
        c.fill(px, py, px + 1, py + ph, BORDER);
        c.fill(px + pw - 1, py, px + pw, py + ph, BORDER);
        int in = 2;
        c.fill(px + in, py + in, px + pw - in, py + in + 1, CARD_EDGE);
        c.fill(px + in, py + ph - in - 1, px + pw - in, py + ph - in, CARD_EDGE);
        c.fill(px + in, py + in, px + in + 1, py + ph - in, CARD_EDGE);
        c.fill(px + pw - in - 1, py + in, px + pw - in, py + ph - in, CARD_EDGE);
        // Einnahmen-Karte
        card(c, px + 8, py + 8, px + 126, py + 40);
        if (AuctionState.phase == AuctionState.Phase.SETUP) {
            card(c, px + 8, py + 46, px + pw - 8, py + 72);
            card(c, px + 8, py + 74, px + pw - 8, py + 218);
        }
    }

    private void txt(DrawContext c, String s, int x, int y, int color) {
        c.drawText(textRenderer, s, x, y, color, false);
    }

    private void txtRight(DrawContext c, String s, int rightX, int y, int color) {
        c.drawText(textRenderer, s, rightX - textRenderer.getWidth(s), y, color, false);
    }

    private void txtCenter(DrawContext c, String s, int cx, int y, int color) {
        c.drawText(textRenderer, s, cx - textRenderer.getWidth(s) / 2, y, color, false);
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        super.render(c, mouseX, mouseY, delta);

        // Einnahmen
        txt(c, "EINNAHMEN", px + 14, py + 12, GRAY);
        txt(c, AuctionState.earningsHidden ? "$ ••••••" : AuctionState.money(AuctionState.earnings),
                px + 14, py + 25, YELLOW);

        if (AuctionState.phase == AuctionState.Phase.SETUP) renderSetup(c);
        else renderRunning(c);
    }

    private void renderSetup(DrawContext c) {
        txtCenter(c, "Neue Auktion", px + pw / 2, py + 14, WHITE);
        int lx = px + 16;
        int y = py + 57;
        txt(c, "Item", lx, y, WHITE);
        ItemStack it = AuctionState.draftItem;
        if (!it.isEmpty()) {
            c.drawItem(it, lx + 40, y - 5);
            String name = textRenderer.trimToWidth(AuctionState.itemLabel(it), 150);
            txt(c, name, lx + 62, y, GREEN);
        } else {
            txt(c, "(kein Item gewählt)", lx + 40, y, GRAY);
        }

        y += 24;
        txt(c, "Zeit", lx, y + 5, WHITE);
        int rx = px + pw - 16;
        txt(c, "Min", rx - 112, y + 5, GRAY);
        txt(c, "Sek", rx - 40, y + 5, GRAY);

        y += 24;
        txt(c, "Schnellwahl", lx, y + 5, WHITE);
        y += 24;
        txt(c, "Startgebot", lx, y + 5, WHITE);
        txt(c, "(z.B. 5k, 2.5m, 1b)", lx + 56, y + 5, GRAY);
        txtRight(c, "= " + AuctionState.money(AuctionState.draftBid), rx - 98, y + 5, GREEN);
        y += 24;
        txt(c, "Stack payments", lx, y + 5, WHITE);
        y += 24;
        txt(c, "Anti-Snipe (Gebot in den letzten " + AuctionConfig.get().antiSnipeWindowSeconds + " s verlängert)", lx, y + 5, WHITE);
        y += 24;
        txt(c, "Verlängerung (Sekunden)", lx, y + 5, WHITE);

        if (!error.isEmpty()) txt(c, error, px + 108, py + ph - 21, RED);
        else txt(c, "Gebote = /pay an dich. Zahlungen werden im Chat erkannt.", px + 108, py + ph - 21, GRAY);
    }

    private void renderRunning(DrawContext c) {
        boolean running = AuctionState.phase == AuctionState.Phase.RUNNING;
        String me = AuctionState.myName(client);

        // Kopfzeile: Titel links (neben der Einnahmen-Karte), Status + Timer rechts
        String status = running ? "● LÄUFT" : "● BEENDET";
        String time = running ? AuctionState.formatTime(AuctionState.remainingMs()) : "00:00";
        int right = px + pw - 16;
        txtRight(c, time, right, py + 14, WHITE);
        txtRight(c, status, right - textRenderer.getWidth(time) - 12, py + 14, running ? RED : GRAY);
        txt(c, me + "'s Auktion", px + 136, py + 14, WHITE);

        String line = AuctionState.leader == null
                ? "Kein Gebot - ab " + AuctionState.money(AuctionState.startingBid)
                : "Höchstgebot: " + AuctionState.money(AuctionState.leaderAmount) + " (" + AuctionState.leader + ")";
        txt(c, line, px + 14, py + 40, YELLOW);
        txtRight(c, "Bieten: /pay " + me, px + pw - 16, py + 40, GRAY);

        // Fortschritt
        int bx1 = px + 8, bx2 = px + pw - 8, by = py + 53;
        c.fill(bx1, by, bx2, by + 4, 0xFF444444);
        double ratio = running && AuctionState.totalMs > 0
                ? Math.min(1.0, AuctionState.remainingMs() / (double) AuctionState.totalMs) : 0;
        c.fill(bx1, by, bx1 + (int) ((bx2 - bx1) * ratio), by + 4, YELLOW);

        // Item-Karte
        int cy = py + 62;
        int lw = 170;
        card(c, px + 8, cy, px + 8 + lw, cy + 92);
        ItemStack it = AuctionState.item;
        if (!it.isEmpty()) {
            c.drawItem(it, px + 8 + lw / 2 - 8, cy + 8);
            txtCenter(c, textRenderer.trimToWidth(AuctionState.itemLabel(it), lw - 10), px + 8 + lw / 2, cy + 32, WHITE);
        }
        txtCenter(c, "Nächstes Gebot ab " + AuctionState.money(AuctionState.nextBid()), px + 8 + lw / 2, cy + 46, GRAY);
        String tags = (AuctionState.stacking ? "Stacking" : "Kein Stacking")
                + (AuctionState.antiSnipe ? "  |  Anti-Snipe +" + AuctionState.extensionSecs + " s" : "");
        txtCenter(c, textRenderer.trimToWidth(tags, lw - 10), px + 8 + lw / 2, cy + 64, GREEN);

        // Höchstbietender-Karte
        int gy = cy + 98;
        int gh = py + ph - 34 - gy;
        int gx1 = px + 8, gx2 = px + 8 + lw;
        card(c, gx1, gy, gx2, gy + gh);
        if (AuctionState.leader == null) {
            txt(c, "★ HÖCHSTBIETENDER", gx1 + 10, gy + 8, GRAY);
            txt(c, "Noch kein Gebot", gx1 + 10, gy + 24, GRAY);
            txt(c, "Startgebot " + AuctionState.money(AuctionState.startingBid), gx1 + 10, gy + 38, YELLOW);
        } else {
            c.fill(gx1 + 1, gy + 1, gx2 - 1, gy + gh - 1, 0x30F2C94C);
            c.fill(gx1 + 1, gy + 1, gx1 + 4, gy + gh - 1, 0xFFF2C94C);
            txt(c, "★ HÖCHSTBIETENDER", gx1 + 10, gy + 8, YELLOW);
            c.drawText(textRenderer, Text.literal(AuctionState.leader).formatted(Formatting.BOLD),
                    gx1 + 10, gy + 22, GREEN, false);
            c.drawText(textRenderer, Text.literal(AuctionState.money(AuctionState.leaderAmount)).formatted(Formatting.BOLD),
                    gx1 + 10, gy + 36, YELLOW, false);
        }

        // Zahlungen
        int rx1 = px + 8 + lw + 8, rx2 = px + pw - 8;
        int ry2 = py + ph - 34;
        card(c, rx1, cy, rx2, ry2);
        txt(c, "ZAHLUNGEN", rx1 + 8, cy + 8, GRAY);
        txtRight(c, AuctionState.payments.size() + " Zahlungen", rx2 - 8, cy + 8, GRAY);
        List<AuctionState.Payment> list = AuctionState.payments;
        if (list.isEmpty()) {
            txt(c, "Noch keine Zahlungen", rx1 + 8, cy + 24, GRAY);
        } else {
            int rows = Math.max(1, (ry2 - cy - 30) / 11);
            int shownRows = Math.min(rows, list.size());
            for (int i = 0; i < shownRows; i++) {
                AuctionState.Payment p = list.get(list.size() - 1 - i);
                int ry = cy + 24 + i * 11;
                int color = p.counted() ? GREEN : GRAY;
                txt(c, textRenderer.trimToWidth(p.player(), 90), rx1 + 8, ry, color);
                String amountText = "+" + AuctionState.money(p.amount());
                txtRight(c, amountText, rx2 - 8, ry, color);
            }
        }
    }
}
