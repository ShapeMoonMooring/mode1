package dev.golfgti.village;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import com.mojang.serialization.Codec;

import dev.golfgti.GolfGti;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.brain.WalkTarget;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;

/**
 * A camera that records a scene, and the tapes it makes. A villager is asked first and may say no, which is the end of it:
 * only a yes given for this scene lets it be recorded, a stop or the word during it throws the footage away, and no yes
 * comes from a stranger or a child. The yes says what may be done with the tape (kept between the two, or sold), and selling
 * one meant to stay between the two is found out later and costs the villager's trust.
 */
public final class Filming {
	public static final Item CAMERA = Registry.register(Registries.ITEM, GolfGti.id("camera"), new CameraItem(new Item.Settings().maxCount(1)));
	public static final Item TAPE = Registry.register(Registries.ITEM, GolfGti.id("tape"), new Item(new Item.Settings().maxCount(1)));

	/** What each player has been told of tapes by this villager, under the player's id: {@link Film#JUST_US} or {@link Film#SELL_OK}. */
	public static final AttachmentType<Map<String, Integer>> STANCE = AttachmentRegistry.<Map<String, Integer>>builder()
			.persistent(Codec.unboundedMap(Codec.STRING, Codec.INT)).buildAndRegister(GolfGti.id("tape_stance"));
	/** On a player: the tapes sold that were not to be, as the villager's id and the day it will be found out. */
	public static final AttachmentType<List<String>> SOLD = AttachmentRegistry.<List<String>>builder().persistent(Codec.STRING.listOf()).copyOnDeath()
			.buildAndRegister(GolfGti.id("tapes_sold"));

	private record Permit(ServerPlayerEntity player, long until, int stance) {
	}

	private static final Map<VillagerEntity, Permit> PERMITS = new WeakHashMap<>();
	private static final Map<String, Long> REFUSED = new HashMap<>();

	/** The camera itself does nothing but ask: used on a villager it requests leave to film them. */
	private static final class CameraItem extends Item {
		CameraItem(Settings settings) {
			super(settings);
		}

		@Override
		public ActionResult useOnEntity(ItemStack stack, net.minecraft.entity.player.PlayerEntity user, LivingEntity entity, Hand hand) {
			if (user instanceof ServerPlayerEntity player && hand == Hand.MAIN_HAND && !player.isSpectator()) {
				if (entity instanceof VillagerEntity villager) {
					ask(player, villager);
				} else {
					player.sendMessage(Text.translatable("message.golfgti.film_villagers"), true);
				}
			}
			return ActionResult.success(user.getWorld().isClient);
		}
	}

	private Filming() {
	}

