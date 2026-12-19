package de.aaron.auktion.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Einstellungen aus config/aarons_auktions_client.json (wird beim ersten Start erzeugt). */
public final class AuctionConfig {
    /** Regex-Muster fuer eingehende /pay-Nachrichten. Benoetigt die Gruppen "player" und "amount". */
    public List<String> paymentPatterns = new ArrayList<>(List.of(
            "(?i)(?<player>\\w{3,16}) (?:hat dir|sent you|paid you|gave you)\\s*\\$?(?<amount>[\\d.,]+\\s?[kmb]?)",
            "(?i)(?:you received|du hast|du erhältst|du hast erhalten)\\s*\\$?(?<amount>[\\d.,]+[kmb]?)\\s*(?:von|from)\\s*(?<player>\\w{3,16})",
            "(?i)\\$?(?<amount>[\\d.,]+[kmb]?)\\s*(?:received )?(?:von|from)\\s*(?<player>\\w{3,16})"
    ));
    public String currencySymbol = "$";
    public int antiSnipeWindowSeconds = 3;
    public int minSeconds = 10;
    public int maxMinutes = 1440;
    public boolean announceNewBids = true;
    public Messages messages = new Messages();

    public static class Messages {
        public String start = "Auktion gestartet! Item: {item} | Startgebot: {start} | Dauer: {time} | Bieten mit: /pay {me} <Betrag>";
        public String newBid = "Neues Höchstgebot von {player}: {amount}! Nächstes Gebot ab {next} | /pay {me} <Betrag>";
        public String extended = "Anti-Snipe: +{ext} Sekunden! Noch {time}.";
        public String end = "Auktion beendet! Gewinner: {player} mit {amount} für {item}.";
        public String endNoBids = "Auktion beendet - kein Gebot für {item}.";
        public String advertise = "Auktion läuft: {item} | Aktuell: {current} | Noch {time} | /pay {me} <Betrag>";
    }

    private transient List<Pattern> compiled;
    private static AuctionConfig instance;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static synchronized AuctionConfig get() {
        if (instance == null) instance = load();
        return instance;
    }

    public synchronized List<Pattern> patterns() {
        if (compiled == null) {
            compiled = new ArrayList<>();
            for (String p : paymentPatterns) {
                try {
                    compiled.add(Pattern.compile(p));
                } catch (Exception e) {
                    AaronsAuktionsClient.LOGGER.error("Ungueltiges Muster in der Config: {}", p, e);
                }
            }
        }
        return compiled;
    }

    private static AuctionConfig load() {
        Path f = FabricLoader.getInstance().getConfigDir().resolve("aarons_auktions_client.json");
        AuctionConfig cfg = new AuctionConfig();
        try {
            if (Files.exists(f)) {
                AuctionConfig read = GSON.fromJson(Files.readString(f), AuctionConfig.class);
                if (read != null) {
                    cfg = read;
                    if (cfg.messages == null) cfg.messages = new Messages();
                    if (cfg.paymentPatterns == null) cfg.paymentPatterns = new AuctionConfig().paymentPatterns;
                }
            }
            Files.writeString(f, GSON.toJson(cfg));
        } catch (Exception e) {
            AaronsAuktionsClient.LOGGER.error("Konnte Config nicht lesen/schreiben", e);
        }
        return cfg;
    }
}
