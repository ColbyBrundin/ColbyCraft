package com.colbycraft.mixin;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ServerLevel.class)
public interface ServerLevelInvoker {
	/** The block above the nearest exposed lightning rod within 128 blocks, as vanilla's own strikes use. */
	@Invoker("findLightningRod")
	Optional<BlockPos> colbycraft$findLightningRod(BlockPos center);
}
