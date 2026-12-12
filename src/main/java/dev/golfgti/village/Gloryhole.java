package dev.golfgti.village;

import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.entity.passive.VillagerEntity;

/**
 * A short act at the wall of a stall, from one side only: no partner is drawn, and who it was is learnt afterwards, if at all.
 */
public final class Gloryhole {
	private static final int TICKS = 220, SEARCH = 40;
	/** How often, in a hundred, he is told who it was. */
	private static final int TOLD = 40;

	private Gloryhole() {
	}

	public static void use(ServerPlayerEntity player, BlockPos pos, Direction front) {
		if (!(player.getWorld() instanceof ServerWorld world) || player.isBaby() || Math.abs(player.getY() - pos.getY()) > 1.5) {
			return;
		}
		Vec3d at = new Vec3d(pos.getX() + 0.5 + 0.15 * front.getOffsetX(), pos.getY(), pos.getZ() + 0.5 + 0.15 * front.getOffsetZ());
		float yaw = front.getOpposite().asRotation();
		Intimacy.beginSolo(player, at, yaw, TICKS, whole -> {
			if (whole && player.isAlive()) {
				afterwards(world, player, pos);
			}
		});
	}

	/** The one on the other side is a grown dancer or villager of the club or its streets, who might be anyone. */
	private static void afterwards(ServerWorld world, ServerPlayerEntity player, BlockPos pos) {
		List<LivingEntity> who = new java.util.ArrayList<>();
		var box = new net.minecraft.util.math.Box(pos).expand(SEARCH);
		who.addAll(world.getEntitiesByClass(DancerEntity.class, box, each -> each.isAlive() && !each.isBaby()));
		who.addAll(world.getEntitiesByClass(VillagerEntity.class, box, each -> each.isAlive() && !each.isBaby()));
		if (!who.isEmpty() && player.getRandom().nextInt(100) < TOLD) {
			LivingEntity found = who.get(player.getRandom().nextInt(who.size()));
			player.sendMessage(Text.translatable("message.golfgti.gloryhole_who", found.getDisplayName()), false);
		} else {
			player.sendMessage(Text.translatable("message.golfgti.gloryhole_unknown"), false);
		}
	}
}
