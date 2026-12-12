package dev.golfgti.crime;

import com.mojang.serialization.Codec;
import dev.golfgti.GolfGti;
import dev.golfgti.village.BartenderEntity;
import dev.golfgti.village.CarDealerEntity;
import dev.golfgti.village.MechanicEntity;
import dev.golfgti.village.Person;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.TransparentBlock;
import net.minecraft.block.PaneBlock;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;

/**
 * The protection racket. A ledger used on a shopkeeper offers "protection"; the shopkeeper pays a weekly sum or does not, as
 * {@link Racket} decides, and is collected from in person on the day it falls due. Windows broken near the shop, fire, and harm
 * done to the keeper count as pressure on a client, and enough of it makes a shopkeeper pay, shut up shop, run, or turn to
 * the guards and the village. The book is kept per player, with the world.
 */
public final class Protection {
	/** The day until which a shop is shut (a day is 24000 ticks of the overworld's clock); kept with the shopkeeper. */
	public static final AttachmentType<Long> CLOSED_UNTIL = AttachmentRegistry.<Long>builder().persistent(Codec.LONG).buildAndRegister(GolfGti.id("shop_closed_until"));

	private static final double NEAR = 14;
	private static final Map<String, Long> LAST = new HashMap<>();

	private Protection() {
	}

