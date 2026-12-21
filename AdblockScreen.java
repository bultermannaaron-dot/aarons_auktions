package de.aaron.auktion.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Adblocker: Chat-Werbung blocken und Auto-Werbung senden. */
public class AdblockScreen extends Screen {
    private int px, py, pw, ph;
    private String notice = "";
    private TextFieldWidget adField, intervalField;
    private StepSlider intervalSlider;

    public AdblockScreen() {
        super(Text.literal("Adblocker"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private int adblockY() {
        return py + 28;
    }

    private int autoY() {
        return py + 54;
    }

    private static Text onOff(boolean on) {
        return on ? Text.literal("AN").formatted(Formatting.GREEN) : Text.literal("AUS").formatted(Formatting.RED);
    }

    private ButtonWidget toggleButton(int y, boolean on, Runnable action) {
        ButtonWidget b = ButtonWidget.builder(onOff(on), btn -> action.run())
                .dimensions(px + pw - 62, y + 4, 48, 16).build();
        b.setAlpha(0.7f);
        return b;
    }

    private static int parseInt(String s) {
        try {
            return s.isEmpty() ? 0 : Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    @Override
    protected void init() {
        pw = Math.min(width - 20, 340);
        ph = 172;
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        AuctionConfig cfg = AuctionConfig.get();

        addDrawableChild(toggleButton(adblockY(), cfg.adBlockEnabled, () -> {
            cfg.adBlockEnabled = !cfg.adBlockEnabled;
            AuctionConfig.save();
            notice = "";
            clearAndInit();
        }));

        addDrawableChild(toggleButton(autoY(), AutoAd.isEnabled(), () -> {
            notice = "";
            if (!AutoAd.toggle()) notice = "Bitte zuerst einen Werbetext eingeben.";
            clearAndInit();
        }));

        adField = new TextFieldWidget(textRenderer, px + 16, autoY() + 26, pw - 32, 18, Text.literal("Werbetext"));
        adField.setMaxLength(256);
        adField.setText(cfg.autoAdText);
        adField.setChangedListener(s -> cfg.autoAdText = s);
        addDrawableChild(adField);

        intervalField = new TextFieldWidget(textRenderer, px + 52, autoY() + 48, 40, 18, Text.literal("Sekunden"));
        intervalField.setTextPredicate(s -> s.matches("\\d{0,4}"));
        intervalField.setText(String.valueOf(cfg.autoAdIntervalSeconds));
        addDrawableChild(intervalField);

        // Schieberegler in 10er-Schritten (10 bis 300 Sekunden); im Zahlenfeld geht auch z.B. 5
        intervalSlider = new StepSlider(px + 194, autoY() + 48, pw - 206, 18, 10, 300, 10,
                cfg.autoAdIntervalSeconds, "s", v -> {
            cfg.autoAdIntervalSeconds = v;
            intervalField.setText(String.valueOf(v));
        });
        addDrawableChild(intervalSlider);
        intervalField.setChangedListener(s -> {
            cfg.autoAdIntervalSeconds = parseInt(s);
            intervalSlider.set(cfg.autoAdIntervalSeconds);
        });

        ButtonWidget menu = ButtonWidget.builder(Text.literal("Menü"), b -> client.setScreen(new HubScreen()))
                .dimensions(px + 8, py + ph - 26, 70, 18).build();
        menu.setAlpha(0.7f);
        addDrawableChild(menu);
        ButtonWidget close = ButtonWidget.builder(Text.literal("Schließen"), b -> close())
                .dimensions(px + pw - 78, py + ph - 26, 70, 18).build();
        close.setAlpha(0.7f);
        addDrawableChild(close);
    }

    @Override
    public void removed() {
        AuctionConfig.save();
    }

    @Override
    public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
        super.renderBackground(c, mouseX, mouseY, delta);
        Ui.panel(c, px, py, pw, ph);
        Ui.card(c, px + 8, adblockY(), px + pw - 8, adblockY() + 24);
        Ui.card(c, px + 8, autoY(), px + pw - 8, autoY() + 72);
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        super.render(c, mouseX, mouseY, delta);
        AuctionConfig cfg = AuctionConfig.get();
        int white = 0xFFFFFFFF, gray = 0xFFAAAAAA;

        String title = "Adblocker";
        c.drawText(textRenderer, title, px + pw / 2 - textRenderer.getWidth(title) / 2, py + 12, white, false);
        String blocked = "Blockiert: " + AdBlocker.blocked();
        c.drawText(textRenderer, blocked, px + pw - 12 - textRenderer.getWidth(blocked), py + 12, gray, false);

        c.drawText(textRenderer, "Adblock", px + 16, adblockY() + 3, white, false);
        c.drawText(textRenderer, "Blendet Werbung im Chat automatisch aus", px + 16, adblockY() + 13, gray, false);

        c.drawText(textRenderer, "Auto-Werbung", px + 16, autoY() + 3, white, false);
        c.drawText(textRenderer, "Schreibt deinen Text automatisch in den Chat", px + 16, autoY() + 13, gray, false);
        if (adField.getText().isEmpty() && !adField.isFocused()) {
            c.drawText(textRenderer, "Werbetext hier eingeben ...", px + 22, autoY() + 31, 0xFF777777, false);
        }
        c.drawText(textRenderer, "Alle", px + 16, autoY() + 53, white, false);
        c.drawText(textRenderer, "Sekunden", px + 96, autoY() + 53, white, false);
        if (cfg.autoAdIntervalSeconds < AutoAd.MIN_SECONDS) {
            c.drawText(textRenderer, "(min. " + AutoAd.MIN_SECONDS + ")", px + 146, autoY() + 53, 0xFFE05060, false);
        }

        if (!notice.isEmpty()) {
            c.drawText(textRenderer, textRenderer.trimToWidth(notice, pw - 24), px + 12, py + ph - 40, 0xFFE05060, false);
        }
    }
}
