package dev.golfgti.block;

import dev.golfgti.village.Club;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** A speaker the client knows of: it has nothing to keep, only to be found by whoever plays the music. */
public class ClubSpeakerBlockEntity extends BlockEntity {
	/** The speakers the client has loaded. Those of a world left behind are dropped by the reader. */
	public static final Set<ClubSpeakerBlockEntity> LOADED = ConcurrentHashMap.newKeySet();

	public ClubSpeakerBlockEntity(BlockPos pos, BlockState state) {
		super(Club.SPEAKER_ENTITY, pos, state);
	}

	public boolean on() {
		return getCachedState().getBlock() instanceof ClubSpeakerBlock && getCachedState().get(ClubSpeakerBlock.ON);
	}

	@Override
	public void setWorld(World world) {
		super.setWorld(world);
		if (world.isClient) {
			LOADED.add(this);
		}
	}

	@Override
	public void cancelRemoval() {
		super.cancelRemoval();
		if (this.world != null && this.world.isClient) {
			LOADED.add(this);
		}
	}

	@Override
	public void markRemoved() {
		super.markRemoved();
		LOADED.remove(this);
	}
}
