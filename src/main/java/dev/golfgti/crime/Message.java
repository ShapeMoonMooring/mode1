package dev.golfgti.crime;

import com.mojang.serialization.Codec;
import dev.golfgti.GolfGti;
import dev.golfgti.combat.Trauma;
import dev.golfgti.combat.Voice;
import dev.golfgti.entity.CorpseEntity;
import dev.golfgti.village.FightBack;
import dev.golfgti.village.Person;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

/**
 * Bodies left as messages. A placard pinned to a body marks it as one; while it lies where people pass, and for days after, the
 * district feels it ({@link Display}). It stays until it is taken away, for a week at most, and a relative of the dead who sees it
 * grieves or comes for whoever put it there.
 */
public final class Message {
	/** 1 on a body that has been marked, kept with the body. */
	public static final AttachmentType<Integer> DISPLAY = AttachmentRegistry.<Integer>builder().persistent(Codec.INT).buildAndRegister(GolfGti.id("displayed"));
	public static final AttachmentType<String> PLACED_BY = AttachmentRegistry.<String>builder().persistent(Codec.STRING).buildAndRegister(GolfGti.id("displayed_by"));

	/** A marked body is kept this long, in ticks. */
	private static final int KEPT = 7 * 24000;
	private static final long SEEN_FOR = 300;
	private static final int EVERY = 100;

	/** Bodies on show in a district and when they were counted. */
	private static final Map<Long, long[]> PRESENT = new HashMap<>();
	private static final Map<VillagerEntity, Long> REACTED = new WeakHashMap<>();

	private Message() {
	}

	public static void init() {
		ServerTickEvents.END_WORLD_TICK.register(Message::tick);
	}

	public static boolean displayed(Entity entity) {
		return entity.hasAttached(DISPLAY);
	}

	/** Whether a body is let to lie past the ordinary time: only a marked one, and for a week. */
	public static boolean keeps(Entity entity, int age) {
		return displayed(entity) && age <= KEPT;
	}

	public static int strength(MinecraftServer server, long district) {
		long now = server.getOverworld().getTime();
		long[] counted = PRESENT.get(district);
		int bodies = counted != null && now - counted[1] <= SEEN_FOR ? (int) counted[0] : 0;
		Long last = CrimeState.of(server).displayed.get(district);
		return Display.strength(bodies, last == null ? Long.MAX_VALUE / 4 : now - last);
	}

	/** A placard on a body. */
	static boolean place(ServerPlayerEntity player, CorpseEntity corpse, ItemStack placard) {
		NbtCompound body = corpse.body();
		boolean person = body != null && body.containsUuid(CorpseEntity.WHO) && isPerson(body.getString("id"));
		boolean child = body != null && body.getInt("Age") < 0;
		if (!Display.mayDisplay(person, child, corpse.piece() == 0)) {
			player.sendMessage(Text.translatable(child ? "golfgti.msg.display_child" : "golfgti.msg.display_no"), true);
			return false;
		}
		if (displayed(corpse)) {
			player.sendMessage(Text.translatable("golfgti.msg.display_already"), true);
			return false;
		}
		corpse.setAttached(DISPLAY, 1);
		corpse.setAttached(PLACED_BY, player.getUuidAsString());
		if (!player.getAbilities().creativeMode) {
			placard.decrement(1);
		}
		player.sendMessage(Text.translatable("golfgti.msg.display_placed"), true);
		Dread.witnessed(player.getServerWorld(), player, corpse.getPos(), Fear.Act.DISPLAY, null);
		return true;
	}

	private static boolean isPerson(String id) {
		return id.equals("minecraft:villager") || id.startsWith("golfgti:") && !id.equals("golfgti:golf_gti");
	}

	private static void tick(ServerWorld world) {
		long now = world.getTime();
		if (now % EVERY != 0) {
			return;
		}
		MinecraftServer server = world.getServer();
		for (ServerPlayerEntity player : world.getPlayers()) {
			List<CorpseEntity> bodies = world.getEntitiesByClass(CorpseEntity.class, player.getBoundingBox().expand(48), each -> displayed(each) && !each.isRemoved());
			if (bodies.isEmpty()) {
				continue;
			}
			Map<Long, Integer> counts = new HashMap<>();
			for (CorpseEntity body : bodies) {
				counts.merge(Dread.district(body.getBlockPos()), 1, Integer::sum);
			}
			CrimeState state = CrimeState.of(server);
			counts.forEach((district, count) -> {
				PRESENT.put(district, new long[] {count, now});
				state.displayed.put(district, now);
			});
			state.markDirty();
			for (CorpseEntity body : bodies) {
				relatives(world, body, now);
			}
		}
	}

	/** Those of the dead's kin who see the body: the brave go after whoever put it there, the rest grieve. */
	private static void relatives(ServerWorld world, CorpseEntity corpse, long now) {
		NbtCompound body = corpse.body();
		if (body == null || !body.containsUuid(CorpseEntity.WHO)) {
			return;
		}
		int dead = Person.bits(body.getUuid(CorpseEntity.WHO));
		UUID placer = null;
		String id = corpse.getAttached(PLACED_BY);
		try {
			placer = id == null ? null : UUID.fromString(id);
		} catch (IllegalArgumentException e) {
			// An old or odd value: nobody to go after
		}
		ServerPlayerEntity killer = placer == null ? null : world.getServer().getPlayerManager().getPlayer(placer);
		for (VillagerEntity villager : world.getEntitiesByClass(VillagerEntity.class, corpse.getBoundingBox().expand(Display.READ), each -> each.isAlive() && !each.isBaby() && !Captive.held(each))) {
			if (now - REACTED.getOrDefault(villager, -100000L) < 2400) {
				continue;
			}
			int bits = Person.bits(villager);
			Display.Kin kin = Display.react(Display.kin(dead, bits), Resolve.courage(bits));
			if (kin == Display.Kin.NONE) {
				continue;
			}
			REACTED.put(villager, now);
			if (kin == Display.Kin.VENGEANCE && killer != null && killer.getWorld() == world && killer.squaredDistanceTo(villager) < 48 * 48) {
				FightBack.mob(world, villager, killer);
				Voice.cry(villager, Voice.Cry.GRUNT, 1f, 60);
			} else {
				Voice.cry(villager, Voice.Cry.WHIMPER, 1f, 60);
				Trauma.frighten(villager);
			}
		}
	}
}
