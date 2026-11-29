package com.colbycraft.client.mixin;

import com.colbycraft.client.HealthLabels;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void colbycraft$extractLabels(Entity entity, EntityRenderState state, float partialTicks, CallbackInfo ci) {
		HealthLabels.extract(entity, state, partialTicks);
	}

	@Inject(method = "submit", at = @At("TAIL"))
	private void colbycraft$submitLabels(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
		HealthLabels.submit(state, poseStack, collector, camera);
	}
}
