package com.colbycraft.test.client;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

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
			server.runCommand("gamerule advance_time false");
			server.runCommand("gamerule spawn_mobs false");
			server.runCommand("difficulty peaceful");
			server.runCommand("item replace entity @a armor.head with colbycraft:warden_helmet");
			server.runCommand("item replace entity @a hotbar.0 with colbycraft:warden_heart");
			server.runCommand("item replace entity @a hotbar.1 with colbycraft:warden_helmet");
			server.runCommand("item replace entity @a weapon.offhand with minecraft:shield");
			context.waitTicks(20);
			context.takeScreenshot("colbycraft-first-person-shield");

			context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			context.waitTicks(10);
			context.takeScreenshot("colbycraft-warden-helmet-worn");
			context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));

			context.getInput().pressKey(options -> options.keyInventory);
			context.waitTicks(10);
			context.takeScreenshot("colbycraft-inventory");
			context.getInput().pressKey(options -> options.keyInventory);
			context.waitTicks(5);

			// Labels: a tamed wolf in Sharper Fangs armor, a cat, and a zombie in view.
			server.runCommand("difficulty normal");
			server.runOnServer(s -> {
				ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
				ServerLevel level = (ServerLevel) player.level();
				player.snapTo(player.getX(), player.getY(), player.getZ(), 0.0F, 10.0F);
				var look = player.getLookAngle();
				Wolf wolf = EntityTypes.WOLF.create(level, EntitySpawnReason.COMMAND);
				wolf.snapTo(player.getX() + look.x * 4 - 1.5, player.getY(), player.getZ() + look.z * 4, 180.0F, 0.0F);
				wolf.setNoAi(true);
				wolf.tame(player);
				ItemStack armor = new ItemStack(Items.WOLF_ARMOR);
				armor.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
					.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, Identifier.parse("colbycraft:sharper_fangs"))), 1);
				armor.setDamageValue(30);
				wolf.setItemSlot(EquipmentSlot.BODY, armor);
				level.addFreshEntity(wolf);
				Cat cat = EntityTypes.CAT.create(level, EntitySpawnReason.COMMAND);
				cat.snapTo(player.getX() + look.x * 4 + 1.5, player.getY(), player.getZ() + look.z * 4, 180.0F, 0.0F);
				cat.setNoAi(true);
				level.addFreshEntity(cat);
				Zombie zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
				zombie.snapTo(player.getX() + look.x * 9, player.getY(), player.getZ() + look.z * 9, 180.0F, 0.0F);
				zombie.setNoAi(true);
				zombie.setPersistenceRequired();
				level.addFreshEntity(zombie);
			});
			context.waitTicks(20);
			context.runOnClient(mc -> {
				var z = mc.level.getEntitiesOfClass(Zombie.class, mc.player.getBoundingBox().inflate(20)).getFirst();
				mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, z.getEyePosition());
			});
			context.waitTicks(10);
			context.takeScreenshot("colbycraft-labels");
		}
	}
}