	public static void init() {
		ItemGroupEvents.modifyEntriesEvent(RegistryKey.of(RegistryKeys.ITEM_GROUP, GolfGti.id("main"))).register(entries -> {
			entries.add(CAMERA);
			entries.add(TAPE);
		});
		ServerTickEvents.END_WORLD_TICK.register(Filming::tick);
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			ItemStack stack = player.getStackInHand(hand);
			if (!(entity instanceof BartenderEntity) || !stack.isOf(TAPE) || !(player instanceof ServerPlayerEntity server) || hand != Hand.MAIN_HAND) {
				return ActionResult.PASS;
			}
			sell(server, stack);
			return ActionResult.SUCCESS;
		});
	}

	private static int day(ServerWorld world) {
		return (int) (world.getTimeOfDay() / 24000L);
	}

	private static String key(VillagerEntity villager, ServerPlayerEntity player) {
		return villager.getUuidAsString() + ":" + player.getUuidAsString();
	}

	private static int stanceOf(VillagerEntity villager, ServerPlayerEntity player) {
		Integer told = villager.getAttachedOrElse(STANCE, Map.<String, Integer>of()).get(player.getUuidAsString());
		return told != null ? told : Film.stance(Person.bits(villager), Onlookers.temperament(Person.bits(villager)));
	}

	// ---------------------------------------------------------------- asking

	/** The player holds the camera up to a villager: their answer is theirs alone, and a no is not argued with. */
	private static void ask(ServerPlayerEntity player, VillagerEntity villager) {
		ServerWorld world = player.getServerWorld();
		if (!world.getGameRules().getBoolean(Village.ADULT_RULE)) {
			player.sendMessage(Text.translatable("message.golfgti.court_rule"), true);
			return;
		}
		Permit have = PERMITS.get(villager);
		if (have != null && have.player() == player && world.getTime() <= have.until()) {
			player.sendMessage(Text.translatable("message.golfgti.film_already", villager.getDisplayName()), true);
			return;
		}
		if (Holdup.cowed(villager) || Kink.captive(villager) || Intimacy.busy(villager)) {
			player.sendMessage(Text.translatable("message.golfgti.film_not_now", villager.getDisplayName()), true);
			return;
		}
		Long refusedAt = REFUSED.get(key(villager, player));
		boolean recently = refusedAt != null && world.getTime() - refusedAt < Film.ASK_AGAIN;
		int bits = Person.bits(villager);
		int stance = stanceOf(villager, player);
		Film.Answer answer = Film.ask(villager.isBaby(), Will.level(villager, player), Play.trust(villager, player), Onlookers.temperament(bits), recently, stance);
		switch (answer) {
			case NO_BABY -> player.sendMessage(Text.translatable("message.golfgti.play_adults", villager.getDisplayName()), true);
			case NO_STRANGER -> player.sendMessage(Text.translatable("message.golfgti.film_stranger", villager.getDisplayName()), true);
			case TOO_SOON -> {
				Play.trustBy(villager, player, Film.PESTERED);
				villager.playSound(SoundEvents.ENTITY_VILLAGER_NO, 1f, villager.getSoundPitch());
				player.sendMessage(Text.translatable("message.golfgti.film_toosoon", villager.getDisplayName()), true);
			}
			case NO -> {
				REFUSED.put(key(villager, player), world.getTime());
				villager.playSound(SoundEvents.ENTITY_VILLAGER_NO, 1f, villager.getSoundPitch());
				player.sendMessage(Text.translatable("message.golfgti.film_no", villager.getDisplayName()), true);
			}
			default -> {
				Map<String, Integer> told = new HashMap<>(villager.getAttachedOrElse(STANCE, Map.of()));
				told.put(player.getUuidAsString(), stance);
				villager.setAttached(STANCE, told);
				PERMITS.put(villager, new Permit(player, world.getTime() + Film.PERMIT, stance));
				villager.playSound(SoundEvents.ENTITY_VILLAGER_YES, 1f, villager.getSoundPitch());
				player.sendMessage(Text.translatable(stance == Film.SELL_OK ? "message.golfgti.film_yes_sell" : "message.golfgti.film_yes_us", villager.getDisplayName()), false);
			}
		}
	}

	// ---------------------------------------------------------------- recording

	/** A scene is over: if it was filmed with a yes and ran to its end, there is a tape; if it was stopped, the footage is gone. */
	static void sceneEnded(LivingEntity his, LivingEntity hers, boolean intimate, boolean whole, int age) {
		VillagerEntity villager = his instanceof VillagerEntity v ? v : hers instanceof VillagerEntity v ? v : null;
		ServerPlayerEntity player = his instanceof ServerPlayerEntity p ? p : hers instanceof ServerPlayerEntity p ? p : null;
		if (villager == null || player == null) {
			return;
		}
		Permit permit = PERMITS.remove(villager);
		if (permit == null || permit.player() != player || !(villager.getWorld() instanceof ServerWorld world)) {
			return;
		}
		boolean camera = player.getInventory().count(CAMERA) > 0;
		boolean spoiled = Will.spoiled(villager);
		if (!camera || !Film.recordable(world.getTime() <= permit.until(), age, intimate, whole, spoiled)) {
			player.sendMessage(Text.translatable("message.golfgti.film_deleted", villager.getDisplayName()), false);
			return;
		}
		int level = Will.level(villager, player);
		ItemStack tape = new ItemStack(TAPE);
		NbtCompound data = new NbtCompound();
		data.putString("partner", villager.getUuidAsString());
		data.putString("name", villager.getDisplayName().getString());
		data.putInt("day", day(world));
		data.putInt("stance", permit.stance());
		data.putInt("seconds", age / 20);
		data.putBoolean("partnered", level >= Bond.PARTNER);
		tape.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
		tape.set(DataComponentTypes.CUSTOM_NAME, Text.translatable("item.golfgti.tape.named", villager.getDisplayName().getString(), day(world) + 1));
		tape.set(DataComponentTypes.LORE, new LoreComponent(List.of(Text.translatable("item.golfgti.tape.stance_" + permit.stance()))));
		player.getInventory().offerOrDrop(tape);
		player.sendMessage(Text.translatable("message.golfgti.film_tape", villager.getDisplayName()), false);
	}

	// ---------------------------------------------------------------- selling

	/** A tape sold to the club's barman. One that was to stay between the two will be found out, sooner or later. */
	private static void sell(ServerPlayerEntity player, ItemStack tape) {
		NbtComponent component = tape.get(DataComponentTypes.CUSTOM_DATA);
		NbtCompound data = component == null ? new NbtCompound() : component.copyNbt();
		int price = Film.price(data.getInt("seconds"));
		tape.decrement(1);
		player.getInventory().offerOrDrop(new ItemStack(Items.EMERALD, price));
		player.sendMessage(Text.translatable("message.golfgti.film_sold", price), false);
		if (!Film.breach(data.getInt("stance")) || !data.contains("partner")) {
			return;
		}
		ServerWorld world = player.getServerWorld();
		boolean partner = data.getBoolean("partnered");
		try {
			if (world.getEntity(UUID.fromString(data.getString("partner"))) instanceof VillagerEntity villager && Courtship.partner(villager, player)) {
				partner = true;
			}
		} catch (IllegalArgumentException e) {
			return;
		}
		int after = Film.foundAfter(partner, player.getRandom().nextInt(100));
		if (after < 0) {
			return;
		}
		List<String> sold = new ArrayList<>(player.getAttachedOrElse(SOLD, List.<String>of()));
		sold.add(data.getString("partner") + ";" + (day(world) + after));
		player.setAttached(SOLD, sold);
	}

	// ---------------------------------------------------------------- finding out

	private static void tick(ServerWorld world) {
		long now = world.getTime();
		if (now % 40 == 7 && !PERMITS.isEmpty()) {
			for (Map.Entry<VillagerEntity, Permit> each : new ArrayList<>(PERMITS.entrySet())) {
				Permit permit = each.getValue();
				if (now > permit.until() || !permit.player().isAlive() || permit.player().isRemoved()) {
					PERMITS.remove(each.getKey());
				} else if (permit.player().getWorld() == world && Intimacy.busy(each.getKey())) {
					permit.player().sendMessage(Text.translatable("message.golfgti.film_rec"), true);
				}
			}
		}
		if (now % 400 != 77) {
			return;
		}
		int today = day(world);
		for (ServerPlayerEntity player : world.getPlayers()) {
			List<String> sold = player.getAttached(SOLD);
			if (sold == null || sold.isEmpty()) {
				continue;
			}
			List<String> left = new ArrayList<>(sold);
			for (String entry : sold) {
				String[] part = entry.split(";", 2);
				int day;
				UUID id;
				try {
					id = UUID.fromString(part[0]);
					day = Integer.parseInt(part[1]);
				} catch (RuntimeException e) {
					left.remove(entry);
					continue;
				}
				if (today > day + 30) {
					left.remove(entry);
				} else if (Film.due(day, today) && world.getEntity(id) instanceof VillagerEntity villager && villager.isAlive() && villager.squaredDistanceTo(player) < 48 * 48
						&& !Intimacy.busy(villager)) {
					found(world, player, villager);
					left.remove(entry);
				}
			}
			if (left.size() != sold.size()) {
				if (left.isEmpty()) {
					player.removeAttached(SOLD);
				} else {
					player.setAttached(SOLD, left);
				}
			}
		}
	}

	/** The villager has found out a tape meant for the two of them was sold: it is angry, trusts the player far less, and a partner may leave. */
	private static void found(ServerWorld world, ServerPlayerEntity player, VillagerEntity villager) {
		int level = Will.level(villager, player);
		Film.Breach cost = Film.breachCost(level, Play.trust(villager, player), Courtship.liking(villager, player));
		Play.trustBy(villager, player, cost.trust());
		Courtship.like(villager, player, cost.liking());
		Will.wronged(villager, player, cost.hurt());
		villager.getLookControl().lookAt(player, 60f, 60f);
		villager.playSound(SoundEvents.ENTITY_VILLAGER_NO, 1f, villager.getSoundPitch() * 0.8f);
		world.spawnParticles(ParticleTypes.ANGRY_VILLAGER, villager.getX(), villager.getY() + 2.0, villager.getZ(), 6, 0.3, 0.2, 0.3, 0.0);
		villager.getBrain().remember(MemoryModuleType.WALK_TARGET, new WalkTarget(player, 0.7f, 3));
		player.sendMessage(Text.translatable("message.golfgti.film_found_" + Math.floorMod(Person.bits(villager), 3), villager.getDisplayName()), false);
		if (cost.leaves() && Courtship.partner(villager, player)) {
			Courtship.leave(villager, player);
		}
	}
}
