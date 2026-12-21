package de.aaron.auktion.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.function.Consumer;

/** Zeigt dein Inventar; Klick auf ein Item waehlt es fuer die Auktion aus. */
public class ItemPickerScreen extends Screen {
    private static final int CELL = 20;
    private final Screen parent;
    private final Consumer<ItemStack> onPick;
    private final String hint;
    private int x0, y0;

    public ItemPickerScreen(Screen parent) {
        this(parent, s -> AuctionState.draftItem = s, "Klicke das Item, das du versteigern willst");
    }

    public ItemPickerScreen(Screen parent, Consumer<ItemStack> onPick, String hint) {
        super(Text.literal("Item wählen"));
        this.parent = parent;
        this.onPick = onPick;
        this.hint = hint;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private int cellX(int slot) {
        return x0 + (slot % 9) * CELL;
    }

    private int cellY(int slot) {
        int row = slot < 9 ? 3 : (slot - 9) / 9;
        return y0 + row * CELL + (slot < 9 ? 6 : 0);
    }

    @Override
    protected void init() {
        x0 = (width - 9 * CELL) / 2;
        y0 = height / 2 - 55;
        for (int i = 0; i < 36; i++) {
            final int slot = i;
            addDrawableChild(ButtonWidget.builder(Text.empty(), b -> {
                if (client == null || client.player == null) return;
                ItemStack s = client.player.getInventory().getStack(slot);
                if (!s.isEmpty()) {
                    onPick.accept(s.copy());
                    client.setScreen(parent);
                }
            }).dimensions(cellX(i), cellY(i), 18, 18).build());
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("Zurück"), b -> close())
                .dimensions(width / 2 - 40, y0 + 4 * CELL + 14, 80, 18).build());
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        super.render(c, mouseX, mouseY, delta);
        String title = hint;
        c.drawText(textRenderer, title, (width - textRenderer.getWidth(title)) / 2, y0 - 16, 0xFFFFFFFF, true);
        if (client == null || client.player == null) return;
        ItemStack hovered = ItemStack.EMPTY;
        for (int i = 0; i < 36; i++) {
            ItemStack s = client.player.getInventory().getStack(i);
            if (s.isEmpty()) continue;
            int x = cellX(i), y = cellY(i);
            c.drawItem(s, x + 1, y + 1);
            if (s.getCount() > 1) {
                String n = String.valueOf(s.getCount());
                c.drawText(textRenderer, n, x + 18 - textRenderer.getWidth(n), y + 10, 0xFFFFFFFF, true);
            }
            if (mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 18) hovered = s;
        }
        if (!hovered.isEmpty()) c.drawItemTooltip(textRenderer, hovered, mouseX, mouseY);
    }

    @Override
    public void close() {
        if (client != null) client.setScreen(parent);
    }
}
