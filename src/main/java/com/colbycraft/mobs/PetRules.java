package com.colbycraft.mobs;

import com.colbycraft.ColbyCraft;
import com.colbycraft.util.Scheduler;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.entity.player.Player;

/**
 * Pets and tame animals:
 * <ul>
 * <li>Tamed wolves: 100 max health instead of 40, and 1.5x attack damage.</li>
 * <li>Wolves draw and find fights. A hostile mob bitten by a tamed wolf turns
 *     on that wolf. A standing tamed wolf with nothing to attack, whose owner
 *     is online and within 24 blocks, goes after the nearest hostile mob within
 *     16 blocks of the owner that it can see (checked twice a second, not while
 *     the owner is in Creative or Spectator). Creepers, ghasts, phantoms, vexes,
 *     blazes, wardens, endermen, piglins and zombified piglins are left alone.</li>
 * <li>Cats: 20 max health and nine lives. A blow that would kill a cat spends a
 *     life instead: full health, fire out, the totem sound. The ninth such
 *     blow sticks. /kill, the void and the world border kill it outright. Lives
 *     are stored on the cat and shown on a label (client side).</li>
 * <li>Horses spawn with 40-60 max health (40 + 0-10 + 0-10). Foals follow
 *     vanilla's inheritance moved onto that range.</li>
 * <li>A harnessed Happy Ghast has 100 max health and flies at 6 blocks/sec when
 *     ridden. Remove the harness and it's back to vanilla.</li>
 * <li>Tamed pets and all happy ghasts make their ambient sounds a quarter as
 *     often (see MobAmbientSoundMixin).</li>
 * </ul>
 */
public final class PetRules {
	private PetRules() {
	}

	public static final double TAMED_WOLF_MAX_HEALTH = 100.0;
	public static final double TAMED_WOLF_ATTACK = 4.0 * 1.5;
	public static final double WILD_WOLF_ATTACK = 4.0;
	static final double GUARD_RADIUS = 16.0;
	static final double MAX_OWNER_DISTANCE = 24.0;

