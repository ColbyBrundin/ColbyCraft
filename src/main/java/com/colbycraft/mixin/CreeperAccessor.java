package com.colbycraft.mixin;

import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Creeper.class)
public interface CreeperAccessor {
	@Accessor("swell")
	int colbycraft$getSwell();

	@Accessor("swell")
	void colbycraft$setSwell(int swell);

	@Accessor("oldSwell")
	void colbycraft$setOldSwell(int swell);

	@Accessor("explosionRadius")
	int colbycraft$getExplosionRadius();

	@Accessor("explosionRadius")
	void colbycraft$setExplosionRadius(int radius);
}
