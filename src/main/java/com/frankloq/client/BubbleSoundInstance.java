package com.frankloq.client;

import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.random.Random;

import java.util.UUID;

public class BubbleSoundInstance extends MovingSoundInstance {
    private final PlayerEntity player;
    private final UUID playerUuid;
    private final int stopDelayMs;

    // Fade out variables
    private boolean isFading = false;
    private int fadeTicks = 0;
    // 10 ticks equals 0.5 seconds of fade-out time. Adjust value to make the fade longer or shorter
    private final int MAX_FADE_TICKS = 10;

    public BubbleSoundInstance(PlayerEntity player, UUID playerUuid, int stopDelayMs) {
        super(HydroacousticsClient.CUSTOM_BUBBLES_EVENT, SoundCategory.PLAYERS, Random.create());
        this.player = player;
        this.playerUuid = playerUuid;
        this.stopDelayMs = stopDelayMs;

        this.repeat = true;
        this.repeatDelay = 0;

        // Start at the tunable command volume
        this.volume = HydroacousticsClient.config.bubbleVolume;
        this.pitch = 0.8f + (this.random.nextFloat() * 0.4f);

        this.x = player.getX();
        this.y = player.getY() + 1.5;
        this.z = player.getZ();
    }

    @Override
    public void tick() {
        // Stop playing immediately if they leave the game or exit the water entirely
        if (this.player == null || this.player.isRemoved() || !this.player.isSubmergedInWater()) {
            this.setDone();
            return;
        }

        // Glue the sound to the player's head
        this.x = this.player.getX();
        this.y = this.player.getY() + 1.5;
        this.z = this.player.getZ();

        // Check our stopwatch to see if they are currently speaking
        long lastPacketTime = ClientAudioHandler.getLastSpokeTime(this.playerUuid);
        boolean isTalking = (System.currentTimeMillis() - lastPacketTime) <= stopDelayMs;

        if (isTalking) {
            // If they are talking, ensure we are not fading and volume is at the max target
            this.isFading = false;
            this.fadeTicks = 0;
            this.volume = HydroacousticsClient.config.bubbleVolume;
        } else {
            // They stopped talking. Trigger the fade-out phase
            this.isFading = true;
        }

        // Process the fade
        if (this.isFading) {
            this.fadeTicks++;

            // Calculate a ratio from 1.0 down to 0.0 based on how many ticks have passed
            float fadeRatio = 1.0f - ((float) this.fadeTicks / MAX_FADE_TICKS);

            if (fadeRatio <= 0.0f) {
                // The fade is complete. Safely kill the sound.
                this.volume = 0.0f;
                this.setDone();
            } else {
                // Smoothly lower the volume from our target volume down to zero
                this.volume = HydroacousticsClient.config.bubbleVolume * fadeRatio;
            }
        }
    }
}