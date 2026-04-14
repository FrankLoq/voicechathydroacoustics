package com.frankloq.client;

import com.frankloq.util.HydroConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

public class HydroacousticsClient implements ClientModInitializer {
    public static final Identifier BUBBLE_ID = new Identifier("hydroacoustics", "custom_bubbles");
    public static SoundEvent CUSTOM_BUBBLES_EVENT = SoundEvent.of(BUBBLE_ID);

    public static HydroConfig config;

    @Override
    public void onInitializeClient() {
        Registry.register(Registries.SOUND_EVENT, BUBBLE_ID, CUSTOM_BUBBLES_EVENT);

        // Connection event (load local config as backup)
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            String worldId = "unknown";
            if (client.getCurrentServerEntry() != null) {
                worldId = client.getCurrentServerEntry().address.replaceAll("[^a-zA-Z0-9]", "_");
            } else if (client.getServer() != null) {
                worldId = client.getServer().getSaveProperties().getLevelName().replaceAll("[^a-zA-Z0-9]", "_");
            }
            config = HydroConfig.load(worldId);
        });

        // Network receiver. Listen for the server's master config override
        ClientPlayNetworking.registerGlobalReceiver(new Identifier("hydroacoustics", "sync_config"), (client, handler, buf, responseSender) -> {
            // Read the 5 floats from the server exactly in the order they were written
            float serverAlpha = buf.readFloat();
            float serverGain = buf.readFloat();
            float serverGargle = buf.readFloat();
            float serverBubble = buf.readFloat();
            float serverDist = buf.readFloat();

            // Execute the update on the main client thread
            client.execute(() -> {
                config.targetAlpha = serverAlpha;
                config.targetGain = serverGain;
                config.targetGargle = serverGargle;
                config.bubbleVolume = serverBubble;
                config.voiceDistance = serverDist;
                config.save(); // Save the server's forced settings locally

            });
        });
    }
}