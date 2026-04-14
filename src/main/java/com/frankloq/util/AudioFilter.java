package com.frankloq.util;

public class AudioFilter {

    private float previousSample1 = 0.0f;
    private float previousSample2 = 0.0f;
    private float lfoPhase = 0.0f;

    // These track the live state of the filter
    private float currentAlpha = 1.0f;    // 1.0 = No muffling
    private float currentGain = 1.0f;     // 1.0 = Normal volume
    private float currentGargle = 0.0f;   // 0.0 = No chopping

    public AudioFilter() {}

     // Applies the DSP filter while smoothly lerping the values over time.
     // Returns "true" if the filter has fully returned to normal surface levels.
    public boolean applyLerpedFilter(short[] audioData, float targetAlpha, float targetGain, float targetGargle) {

        // This factor controls the speed of the fade
        // At 48kHz, 0.0001f creates a silky smooth 0.3 second transition
        float lerpSpeed = 0.0001f;
        float lfoStep = (15.0f * 2.0f * (float) Math.PI) / 48000.0f;

        for (int i = 0; i < audioData.length; i++) {

            // Lerp the variables (Smoothly glide towards the target values)
            currentAlpha += (targetAlpha - currentAlpha) * lerpSpeed;
            currentGain += (targetGain - currentGain) * lerpSpeed;
            currentGargle += (targetGargle - currentGargle) * lerpSpeed;

            float currentSample = audioData[i];

            // Apply the chopping
            if (currentGargle > 0.001f) {
                lfoPhase += lfoStep;
                if (lfoPhase > Math.PI * 2) lfoPhase -= (float) (Math.PI * 2);
                float lfoValue = 1.0f - (currentGargle * 0.5f * (1.0f + (float) Math.sin(lfoPhase)));
                currentSample *= lfoValue;
            } else {
                lfoPhase = 0.0f;
            }

            // Apply the muffling
            previousSample1 = previousSample1 + currentAlpha * (currentSample - previousSample1);
            previousSample2 = previousSample2 + currentAlpha * (previousSample1 - previousSample2);

            // Apply gain and clipping protection
            float amplifiedSample = previousSample2 * currentGain;
            if (amplifiedSample > Short.MAX_VALUE) amplifiedSample = Short.MAX_VALUE;
            else if (amplifiedSample < Short.MIN_VALUE) amplifiedSample = Short.MIN_VALUE;

            audioData[i] = (short) amplifiedSample;
        }

        // Return true if we have completely faded back to normal, unmodified audio
        return Math.abs(currentAlpha - 1.0f) < 0.001f &&
                Math.abs(currentGain - 1.0f) < 0.001f &&
                Math.abs(currentGargle - 0.0f) < 0.001f;
    }

    public void reset() {
        this.previousSample1 = 0.0f;
        this.previousSample2 = 0.0f;
        this.lfoPhase = 0.0f;
        this.currentAlpha = 1.0f;
        this.currentGain = 1.0f;
        this.currentGargle = 0.0f;
    }
}