	public static void init() {
		PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, entity) -> {
			if (world instanceof ServerWorld server && player instanceof ServerPlayerEntity who && (state.getBlock() instanceof TransparentBlock || state.getBlock() instanceof PaneBlock)) {
				incident(server, who, pos, Racket.Incident.WINDOW);
			}
		});
	}

	public static long today(MinecraftServer server) {
		return server.getOverworld().getTimeOfDay() / Fear.DAY;
	}

	public static boolean shopkeeper(LivingEntity entity) {
		return entity instanceof MechanicEntity || entity instanceof CarDealerEntity;
	}

	private static int level(LivingEntity shop) {
		return shop instanceof CarDealerEntity ? 5 : shop instanceof BartenderEntity ? 4 : 3;
	}

	private static BlockPos shopPos(PathAwareEntity shop) {
		return shop.hasPositionTarget() ? shop.getPositionTarget() : shop.getBlockPos();
	}

	public static boolean closed(MinecraftServer server, LivingEntity shop) {
		return shop.getAttachedOrElse(CLOSED_UNTIL, 0L) > today(server);
	}

	/** A shut shop does not trade. */
	public static ActionResult refuses(ServerPlayerEntity player, LivingEntity entity) {
		if (!shopkeeper(entity) || !closed(player.getServer(), entity)) {
			return null;
		}
		player.sendMessage(Text.translatable("golfgti.msg.shop_closed"), true);
		return ActionResult.FAIL;
	}

	// ---------------------------------------------------------------- the ledger

	/** The ledger used on a shopkeeper: offer, or collect. */
	static void ledger(ServerPlayerEntity player, PathAwareEntity shop) {
		ServerWorld world = player.getServerWorld();
		MinecraftServer server = world.getServer();
		CrimeState state = CrimeState.of(server);
		CrimeState.Player book = state.player(player.getUuid());
		long today = today(server);
		int bits = Person.bits(shop);
		int courage = Resolve.courage(bits);
		int wealth = Resolve.wealth(level(shop), bits);
		int fear = Dread.effective(server, player.getUuid(), shop.getBlockPos());
		if (closed(server, shop)) {
			player.sendMessage(Text.translatable("golfgti.msg.shop_closed"), true);
			return;
		}
		CrimeState.Client client = null;
		for (CrimeState.Client each : book.book) {
			if (each.shop.equals(shop.getUuid())) {
				client = each;
			}
		}
		if (client == null) {
			offer(world, player, shop, book, today, courage, wealth, fear, state);
			return;
		}
		if (!client.refused && !Racket.due(today, client.nextDue)) {
			player.sendMessage(Text.translatable("golfgti.msg.racket_not_due", client.nextDue - today), true);
			return;
		}
		Racket.Verdict verdict = Racket.collect(courage, wealth, fear, client.pressure);
		switch (verdict) {
			case PAYS, PAYS_SULLENLY -> {
				pay(player, client, shop, today);
				player.sendMessage(Text.translatable(verdict == Racket.Verdict.PAYS ? "golfgti.msg.racket_pays" : "golfgti.msg.racket_pays_sullenly", client.weekly), true);
			}
			case STALLS -> {
				client.refused = true;
				client.pressure += Racket.Incident.LATE.pressure;
				shop.playSound(SoundEvents.ENTITY_VILLAGER_NO, 1f, shop.getSoundPitch());
				player.sendMessage(Text.translatable("golfgti.msg.racket_stalls"), true);
			}
			case CLOSES -> shut(server, shop, client, Racket.CLOSED_DAYS, player, "golfgti.msg.racket_closes");
			case FLEES -> shut(server, shop, client, Racket.GONE_DAYS, player, "golfgti.msg.racket_flees");
			case RESISTS -> {
				client.refused = true;
				state.resisting.put(Dread.district(shop.getBlockPos()), server.getOverworld().getTime() + 3 * Fear.DAY);
				Dread.guards(world, player, shop.getPos());
				player.sendMessage(Text.translatable("golfgti.msg.racket_resists"), false);
			}
		}
		state.markDirty();
	}

	private static void offer(ServerWorld world, ServerPlayerEntity player, PathAwareEntity shop, CrimeState.Player book, long today, int courage, int wealth, int fear, CrimeState state) {
		if (!Racket.mayAsk(true, shop.isBaby(), shop.isAlive(), true)) {
			return;
		}
		CrimeState.Client client = new CrimeState.Client();
		client.shop = shop.getUuid();
		client.kind = shop.getType().getTranslationKey();
		client.pos = shopPos(shop);
		client.weekly = Racket.weekly(wealth, fear);
		book.book.add(client);
		Racket.Answer answer = Racket.offer(courage, wealth, fear);
		switch (answer) {
			case PAY -> {
				pay(player, client, shop, today);
				player.sendMessage(Text.translatable("golfgti.msg.racket_accepts", client.weekly), true);
			}
			case REPORT -> {
				client.refused = true;
				client.nextDue = today + 1;
				Dread.guards(world, player, shop.getPos());
				player.sendMessage(Text.translatable("golfgti.msg.racket_reports"), false);
			}
			default -> {
				client.refused = true;
				client.nextDue = today + 1;
				shop.playSound(SoundEvents.ENTITY_VILLAGER_NO, 1f, shop.getSoundPitch());
				player.sendMessage(Text.translatable("golfgti.msg.racket_refuses"), true);
			}
		}
		state.markDirty();
	}

	private static void pay(ServerPlayerEntity player, CrimeState.Client client, PathAwareEntity shop, long today) {
		client.refused = false;
		client.pressure = Math.max(0, client.pressure - 4);
		client.nextDue = Racket.nextDue(today);
		player.getInventory().offerOrDrop(new ItemStack(Items.EMERALD, client.weekly));
		shop.playSound(SoundEvents.ENTITY_VILLAGER_YES, 0.8f, shop.getSoundPitch());
	}

	private static void shut(MinecraftServer server, PathAwareEntity shop, CrimeState.Client client, int days, ServerPlayerEntity player, String message) {
		shop.setAttached(CLOSED_UNTIL, today(server) + days);
		client.refused = true;
		client.nextDue = today(server) + days;
		player.sendMessage(Text.translatable(message), false);
	}

	/** The ledger in the air: who pays what, and when. */
	static void list(ServerPlayerEntity player) {
		MinecraftServer server = player.getServer();
		CrimeState.Player book = CrimeState.of(server).player(player.getUuid());
		long today = today(server);
		player.sendMessage(Text.translatable("golfgti.msg.ledger_head", Dread.standing(server, player), book.book.size()), false);
		for (CrimeState.Client client : book.book) {
			Text what = client.refused ? Text.translatable("golfgti.msg.ledger_refused") : Racket.due(today, client.nextDue) ? Text.translatable("golfgti.msg.ledger_due")
					: Text.translatable("golfgti.msg.ledger_in", client.nextDue - today);
			player.sendMessage(Text.translatable("golfgti.msg.ledger_line", Text.translatable(client.kind), client.pos.toShortString(), client.weekly, what), false);
		}
	}

	// ---------------------------------------------------------------- pressure

	/** Something was done near a client's shop. */
	static void incident(ServerWorld world, ServerPlayerEntity player, BlockPos at, Racket.Incident kind) {
		CrimeState state = CrimeState.of(world.getServer());
		CrimeState.Player book = state.players.get(player.getUuid());
		if (book == null || book.book.isEmpty()) {
			return;
		}
		long now = world.getTime();
		String key = player.getUuidAsString() + kind;
		if (now - LAST.getOrDefault(key, -100L) < 40) {
			return;
		}
		boolean hit = false;
		for (CrimeState.Client client : book.book) {
			if (client.pos.getSquaredDistance(at) <= NEAR * NEAR && client.pressure < 40) {
				client.pressure += kind.pressure;
				hit = true;
			}
		}
		if (!hit) {
			return;
		}
		LAST.put(key, now);
		state.markDirty();
		Fear.Act act = switch (kind) {
			case FIRE -> Fear.Act.ARSON;
			case INJURY -> Fear.Act.BEATING;
			default -> Fear.Act.VANDALISM;
		};
		Dread.witnessed(world, player, net.minecraft.util.math.Vec3d.ofCenter(at), act, null);
	}

	/** A player's lit Molotov broke here. */
	public static void fire(ServerWorld world, ServerPlayerEntity player, BlockPos at) {
		incident(world, player, at, Racket.Incident.FIRE);
	}

	/** A player struck at a shopkeeper, who cannot be hurt but remembers. */
	public static void struck(ServerWorld world, ServerPlayerEntity player, LivingEntity shop) {
		if (shopkeeper(shop)) {
			incident(world, player, shop.getBlockPos(), Racket.Incident.INJURY);
		}
	}

	public static boolean knows(UUID player, MinecraftServer server, UUID shop) {
		CrimeState.Player book = CrimeState.of(server).players.get(player);
		return book != null && book.book.stream().anyMatch(c -> c.shop.equals(shop));
	}
}
