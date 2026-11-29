package com.colbycraft.client;

import com.colbycraft.mobs.PetRules;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Floating labels, drawn by the client. The Paper plugin used invisible armor
 * stands and text displays for these.
 * <ul>
 * <li>Tamed pets always show "current/max" health above them.</li>
 * <li>Hostile mobs and untamed animals show it only while you look straight
 *     at them (within 40 blocks, with a clear line of sight).</li>
 * <li>A wolf wearing armor shows the armor's remaining/max durability above
 *     that, smaller and in aqua.</li>
 * <li>Every cat shows its lives remaining in gold ("9 lives", "1 life").</li>
 * </ul>
 */
public final class HealthLabels {
	private HealthLabels() {
	}

	public record Line(Component text, float scale) {
	}

	public record Labels(List<Line> lines, Vec3 attachment) {
	}

	public static final RenderStateDataKey<Labels> KEY = RenderStateDataKey.create(() -> "colbycraft:labels");

	static final double LOOK_RANGE = 40.0;
	static final double MAX_LABEL_DISTANCE_SQ = 64.0 * 64.0;
	static final float LINE_HEIGHT = 9.0F * 1.15F * 0.025F;
	static final float ARMOR_SCALE = 0.65F;

	private static int lookedAtId = Integer.MIN_VALUE;

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(HealthLabels::updateLookedAt);
	}

	private static void updateLookedAt(Minecraft mc) {
		lookedAtId = Integer.MIN_VALUE;
		if (mc.player == null || mc.level == null) {
			return;
		}
		Vec3 eye = mc.player.getEyePosition();
		Vec3 end = eye.add(mc.player.getLookAngle().scale(LOOK_RANGE));
		AABB box = mc.player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0);
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(mc.player, eye, end, box,
			e -> e instanceof LivingEntity && !e.isSpectator() && e.isPickable(), LOOK_RANGE * LOOK_RANGE);
		if (hit != null && mc.player.hasLineOfSight(hit.getEntity())) {
			lookedAtId = hit.getEntity().getId();
		}
	}

	/** Called while extracting an entity's render state: works out its label lines. */
	public static void extract(Entity entity, EntityRenderState state, float partialTicks) {
		state.setData(KEY, null);
		if (!(entity instanceof LivingEntity living) || !living.isAlive() || living.isInvisible()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || living.distanceToSqr(mc.player) > MAX_LABEL_DISTANCE_SQ || living == mc.player) {
			return;
		}
		List<Line> lines = new ArrayList<>();
		boolean tamed = living instanceof OwnableEntity own && own.getOwnerReference() != null;
		boolean lookable = living instanceof Enemy || (living instanceof Animal && !tamed);
		if (tamed || (lookable && living.getId() == lookedAtId)) {
			lines.add(new Line(Component.literal(healthText(living)), 1.0F));
		}
		if (living instanceof Wolf wolf) {
			ItemStack armor = wolf.getItemBySlot(EquipmentSlot.BODY);
			if (armor.is(Items.WOLF_ARMOR) && armor.isDamageableItem()) {
				int max = armor.getMaxDamage();
				lines.add(new Line(Component.literal((max - armor.getDamageValue()) + "/" + max).withStyle(ChatFormatting.AQUA), ARMOR_SCALE));
			}
		}
		if (living instanceof Cat cat) {
			int lives = cat.getAttachedOrElse(PetRules.LIVES, PetRules.CAT_LIVES);
			lines.add(new Line(Component.literal(lives == 1 ? "1 life" : lives + " lives").withStyle(ChatFormatting.GOLD), 1.0F));
		}
		if (lines.isEmpty()) {
			return;
		}
		Vec3 attachment = living.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, living.getYRot(partialTicks));
		if (attachment != null) {
			state.setData(KEY, new Labels(lines, attachment));
		}
	}

	static String healthText(LivingEntity living) {
		int current = (int) Math.ceil(living.getHealth());
		int max = (int) Math.round(living.getMaxHealth());
		return current + "/" + max;
	}

	/** Draws the lines above whatever name tag vanilla drew. */
	public static void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		Labels labels = state.getData(KEY);
		if (labels == null) {
			return;
		}
		Vec3 a = labels.attachment();
		poseStack.pushPose();
		int vanillaLines = (state.nameTag != null ? 1 : 0) + (state.scoreText != null ? 1 : 0);
		poseStack.translate(0.0F, LINE_HEIGHT * vanillaLines, 0.0F);
		for (Line line : labels.lines()) {
			poseStack.pushPose();
			if (line.scale() != 1.0F) {
				// Scale about the label's own anchor, so it shrinks in place.
				poseStack.translate(a.x, a.y + 0.5, a.z);
				poseStack.scale(line.scale(), line.scale(), line.scale());
				poseStack.translate(-a.x, -(a.y + 0.5), -a.z);
			}
			collector.submitNameTag(poseStack, a, 0, line.text(), true, state.lightCoords, camera);
			poseStack.popPose();
			poseStack.translate(0.0F, LINE_HEIGHT * line.scale(), 0.0F);
		}
		poseStack.popPose();
	}
}
