package de.aaron.auktion.client;

import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AaronsAuktionsClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("aarons_auktions");
    private static KeyBinding openKey;

    @Override
    public void onInitializeClient() {
        AuctionConfig.get();
        AdBlocker.register();
        AutoAd.register();
        GiveawayState.register();

        // Nur Systemnachrichten auswerten (Spieler-Chat ist faelschbar)
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) AuctionState.onSystemMessage(MinecraftClient.getInstance(), message.getString());
        });

        ClientTickEvents.END_CLIENT_TICK.register(AuctionState::tick);

        // Taste fuer das Menue (erscheint unter Optionen > Steuerung > Tastenbelegung, standardmaessig unbelegt)
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("aarons_auktions", "main"));
        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.aarons_auktions.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, category));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (openKey.wasPressed()) {
                if (mc.currentScreen == null) mc.setScreen(new HubScreen());
            }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("aarons")
                        .executes(ctx -> {
                            MinecraftClient mc = MinecraftClient.getInstance();
                            mc.send(() -> mc.setScreen(new HubScreen()));
                            return 1;
                        })
                        .then(AdBlocker.command())
                        .then(GiveawayState.command())
                        // Zum Testen ohne echte Zahlung: /aarons testpay <name> <betrag>
                        .then(ClientCommandManager.literal("testpay")
                                .then(ClientCommandManager.argument("name", StringArgumentType.word())
                                        .then(ClientCommandManager.argument("betrag", LongArgumentType.longArg(1))
                                                .executes(ctx -> {
                                                    AuctionState.onPayment(MinecraftClient.getInstance(),
                                                            StringArgumentType.getString(ctx, "name"),
                                                            LongArgumentType.getLong(ctx, "betrag"));
                                                    return 1;
                                                }))))));
    }
}
