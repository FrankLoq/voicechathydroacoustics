package com.frankloq;

import com.frankloq.util.HydroConfig;
import com.mojang.brigadier.arguments.FloatArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class Hydroacoustics implements ModInitializer {

    // The channel that the server and clients will use to talk to each other
    public static final Identifier SYNC_PACKET_ID = new Identifier("hydroacoustics", "sync_config");

    // The server's own master configuration
    public static HydroConfig serverConfig;

    @Override
    public void onInitialize() {
        // Load the server master config
        serverConfig = HydroConfig.load("server_master");
        System.out.println("[Hydroacoustics] Server-side initialized!");

        // When a player logs in, send them the master config immediately
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            sendSyncPacket(handler.player);
        });

        // Register server commands (requires op/permission level 2)
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(CommandManager.literal("hydro")
                    .requires(source -> source.hasPermissionLevel(2))

                    .then(CommandManager.literal("mufflingStrength").then(CommandManager.argument("val", FloatArgumentType.floatArg(0.001f, 1.0f))
                            .executes(c -> updateAndSync(c.getSource(), "Muffling", FloatArgumentType.getFloat(c, "val"), 1))))

                    .then(CommandManager.literal("voiceVolume").then(CommandManager.argument("val", FloatArgumentType.floatArg(0.0f, 10.0f))
                            .executes(c -> updateAndSync(c.getSource(), "Voice Volume", FloatArgumentType.getFloat(c, "val"), 2))))

                    .then(CommandManager.literal("garglingEffect").then(CommandManager.argument("val", FloatArgumentType.floatArg(0.0f, 1.0f))
                            .executes(c -> updateAndSync(c.getSource(), "Gargle", FloatArgumentType.getFloat(c, "val"), 3))))

                    .then(CommandManager.literal("bubblingSound").then(CommandManager.argument("val", FloatArgumentType.floatArg(0.0f, 2.0f))
                            .executes(c -> updateAndSync(c.getSource(), "Bubble Vol", FloatArgumentType.getFloat(c, "val"), 4))))

                    .then(CommandManager.literal("voiceDistance").then(CommandManager.argument("val", FloatArgumentType.floatArg(1.0f, 100.0f))
                            .executes(c -> updateAndSync(c.getSource(), "Distance", FloatArgumentType.getFloat(c, "val"), 5))))

                    .then(CommandManager.literal("defaultValues")
                            .executes(context -> {
                                serverConfig.reset();
                                syncAllPlayers(context.getSource());
                                context.getSource().sendFeedback(() -> Text.literal("§b[Hydroacoustics] §fServer values reset to default!"), false);
                                return 1;
                            }))
            );
        });
    }

    // Helper method to update the server config and alert all players
    private int updateAndSync(ServerCommandSource source, String name, float val, int type) {
        if (type == 1) serverConfig.targetAlpha = val;
        if (type == 2) serverConfig.targetGain = val;
        if (type == 3) serverConfig.targetGargle = val;
        if (type == 4) serverConfig.bubbleVolume = val;
        if (type == 5) serverConfig.voiceDistance = val;

        serverConfig.save();
        syncAllPlayers(source);

        source.sendFeedback(() -> Text.literal("§b[Hydroacoustics] §fGlobal " + name + " set to: §a" + val), false);
        return 1;
    }

    // Helper method to loop through every player online and send them the packet
    private void syncAllPlayers(ServerCommandSource source) {
        for (ServerPlayerEntity player : source.getServer().getPlayerManager().getPlayerList()) {
            sendSyncPacket(player);
        }
    }

    // Packages the 5 variables into a byte buffer and fires it.
    private void sendSyncPacket(ServerPlayerEntity player) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeFloat(serverConfig.targetAlpha);
        buf.writeFloat(serverConfig.targetGain);
        buf.writeFloat(serverConfig.targetGargle);
        buf.writeFloat(serverConfig.bubbleVolume);
        buf.writeFloat(serverConfig.voiceDistance);

        ServerPlayNetworking.send(player, SYNC_PACKET_ID, buf);
    }
}