package de.aaron.auktion.client;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Blendet nervige Chat-Werbung aus. Filterliste steht in der Config (adBlockWords). */
public final class AdBlocker {
    private static final ArrayDeque<String> RECENT = new ArrayDeque<>();
    private static final Map<String, Pattern> REGEX_CACHE = new HashMap<>();
    private static int blockedCount = 0;

    // Automatische Erkennung von "Werbung" (Gross/Kleinschreibung egal)
    private static final Pattern STREAMING = Pattern.compile(
            "(twitch(\\.tv)?|youtube|youtu\\.be|kick\\.com|tiktok|instagram|live auf|live on|live bei|live ab|ist live|is live|"
                    + "going live|geht live|streamt|streaming|stream l[aä]uft|folge uns|folgt uns|follow (us|me)|abonnier|subscribe|"
                    + "\\bwerbung\\b|\\[ad\\]|sponsor)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern LINKS = Pattern.compile(
            "(https?://|www\\.|discord\\.gg|\\bdiscord\\b|\\b[a-z0-9-]{2,}\\.(com|net|org|gg|de|tv|io|shop|store|me|eu)\\b|"
                    + "\\b(shop|store|sale|rabatt|gutschein|coupon|promo|spende|spenden|donate|giveaway|gewinnspiel|vote|kostenlos|gratis)\\b|"
                    + "(hol dir|kauf(e)? jetzt|jetzt kaufen|bestelle|nutze den code|use code|mit dem code|tritt (uns )?bei|join us)|"
                    + "\\d+\\s?% ?(off|rabatt))",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern TRADE = Pattern.compile(
            "(\\b(wts|wtb|wtt)\\b|\\bverkaufe\\b|\\bankauf\\b|\\bzu verkaufen\\b|\\btausche\\b)",
            Pattern.CASE_INSENSITIVE);

    // Spam-Erkennung: dieselbe lange Nachricht mehrmals in kurzer Zeit (Auto-Broadcasts)
    private static final Map<String, ArrayDeque<Long>> REPEATS = new HashMap<>();
    private static final long REPEAT_WINDOW_MS = 15 * 60 * 1000L;
    private static final int REPEAT_LIMIT = 3;
    private static final int REPEAT_MIN_LENGTH = 25;

    private AdBlocker() {
    }

    public static void register() {
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) ->
                overlay || !shouldBlock(message.getString()));
        ClientReceiveMessageEvents.ALLOW_CHAT.register((message, signed, sender, params, time) ->
                !shouldBlock(message.getString()));
    }

    private static boolean shouldBlock(String text) {
        AuctionConfig cfg = AuctionConfig.get();
        if (text == null || text.isBlank()) return false;

        // Eigene Nachrichten (Auktions-Ansagen, Werbung) nie blockieren
        MinecraftClient mc = MinecraftClient.getInstance();
        String me = AuctionState.myName(mc);
        if (me != null && !me.isEmpty() && text.toLowerCase(Locale.ROOT).contains(me.toLowerCase(Locale.ROOT))) {
            return false;
        }

        if (GiveawayState.looksLikeJoin(text)) return false;

        if (cfg.adBlockEnabled && !isPayment(cfg, text)) {
            boolean hit = STREAMING.matcher(text).find()
                    || LINKS.matcher(text).find()
                    || TRADE.matcher(text).find()
                    || isRepeatedSpam(text);
            if (!hit && cfg.adBlockWords != null) {
                String low = text.toLowerCase(Locale.ROOT);
                for (String w : cfg.adBlockWords) {
                    if (matches(w, text, low)) {
                        hit = true;
                        break;
                    }
                }
            }
            if (hit) {
                blockedCount++;
                return true;
            }
        }

        synchronized (RECENT) {
            RECENT.addFirst(text);
            while (RECENT.size() > 20) RECENT.removeLast();
        }
        return false;
    }

    /** Dieselbe (lange) Nachricht taucht in kurzer Zeit mehrfach auf: typisch fuer Auto-Werbung. */
    private static boolean isRepeatedSpam(String text) {
        if (text.length() < REPEAT_MIN_LENGTH) return false;
        String key = text.toLowerCase(Locale.ROOT).replaceAll("[0-9\\s]+", " ").trim();
        long now = System.currentTimeMillis();
        if (REPEATS.size() > 300) REPEATS.clear();
        ArrayDeque<Long> times = REPEATS.computeIfAbsent(key, k -> new ArrayDeque<>());
        while (!times.isEmpty() && now - times.peekFirst() > REPEAT_WINDOW_MS) times.removeFirst();
        times.addLast(now);
        return times.size() >= REPEAT_LIMIT;
    }

    /** Zahlungsnachrichten (/pay) werden nie ausgeblendet. */
    private static boolean isPayment(AuctionConfig cfg, String text) {
        for (Pattern p : cfg.patterns()) {
            if (p.matcher(text).find()) return true;
        }
        return false;
    }

    public static int blocked() {
        return blockedCount;
    }

    /** Blockiert die zuletzt angezeigte Nachricht kuenftig. Gibt den Text zurueck oder null. */
    public static String blockLast() {
        String last;
        synchronized (RECENT) {
            last = RECENT.peekFirst();
        }
        if (last == null) return null;
        AuctionConfig.get().adBlockWords.add(last);
        AuctionConfig.save();
        return last;
    }

    private static boolean matches(String word, String text, String low) {
        if (word == null || word.isBlank()) return false;
        if (word.regionMatches(true, 0, "re:", 0, 3)) {
            String regex = word.substring(3);
            Pattern p = REGEX_CACHE.computeIfAbsent(regex, r -> {
                try {
                    return Pattern.compile(r, Pattern.CASE_INSENSITIVE);
                } catch (Exception e) {
                    return null;
                }
            });
            return p != null && p.matcher(text).find();
        }
        return low.contains(word.toLowerCase(Locale.ROOT));
    }

    // ---------------- Befehle: /aarons adblock ... ----------------

    public static LiteralArgumentBuilder<FabricClientCommandSource> command() {
        return ClientCommandManager.literal("adblock")
                .executes(ctx -> {
                    AuctionConfig c = AuctionConfig.get();
                    say(ctx.getSource(), "Adblock ist " + (c.adBlockEnabled ? "AN" : "AUS")
                            + " | Filter: " + c.adBlockWords.size() + " | Blockiert: " + blockedCount);
                    say(ctx.getSource(), "Befehle: on, off, list, add <text>, last, remove <nr>");
                    return 1;
                })
                .then(ClientCommandManager.literal("on").executes(ctx -> {
                    AuctionConfig.get().adBlockEnabled = true;
                    AuctionConfig.save();
                    say(ctx.getSource(), "Adblock eingeschaltet.");
                    return 1;
                }))
                .then(ClientCommandManager.literal("off").executes(ctx -> {
                    AuctionConfig.get().adBlockEnabled = false;
                    AuctionConfig.save();
                    say(ctx.getSource(), "Adblock ausgeschaltet.");
                    return 1;
                }))
                .then(ClientCommandManager.literal("list").executes(ctx -> {
                    var words = AuctionConfig.get().adBlockWords;
                    if (words.isEmpty()) say(ctx.getSource(), "Noch keine Filter. Mit /aarons adblock add <text> oder last hinzufuegen.");
                    for (int i = 0; i < words.size(); i++) say(ctx.getSource(), (i + 1) + ": " + words.get(i));
                    return 1;
                }))
                .then(ClientCommandManager.literal("add")
                        .then(ClientCommandManager.argument("text", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    String t = StringArgumentType.getString(ctx, "text").trim();
                                    AuctionConfig.get().adBlockWords.add(t);
                                    AuctionConfig.save();
                                    say(ctx.getSource(), "Filter hinzugefuegt: " + t);
                                    return 1;
                                })))
                .then(ClientCommandManager.literal("last").executes(ctx -> {
                    String last = blockLast();
                    if (last == null) {
                        say(ctx.getSource(), "Es gibt noch keine Nachricht zum Blockieren.");
                        return 0;
                    }
                    say(ctx.getSource(), "Blockiert ab jetzt: " + last);
                    return 1;
                }))
                .then(ClientCommandManager.literal("remove")
                        .then(ClientCommandManager.argument("nr", IntegerArgumentType.integer(1))
                                .executes(ctx -> {
                                    var words = AuctionConfig.get().adBlockWords;
                                    int nr = IntegerArgumentType.getInteger(ctx, "nr");
                                    if (nr > words.size()) {
                                        say(ctx.getSource(), "Diese Nummer gibt es nicht.");
                                        return 0;
                                    }
                                    String removed = words.remove(nr - 1);
                                    AuctionConfig.save();
                                    say(ctx.getSource(), "Filter entfernt: " + removed);
                                    return 1;
                                })));
    }

    private static void say(FabricClientCommandSource src, String msg) {
        src.sendFeedback(Text.literal("[Adblock] " + msg));
    }
}
