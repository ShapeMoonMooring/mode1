package dev.golfgti.client.render;

import dev.golfgti.GolfGti;
import dev.golfgti.combat.MolotovItem;
import dev.golfgti.entity.MolotovEntity;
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
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

/** A thrown Molotov, tumbling; and what shows the rag of one in a hand alight: its lit icon, and a flame with smoke. */
public class MolotovRenderer extends EntityRenderer<MolotovEntity> {
	private static final String LIT = "Lit";
	private static ItemStack lit;
	private static ItemStack unlit;
	private final ItemRenderer items;

	public MolotovRenderer(EntityRendererFactory.Context context) {
		super(context);
		this.items = context.getItemRenderer();
	}

	public static void register() {
		ModelPredicateProviderRegistry.register(GolfGti.MOLOTOV_ITEM, GolfGti.id("lit"), (stack, world, entity, seed) -> {
			if (entity != null && entity.getActiveItem() == stack) {
				return MolotovItem.lit(entity) ? 1f : 0f;
			}
			NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
			return data != null && data.contains(LIT) ? 1f : 0f;
		});
		ModelPredicateProviderRegistry.register(GolfGti.MOLOTOV_ITEM, GolfGti.id("flicker"), (stack, world, entity, seed) -> {
			MinecraftClient client = MinecraftClient.getInstance();
			return client.world != null && client.world.getTime() / 2 % 2 == 1 ? 1f : 0f;
		});
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.world == null || client.isPaused()) {
				return;
			}
			for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
				if (MolotovItem.lit(player)) {
					var at = dev.golfgti.combat.DynamiteItem.fuseEnd(player);
					client.world.addParticle(ParticleTypes.FLAME, at.x, at.y, at.z, 0, 0.01, 0);
					if (player.getRandom().nextInt(3) == 0) {
						client.world.addParticle(ParticleTypes.SMOKE, at.x, at.y + 0.05, at.z, 0, 0.02, 0);
					}
				}
			}
		});
	}

	private static ItemStack bottle(boolean flame) {
		if (lit == null) {
			lit = new ItemStack(GolfGti.MOLOTOV_ITEM);
			NbtCompound data = new NbtCompound();
			data.putBoolean(LIT, true);
			lit.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
			unlit = new ItemStack(GolfGti.MOLOTOV_ITEM);
		}
		return flame ? lit : unlit;
	}

	@Override
	public void render(MolotovEntity entity, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
		matrices.push();
		matrices.translate(0f, 0.12f, 0f);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-entity.getYaw()));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(entity.spin(tickDelta)));
		matrices.scale(0.9f, 0.9f, 0.9f);
		this.items.renderItem(bottle(entity.lit()), ModelTransformationMode.GROUND, light, OverlayTexture.DEFAULT_UV, matrices, consumers, entity.getWorld(), entity.getId());
		matrices.pop();
		super.render(entity, yaw, tickDelta, matrices, consumers, light);
	}

	@Override
	public Identifier getTexture(MolotovEntity entity) {
		return SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE;
	}
}
