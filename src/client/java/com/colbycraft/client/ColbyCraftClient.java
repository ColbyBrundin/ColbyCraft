package com.colbycraft.client;

import net.fabricmc.api.ClientModInitializer;

public class ColbyCraftClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		WardenGlowClient.register();
		HealthLabels.register();
	}
}
