package de.aaron.auktion.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.ResourcePackManager;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Anti-Leak: Erze und Bedrock werden optisch durch Stein ersetzt.
 * Die Mod erzeugt die Ressourcenpakete selbst (Ordner resourcepacks) und schaltet sie ein/aus.
 * Die Texturen kommen aus deinem aktiven Texturepack, da nur auf die Vanilla-Modelle verwiesen wird.
 */
public final class AntiLeak {
    public static final String PACK = "Aarons-AntiLeak.zip";

    private AntiLeak() {
    }

    private static String id(String file) {
        return "file/" + file;
    }

    public static boolean isEnabled(MinecraftClient mc, String file) {
        return mc.getResourcePackManager().getEnabledIds().contains(id(file));
    }

    /** Schaltet das Paket um. Gibt "" bei Erfolg zurueck, sonst eine Fehlermeldung. */
    public static String toggle(MinecraftClient mc, String file) {
        try {
            ensureFile(file);
            ResourcePackManager mgr = mc.getResourcePackManager();
            mgr.scanPacks();
            String pid = id(file);
            if (mgr.getEnabledIds().contains(pid)) {
                mgr.disable(pid);
            } else if (!mgr.enable(pid)) {
                return "Paket nicht gefunden: " + file;
            }
            mc.options.refreshResourcePacks(mgr);
            return "";
        } catch (Exception e) {
            AaronsAuktionsClient.LOGGER.error("Anti-Leak konnte nicht umgeschaltet werden", e);
            return "Fehler: " + e.getMessage();
        }
    }

    private static void ensureFile(String file) throws Exception {
        Path dir = FabricLoader.getInstance().getGameDir().resolve("resourcepacks");
        Files.createDirectories(dir);
        Path zip = dir.resolve(file);
        if (Files.exists(zip)) return;

        Map<String, String> mapping = new LinkedHashMap<>();
        for (String n : new String[]{"coal", "iron", "copper", "gold", "redstone", "lapis", "diamond", "emerald"}) {
            mapping.put(n + "_ore", "stone");
            mapping.put("deepslate_" + n + "_ore", "deepslate");
        }
        mapping.put("nether_gold_ore", "netherrack");
        mapping.put("nether_quartz_ore", "netherrack");
        mapping.put("ancient_debris", "netherrack");
        mapping.put("gilded_blackstone", "blackstone");
        mapping.put("bedrock", "deepslate");
        String desc = "Aarons Anti-Leak: Erze und Bedrock sehen aus wie Stein";

        try (OutputStream os = Files.newOutputStream(zip); ZipOutputStream z = new ZipOutputStream(os)) {
            put(z, "pack.mcmeta", "{\"pack\":{\"description\":\"" + desc
                    + "\",\"pack_format\":75,\"min_format\":75,\"max_format\":75}}");
            for (Map.Entry<String, String> e : mapping.entrySet()) {
                String model = "minecraft:block/" + e.getValue();
                String json = e.getKey().endsWith("redstone_ore")
                        ? "{\"variants\":{\"lit=false\":{\"model\":\"" + model + "\"},\"lit=true\":{\"model\":\"" + model + "\"}}}"
                        : "{\"variants\":{\"\":{\"model\":\"" + model + "\"}}}";
                put(z, "assets/minecraft/blockstates/" + e.getKey() + ".json", json);
            }
        }
    }

    private static void put(ZipOutputStream z, String name, String content) throws Exception {
        z.putNextEntry(new ZipEntry(name));
        z.write(content.getBytes(StandardCharsets.UTF_8));
        z.closeEntry();
    }
}
