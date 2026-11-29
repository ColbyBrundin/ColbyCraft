package com.colbycraft.test.client;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;

/**
 * Client tests. They open a world and take screenshots (saved under
 * build/run/clientGameTest/screenshots) that are checked by eye. Nothing here
 * asserts on pixels.
 */
public class ClientScreenshotTests implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			var server = world.getServer();
			server.runCommand("time set noon");
			server.runCommand("weather clear");
			server.runCommand("gamerule doDaylightCycle false");
			server.runCommand("item replace entity @a armor.head with colbycraft:warden_helmet");
			server.runCommand("item replace entity @a hotbar.0 with colbycraft:warden_heart");
			server.runCommand("item replace entity @a hotbar.1 with colbycraft:warden_helmet");
			server.runCommand("item replace entity @a hotbar.2 with minecraft:shield");
			server.runCommand("item replace entity @a weapon.offhand with minecraft:shield");
			context.waitTicks(20);
			context.takeScreenshot("colbycraft-first-person-shield");

			// Third person, from the front, to see the worn helmet.
			context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			context.waitTicks(10);
			context.takeScreenshot("colbycraft-warden-helmet-worn");
			context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));

			// Inventory: item icons and the worn helmet on the player model.
			context.getInput().pressKey(options -> options.keyInventory);
			context.waitTicks(10);
			context.takeScreenshot("colbycraft-inventory");
			context.getInput().pressKey(options -> options.keyInventory);
			context.waitTicks(5);
		}
	}
}
