package dev.golfgti.client.render;

import dev.golfgti.GolfGti;
import dev.golfgti.combat.Dynamite;
import dev.golfgti.combat.DynamiteItem;
import dev.golfgti.entity.DynamiteEntity;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.item.ModelPredicateProviderRegistry;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

/**
 * A thrown stick of dynamite, drawn as the item is but turning over as it flies, its fuse as short as it has burnt.
 * Here too is what makes the stick in a hand show its fuse burning, and spit sparks.
 */
public class DynamiteRenderer extends EntityRenderer<DynamiteEntity> {
	private static final String BURN = "Burn";
	// One stick for each length of fuse: the item's model is chosen by what is written on the stack
	private static final ItemStack[] STICKS = new ItemStack[Dynamite.STAGES];
	private final ItemRenderer items;

	public DynamiteRenderer(EntityRendererFactory.Context context) {
		super(context);
		this.items = context.getItemRenderer();
	}

	public static void register() {
		ModelPredicateProviderRegistry.register(GolfGti.DYNAMITE, GolfGti.id("burn"), (stack, world, entity, seed) -> {
			int lit = entity != null && entity.getActiveItem() == stack ? DynamiteItem.lit(entity) : -1;
			if (lit >= 0) {
				return 0.05f + 0.95f * Dynamite.burnt(lit);
			}
			NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
			return data != null && data.contains(BURN) ? 0.05f + 0.95f * data.copyNbt().getFloat(BURN) : 0f;
		});
		ModelPredicateProviderRegistry.register(GolfGti.DYNAMITE, GolfGti.id("flicker"), (stack, world, entity, seed) -> {
			MinecraftClient client = MinecraftClient.getInstance();
			return client.world != null && client.world.getTime() / 2 % 2 == 1 ? 1f : 0f;
		});
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.world == null || client.isPaused()) {
				return;
			}
			for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
				if (DynamiteItem.lit(player) >= 0) {
					DynamiteEntity.sparks(client.world, DynamiteItem.fuseEnd(player), player.getRandom());
				}
			}
		});
	}

	private static ItemStack stick(int stage) {
		if (STICKS[stage] == null) {
			ItemStack stack = new ItemStack(GolfGti.DYNAMITE);
			NbtCompound data = new NbtCompound();
			data.putFloat(BURN, (stage + 0.5f) / Dynamite.STAGES);
			stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
			STICKS[stage] = stack;
		}
		return STICKS[stage];
	}

	@Override
	public void render(DynamiteEntity entity, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
		matrices.push();
		matrices.translate(0f, 0.11f, 0f);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-entity.getYaw()));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(entity.spin(tickDelta)));
		matrices.scale(0.7f, 0.7f, 0.7f);
		// About the middle of the stick, which is a little under the middle of its model
		matrices.translate(0f, 0.03f, 0f);
		int stage = Dynamite.stage(Dynamite.burnt(Dynamite.FUSE_TICKS - entity.fuse()));
		this.items.renderItem(stick(stage), ModelTransformationMode.NONE, light, OverlayTexture.DEFAULT_UV, matrices, consumers, entity.getWorld(), entity.getId());
		matrices.pop();
		super.render(entity, yaw, tickDelta, matrices, consumers, light);
	}

	@Override
	public Identifier getTexture(DynamiteEntity entity) {
		return SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE;
	}
}
