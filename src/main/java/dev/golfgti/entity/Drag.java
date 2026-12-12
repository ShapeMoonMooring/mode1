package dev.golfgti.entity;

import dev.golfgti.GolfGti;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Dragging. A tow rope that is already on a vehicle's hitch can be tied to a creature or a body instead of to another
 * vehicle, and what is on the end of it is hauled along the ground: the living are skinned by it and leave a trail, and
 * whoever dies on the rope stays on it. A body can also be taken by the hand and pulled along at a walk, and from
 * there put into the boot of a vehicle, where nobody sees it.
 */
public final class Drag {
	/** The entity that hauls this one, on a rope or by the hand, by its number in the world. Shown to everyone, for the rope. */
	public static final AttachmentType<Integer> ROPED_TO = AttachmentRegistry.<Integer>builder()
			.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()).buildAndRegister(GolfGti.id("roped_to"));

	/** How much rope there is between the hitch and what is tied to it, and how far a body trails behind the hand. */
	public static final double ROPE = 3.5;
	static final double ARM = 1.5;
	/** How many bodies go into a boot. */
	public static final int BOOT = 2;
	private static final String FROM = "TowFrom";

	private static final class Tie {
		UUID holder;
		boolean rope;
		/** How far it has been hauled along the ground since it last cost it health. */
		double hauled;
		double trail;
	}

	private static final Map<Entity, Tie> TIED = new WeakHashMap<>();

	private Drag() {
	}

	public static void register() {
		// Touching the class has registered the attachment
	}

	private static boolean draggable(Entity entity) {
		if (entity instanceof CorpseEntity corpse) {
			return corpse.piece() != CorpseEntity.STAIN && corpse.stowing() == 0;
		}
		return entity instanceof LivingEntity living && !(entity instanceof PlayerEntity) && living.isAlive() && entity.getWidth() <= 3f && !entity.hasVehicle();
	}

	private static UUID pending(ItemStack stack) {
		if (!stack.isOf(MachineryRegistry.TOW_ROPE)) {
			return null;
		}
		NbtCompound data = stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt();
		return data.containsUuid(FROM) ? data.getUuid(FROM) : null;
	}

	/** Right-click on something that is not a vehicle; null to let the ordinary handling go on. */
	public static ActionResult use(PlayerEntity player, World world, Hand hand, Entity entity) {
		if (hand != Hand.MAIN_HAND || player.isSpectator() || entity instanceof GolfEntity) {
			return null;
		}
		ItemStack stack = player.getStackInHand(hand);
		UUID from = pending(stack);
		Entity holder = world.getEntityById(entity.getAttachedOrElse(ROPED_TO, 0));
		boolean roped = holder instanceof GolfEntity;
		// A stain on the road is not a body to take hold of
		boolean byHand = entity instanceof CorpseEntity && draggable(entity) && player.isSneaking() && stack.isEmpty();
		if (!roped && !byHand && (from == null || !draggable(entity))) {
			return null;
		}
		if (!(world instanceof ServerWorld server)) {
			return ActionResult.SUCCESS;
		}
		Tie tie = TIED.get(entity);
		if (tie != null && (tie.rope || byHand)) {
			release(entity, tie.rope ? player : null);
			if (!tie.rope) {
				player.sendMessage(Text.translatable("golfgti.msg.drag_let_go"), true);
			}
			return ActionResult.SUCCESS;
		}
		if (from != null && draggable(entity)) {
			if (!(server.getEntity(from) instanceof GolfEntity car) || car.isRemoved() || car.distanceTo(entity) > 16) {
				player.sendMessage(Text.translatable("golfgti.msg.tow_far"), true);
				return ActionResult.SUCCESS;
			}
			tie(entity, car, true);
			NbtCompound data = stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt();
			data.remove(FROM);
			if (data.isEmpty()) {
				stack.remove(DataComponentTypes.CUSTOM_DATA);
			} else {
				stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
			}
			if (!player.getAbilities().creativeMode) {
				stack.decrement(1);
			}
			world.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.ENTITY_LEASH_KNOT_PLACE, SoundCategory.PLAYERS, 1f, 0.8f);
			player.sendMessage(Text.translatable("golfgti.msg.drag_tied"), true);
			return ActionResult.SUCCESS;
		}
		if (byHand) {
			// One body at a time
			for (Map.Entry<Entity, Tie> other : new ArrayList<>(TIED.entrySet())) {
				if (!other.getValue().rope && player.getUuid().equals(other.getValue().holder)) {
					release(other.getKey(), null);
				}
			}
			tie(entity, player, false);
			player.sendMessage(Text.translatable("golfgti.msg.drag_taken"), true);
			return ActionResult.SUCCESS;
		}
		return null;
	}

	private static void tie(Entity entity, Entity holder, boolean rope) {
		Tie tie = new Tie();
		tie.holder = holder.getUuid();
		tie.rope = rope;
		TIED.put(entity, tie);
		entity.setAttached(ROPED_TO, holder.getId());
	}

	/** Lets go of it. A rope goes back to whoever undid it, or lies where the knot was. */
	private static void release(Entity entity, PlayerEntity by) {
		Tie tie = TIED.remove(entity);
		if (entity.getAttachedOrElse(ROPED_TO, 0) != 0) {
			entity.removeAttached(ROPED_TO);
		}
		if (tie == null || !tie.rope) {
			return;
		}
		entity.getWorld().playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.ENTITY_LEASH_KNOT_BREAK, SoundCategory.PLAYERS, 1f, 1f);
		if (by != null && by.getAbilities().creativeMode) {
			return;
		}
		ItemStack rope = new ItemStack(MachineryRegistry.TOW_ROPE);
		if (by != null) {
			by.getInventory().offerOrDrop(rope);
			by.sendMessage(Text.translatable("golfgti.msg.tow_released"), true);
		} else {
			entity.getWorld().spawnEntity(new ItemEntity(entity.getWorld(), entity.getX(), entity.getY() + 0.3, entity.getZ(), rope));
		}
	}

	/** Whoever dies on the rope stays on it: the body takes the place of the creature. */
	static void passOn(LivingEntity dead, CorpseEntity corpse) {
		Tie tie = TIED.remove(dead);
		if (tie == null) {
			return;
		}
		dead.removeAttached(ROPED_TO);
		TIED.put(corpse, tie);
		if (dead.getWorld() instanceof ServerWorld world && world.getEntity(tie.holder) != null) {
			corpse.setAttached(ROPED_TO, world.getEntity(tie.holder).getId());
		}
	}

	/** The body this player has by the hand, or null. */
	private static CorpseEntity inHand(PlayerEntity player) {
		for (Map.Entry<Entity, Tie> entry : TIED.entrySet()) {
			if (!entry.getValue().rope && player.getUuid().equals(entry.getValue().holder) && entry.getKey() instanceof CorpseEntity corpse && !corpse.isRemoved()) {
				return corpse;
			}
		}
		return null;
	}

	/** Whether this player stands at the tail of this vehicle and not at its nose. */
	private static boolean atTail(GolfEntity car, PlayerEntity player) {
		Vec3d tail = car.bodyToWorld(0, 0.6, car.spec.tail);
		Vec3d nose = car.bodyToWorld(0, 0.6, car.spec.nose);
		return player.squaredDistanceTo(tail) < player.squaredDistanceTo(nose);
	}

	/**
	 * Right-click on a vehicle: a body held by the hand goes into the boot, and with an empty hand, crouching at the
	 * tail, the last one put in comes out again. Null to let the ordinary handling go on.
	 */
	public static ActionResult useCar(GolfEntity car, PlayerEntity player, Hand hand) {
		if (hand != Hand.MAIN_HAND) {
			return null;
		}
		if (!(car.getWorld() instanceof ServerWorld world)) {
			// The client knows what it has by the hand, not what is in the boot: it leaves the rest to the server
			boolean holds = !car.getWorld().getEntitiesByClass(CorpseEntity.class, player.getBoundingBox().expand(4), c -> c.getAttachedOrElse(ROPED_TO, 0) == player.getId()).isEmpty();
			return holds || player.isSneaking() && player.getStackInHand(hand).isEmpty() && atTail(car, player) ? ActionResult.SUCCESS : null;
		}
		List<NbtCompound> boot = car.machinery.boot;
		CorpseEntity held = inHand(player);
		if (held != null) {
			// Those on their way in have their place already
			int coming = world.getEntitiesByClass(CorpseEntity.class, car.getBoundingBox().expand(6), c -> c.stowing() == car.getId()).size();
			if (boot.size() + coming >= BOOT) {
				player.sendMessage(Text.translatable("golfgti.msg.boot_full"), true);
				return ActionResult.CONSUME;
			}
			release(held, null);
			held.stowInto(car);
			player.swingHand(hand, true);
			car.playSound(SoundEvents.BLOCK_CHEST_OPEN, 0.8f, 0.7f);
			player.sendMessage(Text.translatable("golfgti.msg.boot_loaded", boot.size() + coming + 1, BOOT), true);
			return ActionResult.CONSUME;
		}
		if (boot.isEmpty() || !player.isSneaking() || !player.getStackInHand(hand).isEmpty() || !atTail(car, player)) {
			return null;
		}
		NbtCompound saved = boot.remove(boot.size() - 1);
		CorpseEntity corpse = new CorpseEntity(MachineryRegistry.CORPSE, world);
		corpse.readNbt(saved);
		// Hauled out over the sill, it drops to the ground behind the car
		Vec3d at = car.bodyToWorld(0, 0.75, car.spec.tail + Math.signum(car.spec.tail) * 0.5);
		Vec3d out = at.subtract(bootPoint(car)).multiply(1, 0, 1);
		corpse.refreshPositionAndAngles(at.x, at.y, at.z, car.getYaw(), 0f);
		corpse.setVelocity(out.lengthSquared() < 1.0e-6 ? Vec3d.ZERO : out.normalize().multiply(0.12));
		world.spawnEntity(corpse);
		player.swingHand(hand, true);
		car.playSound(SoundEvents.BLOCK_CHEST_OPEN, 0.8f, 0.7f);
		player.sendMessage(Text.translatable("golfgti.msg.boot_unloaded", boot.size(), BOOT), true);
		return ActionResult.CONSUME;
	}

	/** Where a body lies once it is in: just inside the tail, at the height of the boot floor. */
	static Vec3d bootPoint(GolfEntity car) {
		return car.bodyToWorld(0, 0.7, car.spec.tail - Math.signum(car.spec.tail) * 0.45);
	}

	/** The lift is done: the body is in the boot, or, if somebody filled it meanwhile, falls back out. */
	static void stowed(CorpseEntity corpse, GolfEntity car) {
		List<NbtCompound> boot = car.machinery.boot;
		if (boot.size() >= BOOT) {
			return;
		}
		NbtCompound saved = new NbtCompound();
		corpse.writeNbt(saved);
		saved.remove("UUID");
		boot.add(saved);
		corpse.discard();
		car.playSound(SoundEvents.BLOCK_CHEST_CLOSE, 0.8f, 0.7f);
	}

	public static NbtList writeBoot(List<NbtCompound> boot) {
		NbtList list = new NbtList();
		list.addAll(boot);
		return list;
	}

	public static void readBoot(List<NbtCompound> boot, NbtCompound nbt) {
		boot.clear();
		NbtList list = nbt.getList("Boot", NbtElement.COMPOUND_TYPE);
		for (int i = 0; i < list.size() && i < BOOT; i++) {
			boot.add(list.getCompound(i));
		}
	}

	public static void tick(ServerWorld world) {
		if (TIED.isEmpty()) {
			return;
		}
		List<Entity> loose = null;
		for (Iterator<Map.Entry<Entity, Tie>> it = TIED.entrySet().iterator(); it.hasNext();) {
			Map.Entry<Entity, Tie> entry = it.next();
			Entity entity = entry.getKey();
			Tie tie = entry.getValue();
			if (entity == null || entity.getWorld() != world) {
				continue;
			}
			Entity holder = world.getEntity(tie.holder);
			boolean gone = entity.isRemoved() || holder == null || holder.isRemoved() || !holder.isAlive() || holder.squaredDistanceTo(entity) > 24 * 24
					|| entity instanceof LivingEntity living && !living.isAlive();
			if (gone) {
				// The dead are handed on to their body before this comes round; anything else has got away
				if (!(entity instanceof LivingEntity living) || living.isAlive() || entity.isRemoved()) {
					if (loose == null) {
						loose = new ArrayList<>();
					}
					loose.add(entity);
				}
				continue;
			}
			Vec3d anchor = holder instanceof GolfEntity car ? car.bodyToWorld(0, 0.5, car.spec.tail + Math.signum(car.spec.tail) * 0.1) : holder.getPos();
			double length = tie.rope ? ROPE : ARM;
			Vec3d d = anchor.subtract(entity.getPos());
			double flat = Math.hypot(d.x, d.z);
			if (flat <= length || flat < 1.0e-4) {
				continue;
			}
			if (entity instanceof CorpseEntity corpse) {
				corpse.turnAlong(d.x, d.z, !tie.rope);
			}
			// The end of the rope goes where the hitch goes: what is on it is brought up to the rope's length behind
			double pull = Math.min(flat - length, 2.5);
			Vec3d moving = entity.getVelocity();
			Vec3d to = new Vec3d(d.x / flat * pull, 0, d.z / flat * pull);
			entity.setVelocity(moving.x * 0.3 + to.x * 0.7, d.y > (entity instanceof CorpseEntity ? 0.4 : 1.0) ? Math.max(moving.y, 0.25) : moving.y, moving.z * 0.3 + to.z * 0.7);
			entity.velocityModified = true;
			if (entity instanceof MobEntity mob) {
				mob.getNavigation().stop();
			}
			if (!tie.rope) {
				if (holder instanceof PlayerEntity player) {
					player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 10, 1, false, false));
				}
				// What still bleeds leaves its mark where it was hauled
				tie.trail += pull;
				if (tie.trail >= 2.0 && entity instanceof CorpseEntity corpse && corpse.wetness() > 0f) {
					tie.trail = 0;
					CorpseEntity.splash(world, entity.getX(), entity.getY(), entity.getZ(), 0.1f);
				}
				continue;
			}
			if (!entity.isOnGround() && !(entity instanceof CorpseEntity)) {
				continue;
			}
			tie.hauled += pull;
			tie.trail += pull;
			if (entity instanceof LivingEntity living) {
				float harm = Wounds.abrasion(tie.hauled, pull);
				if (harm >= 1f) {
					tie.hauled -= harm * Wounds.SKIN;
					living.damage(world.getDamageSources().create(GolfGti.DRAGGED, holder, holder.getControllingPassenger()), harm);
					if (living.isDead()) {
						// A death by the rope is not one of those that leave a body by themselves
						CorpseEntity.leave(living, living.getVelocity(), 0.6f, 0f);
						continue;
					}
				}
				if (tie.trail >= 1.5 && living.getHealth() < living.getMaxHealth() * 0.8f) {
					tie.trail = 0;
					world.spawnParticles(GolfGti.BLOOD, entity.getX(), entity.getY() + 0.15, entity.getZ(), 2, 0.2, 0.05, 0.2, 0.01);
				}
			} else if (tie.trail >= 2.5 && entity instanceof CorpseEntity corpse && corpse.wetness() > 0f) {
				tie.trail = 0;
				world.spawnParticles(GolfGti.BLOOD, entity.getX(), entity.getY() + 0.15, entity.getZ(), 1, 0.2, 0.05, 0.2, 0.01);
			}
		}
		if (loose != null) {
			for (Entity entity : loose) {
				release(entity, null);
			}
		}
	}
}
