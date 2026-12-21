package de.aaron.auktion.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;

/** Schreibt deinen Werbetext in einem festen Abstand automatisch in den Chat. */
public final class AutoAd {
    public static final int MIN_SECONDS = 3;
    private static long nextSend = 0;

    private AutoAd() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(AutoAd::tick);
    }

    public static boolean isEnabled() {
        return AuctionConfig.get().autoAdEnabled;
    }

    public static boolean hasText() {
        String t = AuctionConfig.get().autoAdText;
        return t != null && !t.isBlank();
    }

    /** Schaltet um. Gibt false zurueck, wenn nicht eingeschaltet werden konnte (kein Text). */
    public static boolean toggle() {
        AuctionConfig cfg = AuctionConfig.get();
        if (cfg.autoAdEnabled) {
            cfg.autoAdEnabled = false;
        } else {
            if (!hasText()) return false;
            cfg.autoAdEnabled = true;
            nextSend = 0; // sofort die erste Werbung senden
        }
        AuctionConfig.save();
        return true;
    }

    private static void tick(MinecraftClient mc) {
        AuctionConfig cfg = AuctionConfig.get();
        if (!cfg.autoAdEnabled || mc.player == null || mc.player.networkHandler == null) return;
        if (!hasText()) return;
        long now = System.currentTimeMillis();
        if (now < nextSend) return;
        nextSend = now + Math.max(MIN_SECONDS, cfg.autoAdIntervalSeconds) * 1000L;
        String text = cfg.autoAdText.trim().replace("{me}", AuctionState.myName(mc));
        AuctionState.sendChat(mc, text);
    }
}
