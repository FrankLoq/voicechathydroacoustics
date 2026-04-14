package com.frankloq.client;

import com.frankloq.util.AudioFilter;
import de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ClientAudioHandler {

    private static final ConcurrentHashMap<UUID, AudioFilter> playerFilters = new ConcurrentHashMap<>();

    // Tracks the exact millisecond we last received an audio packet
    private static final ConcurrentHashMap<UUID, Long> lastSpokeTime = new ConcurrentHashMap<>();

    // Tracks currently playing sounds so we don't layer them
    private static final ConcurrentHashMap<UUID, BubbleSoundInstance> activeBubbleSounds = new ConcurrentHashMap<>();

    // Stop the bubbles sound after 100 milliseconds
    public static final int BUBBLE_STOP_DELAY_MS = 100;

    // Allows the SoundInstance to read the stopwatch
    public static long getLastSpokeTime(UUID uuid) {
        return lastSpokeTime.getOrDefault(uuid, 0L);
    }

    public static void register(EventRegistration registration) {
        registration.registerEvent(ClientReceiveSoundEvent.EntitySound.class, event -> {
            processAudio(event.getId(), event.getRawAudio());
        });
        registration.registerEvent(ClientReceiveSoundEvent.LocationalSound.class, event -> {
            processAudio(event.getId(), event.getRawAudio());
        });
    }

    private static void processAudio(UUID speakerUuid, short[] rawAudio) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return;

        boolean listenerUnderwater = client.player.isSubmergedInWater();
        boolean speakerUnderwater = false;
        double distance = 0.0;

        PlayerEntity speaker = client.world.getPlayerByUuid(speakerUuid);
        if (speaker == null && speakerUuid.equals(client.player.getUuid())) {
            speaker = client.player;
        }

        if (speaker != null) {
            speakerUnderwater = speaker.isSubmergedInWater();
            distance = client.player.distanceTo(speaker);
        }

        // Base surface targets
        float targetAlpha = 1.0f;
        float targetGain = 1.0f;
        float targetGargle = 0.0f;
        boolean shouldPlayBubbles = false;

        // Apply underwater effects if anyone is in the water
        if (listenerUnderwater || speakerUnderwater) {
            // Both scenarios get heavily muffled
            targetAlpha = HydroacousticsClient.config.targetAlpha;

            // Dynamic distance falloff
            float baseGain = HydroacousticsClient.config.targetGain;
            float maxDist = HydroacousticsClient.config.voiceDistance;
            float distanceMultiplier = 1.0f;

            if (distance > 0.1) {
                distanceMultiplier = 1.0f - ((float) distance / maxDist);
                if (distanceMultiplier < 0.0f) {
                    distanceMultiplier = 0.0f;
                }
                distanceMultiplier = distanceMultiplier * distanceMultiplier;
            }
            targetGain = baseGain * distanceMultiplier;

            // Differentiate who is in the water
            if (speakerUnderwater) {
                // The person talking is underwater, turn on the gargle and bubbles.
                targetGargle = HydroacousticsClient.config.targetGargle;
                shouldPlayBubbles = true;
            } else {
                // The speaker is on land, but listener is underwater.
                // Keep gargle at 0.0f and shouldPlayBubbles false.
                targetGargle = 0.0f;
                shouldPlayBubbles = false;
            }
        }

        // Handle the bubble sound instance
        if (shouldPlayBubbles) {
            lastSpokeTime.put(speakerUuid, System.currentTimeMillis());
            if (speaker != null) {
                BubbleSoundInstance currentSound = activeBubbleSounds.get(speakerUuid);
                if (currentSound == null || currentSound.isDone()) {
                    final PlayerEntity finalSpeaker = speaker;
                    client.execute(() -> {
                        BubbleSoundInstance checkSound = activeBubbleSounds.get(speakerUuid);
                        if (checkSound == null || checkSound.isDone()) {
                            BubbleSoundInstance newSound = new BubbleSoundInstance(finalSpeaker, speakerUuid, BUBBLE_STOP_DELAY_MS);
                            activeBubbleSounds.put(speakerUuid, newSound);
                            client.getSoundManager().play(newSound);
                        }
                    });
                }
            }
        }

        // Apply the lerping Math
        AudioFilter filter = playerFilters.computeIfAbsent(speakerUuid, k -> new AudioFilter());
        boolean isFullySurfaceLevel = filter.applyLerpedFilter(rawAudio, targetAlpha, targetGain, targetGargle);

        // Cleanup
        if (!listenerUnderwater && !speakerUnderwater && isFullySurfaceLevel) {
            filter.reset();
        }
    }
}