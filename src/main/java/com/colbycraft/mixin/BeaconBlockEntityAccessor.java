package com.colbycraft.mixin;

import java.util.List;
import net.minecraft.world.level.block.entity.BeaconBeamOwner;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BeaconBlockEntity.class)
public interface BeaconBlockEntityAccessor {
	@Accessor("levels")
	int colbycraft$levels();

	@Accessor("beamSections")
	List<BeaconBeamOwner.Section> colbycraft$beamSections();
}