	public static final double CAT_MAX_HEALTH = 20.0;
	public static final int CAT_LIVES = 9;
	/** A cat's remaining lives, synced to every client for its label. */
	public static final AttachmentType<Integer> LIVES = AttachmentRegistry.create(ColbyCraft.id("cat_lives"),
		b -> b.persistent(Codec.INT).initializer(() -> CAT_LIVES).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	public static final double HORSE_MIN_HEALTH = 40.0, HORSE_MAX_HEALTH = 60.0;

	public static final double HARNESSED_GHAST_MAX_HEALTH = 100.0;
	/**
	 * Vanilla's flying speed counts twice in ridden movement: once scaling the
	 * rider's input (x3.9) and once as flight speed (x5/3), with 0.91 drag per
	 * tick. Terminal speed therefore goes as its square, and this solves for 6
	 * blocks/sec.
	 */
	public static final double HARNESSED_GHAST_FLYING_SPEED = Math.sqrt((6.0 / 20.0) * (1.0 - 0.91) / 0.91 / (3.9 * 5.0 / 3.0));
	static final Identifier GHAST_HEALTH_ID = ColbyCraft.id("happy_ghast_max_health");
	static final Identifier GHAST_SPEED_ID = ColbyCraft.id("happy_ghast_flying_speed");

	public static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (source.getEntity() instanceof Wolf wolf && wolf.isTame() && entity instanceof Mob mob && isFightable(mob)
				&& !(mob.getTarget() instanceof Wolf)) {
				mob.setTarget(wolf);
			}
		});
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> !(entity instanceof Cat cat) || !spendLife(cat, source));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (Scheduler.now() % 10 == 0) {
				tickPets(server);
			}
		});
	}

	// --- Wolves ---------------------------------------------------------------

	static boolean isFightable(Mob mob) {
		return mob instanceof Enemy && !(mob instanceof Creeper || mob instanceof Ghast || mob instanceof Phantom || mob instanceof Vex
			|| mob instanceof Blaze || mob instanceof Warden || mob instanceof Enderman || mob instanceof Piglin || mob instanceof ZombifiedPiglin);
	}

	private static void tickPets(MinecraftServer server) {
		for (ServerLevel level : server.getAllLevels()) {
			List<Wolf> wolves = new ArrayList<>();
			level.getEntities(EntityTypes.WOLF, w -> w.isAlive() && w.isTame() && !w.isOrderedToSit(), wolves);
			for (Wolf wolf : wolves) {
				guard(level, wolf);
			}
			List<HappyGhast> ghasts = new ArrayList<>();
			level.getEntities(EntityTypes.HAPPY_GHAST, Entity::isAlive, ghasts);
			ghasts.forEach(PetRules::updateHappyGhast);
		}
	}

	private static void guard(ServerLevel level, Wolf wolf) {
		LivingEntity target = wolf.getTarget();
		if (target != null && target.isAlive()) {
			return;
		}
		if (!(wolf.getOwner() instanceof ServerPlayer owner) || !owner.isAlive() || owner.isCreative() || owner.isSpectator() || owner.level() != level) {
			return;
		}
		if (owner.distanceToSqr(wolf) > MAX_OWNER_DISTANCE * MAX_OWNER_DISTANCE) {
			return;
		}
		Mob nearest = null;
		double best = Double.MAX_VALUE;
		for (Mob mob : level.getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(GUARD_RADIUS), m -> m.isAlive() && isFightable(m))) {
			double d = mob.distanceToSqr(owner);
			if (d > GUARD_RADIUS * GUARD_RADIUS || d >= best || !wolf.hasLineOfSight(mob)) {
				continue;
			}
			best = d;
			nearest = mob;
		}
		if (nearest != null) {
			wolf.setTarget(nearest);
		}
	}

	// --- Cats -----------------------------------------------------------------

	public static int lives(Cat cat) {
		return cat.getAttachedOrCreate(LIVES);
	}

	/** Returns true if a life was spent and the cat lives on. */
	static boolean spendLife(Cat cat, DamageSource source) {
		if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypes.OUTSIDE_BORDER)) {
			return false;
		}
		int lives = lives(cat);
		if (lives <= 1) {
			cat.setAttached(LIVES, 0);
			return false;
		}
		cat.setAttached(LIVES, lives - 1);
		cat.setHealth(cat.getMaxHealth());
		cat.clearFire();
		// The killing hit already started vanilla's hurt cooldown, so the cat gets the
		// usual brief window against further hits and can't burn through lives at once.
		cat.level().playSound(null, cat.getX(), cat.getY(), cat.getZ(), SoundEvents.TOTEM_USE, SoundSource.NEUTRAL, 1.0F, 1.0F);
		return true;
	}

	// --- Horses ---------------------------------------------------------------

	/** A newly spawned horse (wild, spawn egg, /summon): 40 + 0-10 + 0-10. */
	public static void onHorseSpawn(AbstractHorse horse, EntitySpawnReason reason) {
		if (horse.getType() != EntityTypes.HORSE || reason == EntitySpawnReason.BREEDING) {
			return;
		}
		RandomSource random = horse.getRandom();
		setMaxHealth(horse, HORSE_MIN_HEALTH + random.nextInt(11) + random.nextInt(11));
	}

	/** A foal: the parents' average plus vanilla's spread, reflected back inside 40-60. */
	public static void onFoal(AbstractHorse parent, LivingEntity partner, AbstractHorse foal) {
		if (foal.getType() != EntityTypes.HORSE || parent.getType() != EntityTypes.HORSE || partner.getType() != EntityTypes.HORSE) {
			return;
		}
		setMaxHealth(foal, offspringHealth(baseMaxHealth(parent), baseMaxHealth(partner), foal.getRandom()));
	}

	public static double offspringHealth(double parentA, double parentB, RandomSource random) {
		double a = Math.clamp(parentA, HORSE_MIN_HEALTH, HORSE_MAX_HEALTH);
		double b = Math.clamp(parentB, HORSE_MIN_HEALTH, HORSE_MAX_HEALTH);
		double margin = 0.15 * (HORSE_MAX_HEALTH - HORSE_MIN_HEALTH);
		double spread = Math.abs(a - b) + margin * 2.0;
		double roll = (random.nextDouble() + random.nextDouble() + random.nextDouble()) / 3.0 - 0.5;
		double value = (a + b) / 2.0 + spread * roll;
		if (value > HORSE_MAX_HEALTH) {
			return HORSE_MAX_HEALTH - (value - HORSE_MAX_HEALTH);
		}
		if (value < HORSE_MIN_HEALTH) {
			return HORSE_MIN_HEALTH + (HORSE_MIN_HEALTH - value);
		}
		return value;
	}

	private static double baseMaxHealth(LivingEntity entity) {
		AttributeInstance a = entity.getAttribute(Attributes.MAX_HEALTH);
		return a == null ? HORSE_MIN_HEALTH : a.getBaseValue();
	}

	private static void setMaxHealth(LivingEntity entity, double max) {
		AttributeInstance a = entity.getAttribute(Attributes.MAX_HEALTH);
		if (a != null) {
			a.setBaseValue(max);
			entity.setHealth((float) a.getValue());
		}
	}

	// --- Happy ghasts ---------------------------------------------------------

	public static boolean isHarnessed(HappyGhast ghast) {
		return ghast.getItemBySlot(EquipmentSlot.BODY).is(ItemTags.HARNESSES);
	}

	public static void updateHappyGhast(HappyGhast ghast) {
		boolean harnessed = isHarnessed(ghast);
		AttributeInstance health = ghast.getAttribute(Attributes.MAX_HEALTH);
		if (health != null) {
			if (!harnessed) {
				if (health.hasModifier(GHAST_HEALTH_ID)) {
					health.removeModifier(GHAST_HEALTH_ID);
					if (ghast.getHealth() > health.getValue()) {
						ghast.setHealth((float) health.getValue());
					}
				}
			} else if (Math.abs(health.getValue() - HARNESSED_GHAST_MAX_HEALTH) > 1e-6) {
				boolean wasFull = ghast.getHealth() >= health.getValue();
				health.removeModifier(GHAST_HEALTH_ID);
				health.addPermanentModifier(new AttributeModifier(GHAST_HEALTH_ID, HARNESSED_GHAST_MAX_HEALTH - health.getBaseValue(), AttributeModifier.Operation.ADD_VALUE));
				if (wasFull) {
					ghast.setHealth((float) health.getValue());
				}
			}
		}
		AttributeInstance speed = ghast.getAttribute(Attributes.FLYING_SPEED);
		if (speed != null) {
			if (!harnessed) {
				speed.removeModifier(GHAST_SPEED_ID);
			} else if (Math.abs(speed.getValue() - HARNESSED_GHAST_FLYING_SPEED) > 1e-6) {
				speed.removeModifier(GHAST_SPEED_ID);
				speed.addPermanentModifier(new AttributeModifier(GHAST_SPEED_ID, HARNESSED_GHAST_FLYING_SPEED - speed.getBaseValue(), AttributeModifier.Operation.ADD_VALUE));
			}
		}
	}

	// --- Ambient sounds -----------------------------------------------------

	/** Tamed pets (anything with an owner) and every happy ghast. */
	public static boolean isQuietPet(Entity entity) {
		return entity instanceof HappyGhast || entity instanceof OwnableEntity own && own.getOwnerReference() != null;
	}

	public static final int AMBIENT_SLOWDOWN = 4;

	static String key(Entity e) {
		return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
	}

	static boolean isPlayer(Entity e) {
		return e instanceof Player;
	}
}
