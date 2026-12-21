package de.aaron.auktion.client;

import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;

import java.util.function.IntConsumer;

/** Schieberegler mit festen Schritten (z.B. 10, 20, 30 ... Sekunden). */
public class StepSlider extends SliderWidget {
    private final int min, max, step;
    private final String suffix;
    private final IntConsumer onChange;

    public StepSlider(int x, int y, int width, int height, int min, int max, int step, int initial,
                      String suffix, IntConsumer onChange) {
        super(x, y, width, height, Text.empty(), 0.0);
        this.min = min;
        this.max = max;
        this.step = step;
        this.suffix = suffix;
        this.onChange = onChange;
        set(initial);
    }

    private int current() {
        int steps = (int) Math.round(this.value * (max - min) / (double) Math.max(1, step));
        return Math.min(max, min + steps * step);
    }

    /** Setzt den Wert von aussen (z.B. wenn ins Zahlenfeld getippt wird), ohne den Callback auszuloesen. */
    public void set(int v) {
        int c = Math.max(min, Math.min(max, v));
        this.value = (c - min) / (double) Math.max(1, max - min);
        setMessage(Text.literal(v + " " + suffix));
    }

    @Override
    protected void updateMessage() {
        setMessage(Text.literal(current() + " " + suffix));
    }

    @Override
    protected void applyValue() {
        int c = current();
        this.value = (c - min) / (double) Math.max(1, max - min);
        onChange.accept(c);
    }
}
