package de.aaron.auktion.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Startmenue: Auktion, Giveaway, Anti-Leak und Adblocker. Jeder Eintrag oeffnet sein eigenes Menue. */
public class HubScreen extends Screen {
    private static final int COUNT = 4;
    private static final int TOP = 28;
    private static final int CARD_H = 40;
    private static final int GAP = 5;

    private int px, py, pw, ph;
    private final ItemStack[] icons = {
            new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.CHEST),
            new ItemStack(Items.STONE), new ItemStack(Items.BELL)};
    private static final String[] TITLES = {"Auktion", "Giveaway", "Anti-Leak", "Adblocker"};
    private static final String[] INFOS = {
            "Items per /pay versteigern",
            "Items per /msg verlosen",
            "Erze und Bedrock sehen aus wie Stein",
            "Chat-Werbung blocken, Auto-Werbung senden"};

    public HubScreen() {
        super(Text.literal("Aarons Auktions"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private int cardY(int i) {
        return py + TOP + i * (CARD_H + GAP);
    }

    @Override
    protected void init() {
        pw = Math.min(width - 20, 320);
        ph = TOP + COUNT * (CARD_H + GAP) + 28;
        px = (width - pw) / 2;
        py = (height - ph) / 2;

        for (int i = 0; i < COUNT; i++) {
            final int idx = i;
            ButtonWidget b = ButtonWidget.builder(Text.empty(), btn -> open(idx))
                    .dimensions(px + 8, cardY(i), pw - 16, CARD_H).build();
            b.setAlpha(0.35f);
            addDrawableChild(b);
        }
        ButtonWidget close = ButtonWidget.builder(Text.literal("Schließen"), b -> close())
                .dimensions(px + pw - 78, py + ph - 24, 70, 18).build();
        close.setAlpha(0.7f);
        addDrawableChild(close);
    }

    private void open(int i) {
        switch (i) {
            case 0 -> client.setScreen(new AuctionScreen());
            case 1 -> client.setScreen(new GiveawayScreen());
            case 2 -> client.setScreen(new AntiLeakScreen());
            default -> client.setScreen(new AdblockScreen());
        }
    }

    @Override
    public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
        super.renderBackground(c, mouseX, mouseY, delta);
        Ui.panel(c, px, py, pw, ph);
        for (int i = 0; i < COUNT; i++) {
            Ui.card(c, px + 8, cardY(i), px + pw - 8, cardY(i) + CARD_H);
            // kleine Kachel hinter dem Symbol
            Ui.card(c, px + 16, cardY(i) + 8, px + 40, cardY(i) + 32);
        }
    }

    private static Text onOff(boolean on) {
        return on ? Text.literal("AN").formatted(Formatting.GREEN) : Text.literal("AUS").formatted(Formatting.RED);
    }

    private void right(DrawContext c, Text t, int y) {
        c.drawText(textRenderer, t, px + pw - 20 - textRenderer.getWidth(t), y, 0xFFAAAAAA, false);
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        super.render(c, mouseX, mouseY, delta);
        String title = "Aarons Auktions";
        c.drawText(textRenderer, title, px + pw / 2 - textRenderer.getWidth(title) / 2, py + 12, 0xFFFFFFFF, false);

        for (int i = 0; i < COUNT; i++) {
            int y = cardY(i);
            c.drawItem(icons[i], px + 20, y + 12);
            c.drawText(textRenderer, TITLES[i], px + 48, y + 7, 0xFFFFFFFF, false);
            c.drawText(textRenderer, textRenderer.trimToWidth(INFOS[i], pw - 48 - 130), px + 48, y + 21, 0xFFAAAAAA, false);
        }

        // Auktion
        Text auction = switch (AuctionState.phase) {
            case RUNNING -> Text.literal("Läuft ").formatted(Formatting.RED)
                    .append(Text.literal(AuctionState.formatTime(AuctionState.remainingMs())).formatted(Formatting.WHITE));
            case ENDED -> Text.literal("Beendet").formatted(Formatting.GRAY);
            default -> Text.literal("Bereit").formatted(Formatting.GREEN);
        };
        right(c, auction, cardY(0) + 7);

        // Giveaway
        switch (GiveawayState.phase) {
            case RUNNING -> {
                right(c, Text.literal("Läuft ").formatted(Formatting.RED)
                        .append(Text.literal(AuctionState.formatTime(GiveawayState.remainingMs())).formatted(Formatting.WHITE)),
                        cardY(1) + 7);
                right(c, Text.literal(GiveawayState.participants.size() + " dabei"), cardY(1) + 21);
            }
            case PAUSED -> right(c, Text.literal("Pausiert").formatted(Formatting.YELLOW), cardY(1) + 7);
            case ENDED -> right(c, Text.literal("Beendet").formatted(Formatting.GRAY), cardY(1) + 7);
            default -> right(c, Text.literal("Bereit").formatted(Formatting.GREEN), cardY(1) + 7);
        }

        // Anti-Leak
        right(c, onOff(AntiLeak.isEnabled(client, AntiLeak.PACK)), cardY(2) + 7);

        // Adblocker: zwei Zeilen
        right(c, Text.literal("Adblock ").formatted(Formatting.GRAY).append(onOff(AuctionConfig.get().adBlockEnabled)),
                cardY(3) + 7);
        right(c, Text.literal("Auto-Werbung ").formatted(Formatting.GRAY).append(onOff(AutoAd.isEnabled())),
                cardY(3) + 21);
    }
}
