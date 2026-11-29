package com.colbycraft;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Custom sounds. They ship in the mod jar, so no resource pack is needed. */
public final class ModSounds {
	private ModSounds() {
	}

	/** An Enderman's dodge teleport lands behind the attacker. */
	public static final Holder<SoundEvent> ENDERMAN_DODGE_TELEPORT = register("enderman_dodge_teleport");
	/** An Enderman turns hostile and teleports in next to its target. */
	public static final Holder<SoundEvent> ENDERMAN_AGGRO = register("enderman_aggro");
	/** A player arrives in the End while a dragon is alive there. */
	public static final Holder<SoundEvent> END_DRAGON_ALIVE = register("end_dragon_alive");

	private static Holder<SoundEvent> register(String name) {
		Identifier id = ColbyCraft.id(name);
		return Registry.registerForHolder(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void register() {
		// Class load registers the fields above.
	}
}
