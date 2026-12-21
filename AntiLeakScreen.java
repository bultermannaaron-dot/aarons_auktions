package de.aaron.auktion.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Anti-Leak: Erze und Bedrock sehen aus wie Stein (per Ressourcenpaket). */
public class AntiLeakScreen extends Screen {
    private int px, py, pw, ph;
    private String notice = "";

    public AntiLeakScreen() {
        super(Text.literal("Anti-Leak"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    protected void init() {
        pw = Math.min(width - 20, 320);
        ph = 138;
        px = (width - pw) / 2;
        py = (height - ph) / 2;

        boolean on = AntiLeak.isEnabled(client, AntiLeak.PACK);
        Text label = on ? Text.literal("AN").formatted(Formatting.GREEN) : Text.literal("AUS").formatted(Formatting.RED);
        ButtonWidget toggle = ButtonWidget.builder(label, b -> {
            notice = AntiLeak.toggle(client, AntiLeak.PACK);
            clearAndInit();
        }).dimensions(px + pw - 70, py + 28 + 19, 54, 18).build();
        toggle.setAlpha(0.7f);
        addDrawableChild(toggle);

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
    public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
        super.renderBackground(c, mouseX, mouseY, delta);
        Ui.panel(c, px, py, pw, ph);
        Ui.card(c, px + 8, py + 28, px + pw - 8, py + 28 + 56);
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        super.render(c, mouseX, mouseY, delta);
        String title = "Anti-Leak";
        c.drawText(textRenderer, title, px + pw / 2 - textRenderer.getWidth(title) / 2, py + 12, 0xFFFFFFFF, false);
        c.drawText(textRenderer, "Anti-Leak", px + 16, py + 34, 0xFFFFFFFF, false);
        c.drawText(textRenderer, "Erze und Bedrock sehen aus wie Stein.", px + 16, py + 47, 0xFFAAAAAA, false);
        c.drawText(textRenderer, "Nur optisch: F3 zeigt weiter den echten Block.", px + 16, py + 60, 0xFF777777, false);
        if (!notice.isEmpty()) {
            c.drawText(textRenderer, textRenderer.trimToWidth(notice, pw - 24), px + 12, py + 90, 0xFFE05060, false);
        }
    }
}
