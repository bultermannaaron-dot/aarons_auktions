package de.aaron.auktion.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Gesamter Zustand der Auktion (rein clientseitig, Session-lang). */
public final class AuctionState {
    public enum Phase { SETUP, RUNNING, ENDED }

    public record Payment(String player, long amount, long total, boolean counted) {
    }

    public static Phase phase = Phase.SETUP;

    // Entwurf (Setup)
    public static ItemStack draftItem = ItemStack.EMPTY;
    public static long draftBid = 1;
    public static int draftMinutes = 1;
    public static int draftSeconds = 0;
    public static boolean stacking = true;
    public static boolean antiSnipe = true;
    public static int extensionSecs = 10;

    // Laufende Auktion
    public static ItemStack item = ItemStack.EMPTY;
    public static long startingBid = 1;
    public static long endTime;
    public static long totalMs;
    public static String leader = null;
    public static long leaderAmount = 0;
    public static final List<Payment> payments = new ArrayList<>();
    private static final Map<String, Long> totals = new LinkedHashMap<>();
    public static long earnings = 0;
    public static boolean earningsHidden = true;
    private static boolean missingWarned = false;
    private static int tickCounter = 0;

    private AuctionState() {
    }

    // ---------- Hilfen ----------

    public static String money(long v) {
        return AuctionConfig.get().currencySymbol + String.format(Locale.US, "%,d", v);
    }

    public static String formatTime(long ms) {
        long s = Math.max(0, (ms + 999) / 1000);
        long h = s / 3600, m = (s % 3600) / 60, sec = s % 60;
        if (h > 0) return String.format("%d:%02d:%02d", h, m, sec);
        return String.format("%02d:%02d", m, sec);
    }

    public static long remainingMs() {
        return Math.max(0, endTime - System.currentTimeMillis());
    }

    public static long nextBid() {
        return leader == null ? startingBid : leaderAmount + 1;
    }

    public static String myName(MinecraftClient c) {
        return c.player != null ? c.player.getName().getString() : "Ich";
    }

    /** z.B. "16x End Crystal" */
    public static String itemLabel(ItemStack s) {
        return s.getCount() + "x " + s.getName().getString();
    }

    private static String fill(String tpl, MinecraftClient c, String... kv) {
        String out = tpl
                .replace("{item}", item.isEmpty() ? "?" : itemLabel(item))
                .replace("{me}", myName(c))
                .replace("{start}", money(startingBid))
                .replace("{time}", formatTime(remainingMs()))
                .replace("{next}", money(nextBid()))
                .replace("{current}", leader == null ? "kein Gebot" : money(leaderAmount) + " (" + leader + ")");
        for (int i = 0; i + 1 < kv.length; i += 2) out = out.replace(kv[i], kv[i + 1]);
        return out;
    }

    public static void sendChat(MinecraftClient c, String text) {
        if (c.player != null && c.player.networkHandler != null) {
            c.player.networkHandler.sendChatMessage(text);
        }
    }

    private static void info(MinecraftClient c, String text, Formatting color) {
        if (c.player != null) {
            c.player.sendMessage(Text.literal("[Auktion] ").formatted(Formatting.GOLD)
                    .append(Text.literal(text).formatted(color)), false);
        }
    }

    // ---------- Ablauf ----------

    public static String validateDraft() {
        AuctionConfig cfg = AuctionConfig.get();
        if (draftItem.isEmpty()) return "Wähle zuerst ein Item aus.";
        long secs = draftMinutes * 60L + draftSeconds;
        if (secs < cfg.minSeconds) return "Mindestdauer: " + cfg.minSeconds + " Sekunden.";
        if (secs > cfg.maxMinutes * 60L) return "Maximaldauer: " + cfg.maxMinutes + " Minuten.";
        if (draftBid < 1) return "Das Startgebot muss mindestens 1 sein.";
        if (antiSnipe && (extensionSecs < 1 || extensionSecs > 600)) return "Verlängerung: 1 bis 600 Sekunden.";
        return null;
    }

    public static void start(MinecraftClient c) {
        item = draftItem.copy();
        startingBid = draftBid;
        totalMs = (draftMinutes * 60L + draftSeconds) * 1000L;
        endTime = System.currentTimeMillis() + totalMs;
        payments.clear();
        totals.clear();
        leader = null;
        leaderAmount = 0;
        missingWarned = false;
        phase = Phase.RUNNING;
        String msg = fill(AuctionConfig.get().messages.start, c);
        if (stacking) msg += " | Zahlungen werden gestackt";
        sendChat(c, msg);
    }

    public static void advertise(MinecraftClient c) {
        if (phase == Phase.RUNNING) sendChat(c, fill(AuctionConfig.get().messages.advertise, c));
    }

