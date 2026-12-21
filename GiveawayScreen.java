package de.aaron.auktion.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Giveaway-Menue: Einrichten (Item aus dem Inventar, Wort, Dauer) und laufendes Giveaway. */
public class GiveawayScreen extends Screen {
    private static final int WHITE = 0xFFFFFFFF, GRAY = 0xFFAAAAAA, YELLOW = 0xFFF2C94C,
            GREEN = 0xFF7BEFC8, RED = 0xFFE05060;

    private int px, py, pw, ph;
    private GiveawayState.Phase shown;
    private String notice = "";
    private TextFieldWidget wordField, minField, secField;

    public GiveawayScreen() {
        super(Text.literal("Giveaway"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private boolean setup() {
        return GiveawayState.phase == GiveawayState.Phase.SETUP;
    }

    private ButtonWidget btn(Text label, int x, int y, int w, Runnable action) {
        ButtonWidget b = ButtonWidget.builder(label, bb -> action.run()).dimensions(x, y, w, 18).build();
        b.setAlpha(0.7f);
        return addDrawableChild(b);
    }

    private static int parseInt(String s) {
        try {
            return s.isEmpty() ? 0 : Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ---------------- Aufbau ----------------

    @Override
    protected void init() {
        shown = GiveawayState.phase;
        pw = Math.min(width - 20, 420);
        ph = setup() ? 190 : 246;
        px = (width - pw) / 2;
        py = (height - ph) / 2;

        btn(Text.literal("Menü"), px + pw - 156, py + ph - 26, 70, () -> client.setScreen(new HubScreen()));
        btn(Text.literal("Schließen"), px + pw - 78, py + ph - 26, 70, this::close);

        if (setup()) initSetup();
        else initRunning();
    }

    @Override
    public void tick() {
        // Phase hat sich geaendert (z.B. Zeit abgelaufen): Menue neu aufbauen
        if (GiveawayState.phase != shown) clearAndInit();
    }

    private void initSetup() {
        int rx = px + pw - 16;

        btn(Text.literal(GiveawayState.draftItem.isEmpty() ? "Item wählen" : "Item ändern"), rx - 100, py + 31, 100,
                () -> client.setScreen(new ItemPickerScreen(this, s -> GiveawayState.draftItem = s,
                        "Klicke das Item, das du verlosen willst")));

        int y = py + 64;
        wordField = new TextFieldWidget(textRenderer, rx - 110, y, 110, 18, Text.literal("Wort"));
        wordField.setMaxLength(20);
        wordField.setTextPredicate(s -> s.matches("\\S{0,20}"));
        wordField.setText(GiveawayState.draftWord);
        wordField.setChangedListener(s -> GiveawayState.draftWord = s);
        addDrawableChild(wordField);

        y += 24;
        minField = new TextFieldWidget(textRenderer, rx - 110, y, 50, 18, Text.literal("Min"));
        minField.setTextPredicate(s -> s.matches("\\d{0,3}"));
        minField.setText(String.valueOf(GiveawayState.draftMinutes));
        minField.setChangedListener(s -> GiveawayState.draftMinutes = parseInt(s));
        addDrawableChild(minField);
        secField = new TextFieldWidget(textRenderer, rx - 50, y, 50, 18, Text.literal("Sek"));
        secField.setTextPredicate(s -> s.matches("\\d{0,2}"));
        secField.setText(String.valueOf(GiveawayState.draftSeconds));
        secField.setChangedListener(s -> GiveawayState.draftSeconds = parseInt(s));
        addDrawableChild(secField);

        y += 24;
        int[] quick = {1, 5, 10, 30};
        for (int i = 0; i < quick.length; i++) {
            final int m = quick[i];
            btn(Text.literal(m + " Min"), rx - 4 * 46 + 4 + i * 46, y, 42, () -> {
                GiveawayState.draftMinutes = m;
                GiveawayState.draftSeconds = 0;
                minField.setText(String.valueOf(m));
                secField.setText("0");
            });
        }

        btn(Text.literal("Start").formatted(Formatting.GREEN), px + 8, py + ph - 26, 90, () -> {
            String err = GiveawayState.start(client);
            if (err.isEmpty()) {
                notice = "";
                clearAndInit();
            } else {
                notice = err;
            }
        });
    }

    // Geometrie des laufenden Menues
    private int y0() {
        return py + 66;
    }

    private int ch() {
        return ph - 104;
    }

    private int lw() {
        return (pw - 24) * 38 / 100;
    }

    private String joinCommand() {
        return "/msg " + AuctionState.myName(client) + " " + GiveawayState.word;
    }

    private void initRunning() {
        GiveawayState.Phase ph0 = GiveawayState.phase;
        int by = py + ph - 26;
        if (ph0 == GiveawayState.Phase.ENDED) {
            btn(Text.literal("Neues Giveaway").formatted(Formatting.GREEN), px + 8, by, 100, () -> {
                GiveawayState.reset();
                clearAndInit();
            });
        } else {
            btn(Text.literal("Ziehen").formatted(Formatting.RED), px + 8, by, 56, () -> {
                GiveawayState.draw(client);
                clearAndInit();
            });
            btn(Text.literal(ph0 == GiveawayState.Phase.PAUSED ? "Weiter" : "Pause"), px + 68, by, 56, () -> {
                GiveawayState.togglePause();
                clearAndInit();
            });
            btn(Text.literal("Abbrechen"), px + 128, by, 62, () -> {
                GiveawayState.cancel();
                clearAndInit();
            });
            if (ph0 == GiveawayState.Phase.RUNNING) {
                btn(Text.literal("Werbung"), px + 194, by, 56, () -> GiveawayState.advertise(client));
            }
        }
        btn(Text.literal("Kopieren"), px + 16, y0() + 88 + 32, 64, () -> client.keyboard.setClipboard(joinCommand()));
    }

    // ---------------- Zeichnen ----------------

    @Override
    public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
        super.renderBackground(c, mouseX, mouseY, delta);
        Ui.panel(c, px, py, pw, ph);
        if (setup()) {
            Ui.card(c, px + 8, py + 28, px + pw - 8, py + 52);
            Ui.card(c, px + 8, py + 60, px + pw - 8, py + 134);
        } else {
            Ui.card(c, px + 8, py + 8, px + 126, py + 40);
            int y0 = y0(), lw = lw();
            Ui.card(c, px + 8, y0, px + 8 + lw, y0 + 82);
            Ui.card(c, px + 8, y0 + 88, px + 8 + lw, y0 + ch());
            Ui.card(c, px + 12 + lw, y0, px + pw - 8, y0 + ch());
        }
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        super.render(c, mouseX, mouseY, delta);
        if (setup()) renderSetup(c);
        else renderRunning(c);
    }

    private void text(DrawContext c, String s, int x, int y, int color) {
        c.drawText(textRenderer, s, x, y, color, false);
    }

    private void textCenter(DrawContext c, String s, int cx, int y, int color) {
        c.drawText(textRenderer, s, cx - textRenderer.getWidth(s) / 2, y, color, false);
    }

    private void textRight(DrawContext c, String s, int rx, int y, int color) {
        c.drawText(textRenderer, s, rx - textRenderer.getWidth(s), y, color, false);
    }

    private void renderSetup(DrawContext c) {
        textCenter(c, "Neues Giveaway", px + pw / 2, py + 12, WHITE);
        int lx = px + 16;
        int rx = px + pw - 16;

        // Item
        text(c, "Item", lx, py + 36, WHITE);
        ItemStack it = GiveawayState.draftItem;
        if (it.isEmpty()) {
            text(c, "noch keins gewählt", lx + 40, py + 36, GRAY);
        } else {
            c.drawItem(it, lx + 40, py + 32);
            text(c, textRenderer.trimToWidth(AuctionState.itemLabel(it), rx - 100 - (lx + 62) - 8), lx + 62, py + 36, GREEN);
        }

        // Einstellungen
        int y = py + 64;
        text(c, "Wort zum Mitmachen", lx, y + 5, WHITE);
        y += 24;
        text(c, "Zeit", lx, y + 5, WHITE);
        text(c, "Min", rx - 110 - 22, y + 5, GRAY);
        text(c, "Sek", rx - 50 - 22, y + 5, GRAY);
        y += 24;
        text(c, "Schnellwahl", lx, y + 5, WHITE);

        text(c, "Mitmachen per /msg " + AuctionState.myName(client) + " <Wort>", px + 104, py + ph - 21, GRAY);
        if (!notice.isEmpty()) {
            text(c, textRenderer.trimToWidth(notice, pw - 24), px + 12, py + ph - 42, RED);
        }
    }

    private void renderRunning(DrawContext c) {
        GiveawayState.Phase phase = GiveawayState.phase;
        int rx = px + pw - 16;

        // Kopfzeile
        text(c, "TEILNEHMER", px + 14, py + 12, GRAY);
        text(c, String.valueOf(GiveawayState.participants.size()), px + 14, py + 25, YELLOW);
        text(c, AuctionState.myName(client) + "'s Giveaway", px + 136, py + 14, WHITE);

        String time = phase == GiveawayState.Phase.ENDED ? "00:00"
                : AuctionState.formatTime(GiveawayState.remainingMs());
        textRight(c, time, rx, py + 14, WHITE);
        String status = switch (phase) {
            case RUNNING -> "● LIVE";
            case PAUSED -> "● PAUSIERT";
            default -> "● BEENDET";
        };
        int statusColor = phase == GiveawayState.Phase.RUNNING ? RED : (phase == GiveawayState.Phase.PAUSED ? YELLOW : GRAY);
        textRight(c, status, rx - textRenderer.getWidth(time) - 12, py + 14, statusColor);

        if (phase == GiveawayState.Phase.ENDED && GiveawayState.winner != null) {
            text(c, "Gewinner: " + GiveawayState.winner, px + 16, py + 46, YELLOW);
        } else {
            text(c, "Mitmachen: " + joinCommand(), px + 16, py + 46, YELLOW);
        }

        // Fortschrittsbalken
        c.fill(px + 8, py + 58, px + pw - 8, py + 61, 0xFF444444);
        float frac = (GiveawayState.totalMs > 0 && phase != GiveawayState.Phase.ENDED)
                ? Math.min(1f, GiveawayState.remainingMs() / (float) GiveawayState.totalMs) : 0f;
        c.fill(px + 8, py + 58, px + 8 + Math.round((pw - 16) * frac), py + 61, YELLOW);

        int y0 = y0(), lw = lw(), cx = px + 8 + lw / 2;

        // Item-Karte
        Ui.card(c, cx - 15, y0 + 8, cx + 15, y0 + 38);
        c.drawItem(GiveawayState.item, cx - 8, y0 + 15);
        textCenter(c, textRenderer.trimToWidth(AuctionState.itemLabel(GiveawayState.item), lw - 10), cx, y0 + 46, WHITE);
        textCenter(c, "Wort: " + GiveawayState.word, cx, y0 + 60, GRAY);

        // So machst du mit
        text(c, "So machst du mit:", px + 16, y0 + 94, GRAY);
        text(c, textRenderer.trimToWidth(joinCommand(), lw - 14), px + 16, y0 + 106, RED);

        // Teilnehmer
        int rx1 = px + 12 + lw, rx2 = px + pw - 8;
        text(c, "TEILNEHMER", rx1 + 8, y0 + 6, GRAY);
        textRight(c, GiveawayState.participants.size() + " dabei", rx2 - 8, y0 + 6, GRAY);
        int ly = y0 + 22;
        if (phase == GiveawayState.Phase.ENDED) {
            if (GiveawayState.winner != null) {
                c.drawText(textRenderer, Text.literal("★ Gewinner: " + GiveawayState.winner).formatted(Formatting.BOLD),
                        rx1 + 8, ly, YELLOW, false);
                ly += 16;
            } else {
                text(c, "Niemand hat mitgemacht.", rx1 + 8, ly, GRAY);
                ly += 16;
            }
        } else if (GiveawayState.participants.isEmpty()) {
            text(c, textRenderer.trimToWidth("Noch niemand – schick das Wort per /msg", rx2 - rx1 - 16), rx1 + 8, ly, 0xFF777777);
        }
        int rows = Math.max(1, (y0 + ch() - 8 - ly) / 11);
        int n = GiveawayState.participants.size();
        for (int i = 0; i < n && i < rows; i++) {
            if (i == rows - 1 && n > rows) {
                text(c, "+" + (n - i) + " weitere", rx1 + 8, ly + i * 11, GRAY);
                break;
            }
            text(c, GiveawayState.participants.get(i), rx1 + 8, ly + i * 11, GREEN);
        }
    }
}
