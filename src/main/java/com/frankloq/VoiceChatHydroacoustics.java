package com.frankloq;

import com.frankloq.client.ClientAudioHandler;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;

public class VoiceChatHydroacoustics implements VoicechatPlugin {

	@Override
	public String getPluginId() {
		return "hydroacoustics";
	}

	@Override
	public void initialize(VoicechatApi api) {
		System.out.println("Voice Chat Hydroacoustics Initialized!");
	}

	@Override
	public void registerEvents(EventRegistration registration) {
		// Only load the audio interception if we are running on a client.
		// If this runs on a dedicated server, it gracefully skips it without crashing.
		if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT) {
			ClientAudioHandler.register(registration);
		}
	}
}