    public static void end(MinecraftClient c, boolean manual) {
        if (phase != Phase.RUNNING) return;
        phase = Phase.ENDED;
        endTime = System.currentTimeMillis();
        AuctionConfig.Messages m = AuctionConfig.get().messages;
        if (leader == null) {
            sendChat(c, fill(m.endNoBids, c));
        } else {
            sendChat(c, fill(m.end, c, "{player}", leader, "{amount}", money(leaderAmount)));
            info(c, "Gewinner: " + leader + " (" + money(leaderAmount) + "). Gib ihm das Item, z.B. per /trade.", Formatting.GREEN);
        }
    }

    public static void reset() {
        phase = Phase.SETUP;
    }

    public static void tick(MinecraftClient c) {
        if (phase != Phase.RUNNING || c.player == null) return;
        if (System.currentTimeMillis() >= endTime) {
            end(c, false);
            return;
        }
        if (++tickCounter >= 20) {
            tickCounter = 0;
            boolean has = false;
            for (int i = 0; i < c.player.getInventory().size(); i++) {
                ItemStack s = c.player.getInventory().getStack(i);
                if (!s.isEmpty() && ItemStack.areItemsAndComponentsEqual(s, item)) {
                    has = true;
                    break;
                }
            }
            if (!has && !missingWarned) {
                missingWarned = true;
                info(c, "WARNUNG: Das versteigerte Item ist nicht mehr in deinem Inventar!", Formatting.RED);
            } else if (has) {
                missingWarned = false;
            }
        }
    }

    // ---------- Zahlungen ----------

    public static void onPayment(MinecraftClient c, String player, long amount) {
        if (phase != Phase.RUNNING || amount <= 0) return;
        if (c.player != null && player.equalsIgnoreCase(myName(c))) return;
        long now = System.currentTimeMillis();
        if (now >= endTime) return;

        earnings += amount;
        long value;
        if (stacking) {
            value = totals.merge(player, amount, Long::sum);
        } else {
            value = amount;
        }
        boolean counted = value >= startingBid && value > leaderAmount;
        payments.add(new Payment(player, amount, value, counted));
        if (!counted) return;

        leader = player;
        leaderAmount = value;
        AuctionConfig cfg = AuctionConfig.get();
        if (cfg.announceNewBids) {
            sendChat(c, fill(cfg.messages.newBid, c, "{player}", player, "{amount}", money(value)));
        }
        if (antiSnipe && endTime - now <= cfg.antiSnipeWindowSeconds * 1000L) {
            endTime += extensionSecs * 1000L;
            totalMs += extensionSecs * 1000L;
            sendChat(c, fill(cfg.messages.extended, c, "{ext}", String.valueOf(extensionSecs)));
        }
    }

    /** Wird fuer jede Systemnachricht aufgerufen. */
    public static void onSystemMessage(MinecraftClient c, String message) {
        if (phase != Phase.RUNNING) return;
        if (message.contains("/pay")) return; // eigene/fremde Werbetexte ignorieren
        for (Pattern p : AuctionConfig.get().patterns()) {
            Matcher m = p.matcher(message);
            if (m.find()) {
                try {
                    String player = m.group("player");
                    long amount = parseAmount(m.group("amount"));
                    onPayment(c, player, amount);
                } catch (Exception ignored) {
                }
                return;
            }
        }
    }

    /** Eingabe im Startgebot-Feld: 5k, 2.5m, 1b oder normale Zahl. */
    public static long parseBid(String raw) {
        try {
            String s = raw.trim().toLowerCase(Locale.ROOT).replace(',', '.');
            if (s.isEmpty()) return 0;
            double mult = 1;
            char last = s.charAt(s.length() - 1);
            if (last == 'k') mult = 1_000;
            else if (last == 'm') mult = 1_000_000;
            else if (last == 'b') mult = 1_000_000_000;
            if (mult != 1) s = s.substring(0, s.length() - 1);
            if (s.isEmpty() || s.equals(".")) return 0;
            return Math.round(Double.parseDouble(s) * mult);
        } catch (Exception e) {
            return 0;
        }
    }

    public static long parseAmount(String raw) {
        String s = raw.trim().replace(",", "").replace("$", "").replace(" ", "");
        double mult = 1;
        if (!s.isEmpty()) {
            char last = Character.toLowerCase(s.charAt(s.length() - 1));
            if (last == 'k') mult = 1_000;
            else if (last == 'm') mult = 1_000_000;
            else if (last == 'b') mult = 1_000_000_000;
            if (mult != 1) s = s.substring(0, s.length() - 1);
        }
        return Math.round(Double.parseDouble(s) * mult);
    }
}
