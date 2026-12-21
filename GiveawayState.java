package de.aaron.auktion.client;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Zustand und Ablauf des Giveaways: Teilnehmer schicken das Wort per /msg an dich. */
public final class GiveawayState {
    public enum Phase {SETUP, RUNNING, PAUSED, ENDED}

    public static Phase phase = Phase.SETUP;

    // Entwurf (Setup-Menue)
    public static ItemStack draftItem = ItemStack.EMPTY;
    public static String draftWord = "GEWINN";
    public static int draftMinutes = 10;
    public static int draftSeconds = 0;

    // Laufendes Giveaway
    public static ItemStack item = ItemStack.EMPTY;
    public static String word = "";
    public static long totalMs = 0;
    public static long endTime = 0;
    public static long pausedRemainingMs = 0;
    public static final List<String> participants = new ArrayList<>();
    public static String winner = null;

    private static boolean missingWarned = false;
    private static int tickCounter = 0;
    private static List<Pattern> compiled = new ArrayList<>();
    private static int compiledHash = Integer.MIN_VALUE;
    private static final Random RANDOM = new Random();

    private GiveawayState() {
    }

    public static void register() {
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) onMessage(MinecraftClient.getInstance(), message.getString());
        });
        ClientTickEvents.END_CLIENT_TICK.register(GiveawayState::tick);
    }

    // ---------- Hilfen ----------

    public static long remainingMs() {
        if (phase == Phase.PAUSED) return pausedRemainingMs;
        if (phase != Phase.RUNNING) return 0;
        return Math.max(0, endTime - System.currentTimeMillis());
    }

    /** Nachrichten, die das Beitritts-Wort enthalten, duerfen vom Adblocker nie ausgeblendet werden. */
    public static boolean looksLikeJoin(String text) {
        return phase == Phase.RUNNING && !word.isEmpty()
                && text.toLowerCase(Locale.ROOT).contains(word.toLowerCase(Locale.ROOT));
    }

    private static String fill(String tpl, MinecraftClient c, String... kv) {
        String out = tpl
                .replace("{item}", item.isEmpty() ? "?" : AuctionState.itemLabel(item))
                .replace("{me}", AuctionState.myName(c))
                .replace("{word}", word)
                .replace("{time}", AuctionState.formatTime(remainingMs()))
                .replace("{count}", String.valueOf(participants.size()));
        for (int i = 0; i + 1 < kv.length; i += 2) out = out.replace(kv[i], kv[i + 1]);
        return out;
    }

    private static void info(MinecraftClient c, String text, Formatting color) {
        if (c.player != null) {
            c.player.sendMessage(Text.literal("[Giveaway] ").formatted(Formatting.GOLD)
                    .append(Text.literal(text).formatted(color)), false);
        }
    }

    // ---------- Ablauf ----------

    public static String validateDraft() {
        if (draftItem.isEmpty()) return "Wähle zuerst ein Item aus.";
        if (draftWord == null || draftWord.isBlank()) return "Gib ein Wort zum Mitmachen ein.";
        long sec = draftMinutes * 60L + draftSeconds;
        if (sec < 10) return "Die Dauer muss mindestens 10 Sekunden sein.";
        if (sec > 24 * 3600L) return "Maximal 24 Stunden.";
        return "";
    }

    /** Startet das Giveaway. Gibt "" bei Erfolg zurueck, sonst die Fehlermeldung. */
    public static String start(MinecraftClient c) {
        String err = validateDraft();
        if (!err.isEmpty()) return err;
        item = draftItem.copy();
        word = draftWord.trim();
        totalMs = (draftMinutes * 60L + draftSeconds) * 1000L;
        endTime = System.currentTimeMillis() + totalMs;
        participants.clear();
        winner = null;
        missingWarned = false;
        phase = Phase.RUNNING;
        AuctionState.sendChat(c, fill(AuctionConfig.get().messages.gaStart, c));
        return "";
    }

    public static void togglePause() {
        if (phase == Phase.RUNNING) {
            pausedRemainingMs = remainingMs();
            phase = Phase.PAUSED;
        } else if (phase == Phase.PAUSED) {
            endTime = System.currentTimeMillis() + pausedRemainingMs;
            phase = Phase.RUNNING;
        }
    }

    public static void cancel() {
        participants.clear();
        winner = null;
        phase = Phase.SETUP;
    }

    public static void reset() {
        participants.clear();
        winner = null;
        phase = Phase.SETUP;
    }

    public static void draw(MinecraftClient c) {
        if (phase != Phase.RUNNING && phase != Phase.PAUSED) return;
        phase = Phase.ENDED;
        if (participants.isEmpty()) {
            winner = null;
            AuctionState.sendChat(c, fill(AuctionConfig.get().messages.gaNoParticipants, c));
        } else {
            winner = participants.get(RANDOM.nextInt(participants.size()));
            AuctionState.sendChat(c, fill(AuctionConfig.get().messages.gaWinner, c, "{player}", winner));
            info(c, "Gewinner: " + winner + " - gib ihm: " + AuctionState.itemLabel(item), Formatting.GREEN);
        }
    }

    public static void advertise(MinecraftClient c) {
        if (phase == Phase.RUNNING) AuctionState.sendChat(c, fill(AuctionConfig.get().messages.gaAdvertise, c));
    }

    public static void tick(MinecraftClient c) {
        if (phase != Phase.RUNNING || c.player == null) return;
        if (System.currentTimeMillis() >= endTime) {
            draw(c);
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
                info(c, "WARNUNG: Das Giveaway-Item ist nicht mehr in deinem Inventar!", Formatting.RED);
            } else if (has) {
                missingWarned = false;
            }
        }
    }

    // ---------- Teilnehmer ----------

    private static List<Pattern> patterns() {
        List<String> src = AuctionConfig.get().whisperPatterns;
        int h = src.hashCode();
        if (h != compiledHash) {
            compiled = new ArrayList<>();
            for (String p : src) {
                try {
                    compiled.add(Pattern.compile(p));
                } catch (Exception e) {
                    AaronsAuktionsClient.LOGGER.error("Ungueltiges Giveaway-Muster: {}", p, e);
                }
            }
            compiledHash = h;
        }
        return compiled;
    }

    public static void onMessage(MinecraftClient c, String text) {
        if (phase != Phase.RUNNING || text == null) return;
        for (Pattern p : patterns()) {
            Matcher m = p.matcher(text);
            if (!m.find()) continue;
            String player, msg;
            try {
                player = m.group("player");
                msg = m.group("message");
            } catch (Exception e) {
                continue;
            }
            if (player == null || msg == null) continue;
            if (msg.trim().equalsIgnoreCase(word)) join(c, player);
            return;
        }
    }

    public static void join(MinecraftClient c, String player) {
        if (phase != Phase.RUNNING) return;
        if (c.player != null && player.equalsIgnoreCase(AuctionState.myName(c))) return;
        for (String p : participants) {
            if (p.equalsIgnoreCase(player)) return;
        }
        participants.add(player);
        info(c, player + " ist dabei (" + participants.size() + ")", Formatting.GRAY);
    }

    /** /aarons testjoin <name> (zum Testen ohne echte Nachricht) */
    public static LiteralArgumentBuilder<FabricClientCommandSource> command() {
        return ClientCommandManager.literal("testjoin")
                .then(ClientCommandManager.argument("name", StringArgumentType.word())
                        .executes(ctx -> {
                            join(MinecraftClient.getInstance(), StringArgumentType.getString(ctx, "name"));
                            return 1;
                        }));
    }
}
