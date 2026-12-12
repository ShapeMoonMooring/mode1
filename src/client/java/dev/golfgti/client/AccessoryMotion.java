package dev.golfgti.client;

import dev.golfgti.GolfGti;
import dev.golfgti.net.PlayChoicePayload;
import dev.golfgti.net.PlayStatePayload;
import dev.golfgti.net.ScenePositionPayload;
import dev.golfgti.village.Consent;
import dev.golfgti.village.Intimacy;
import dev.golfgti.village.Kink;
import dev.golfgti.village.Play;
import dev.golfgti.village.Toybox;
import dev.golfgti.village.Toys;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Arm;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.lwjgl.glfw.GLFW;

import java.util.Map;

public final class AccessoryMotion {
	private record Profile(float lift, float roll, float speed, int action, int consent) {
		Profile(float lift, float roll, float speed) {
			this(lift, roll, speed, -1, -1);
		}
	}

	private static final Map<Item, Profile> ITEMS = Map.ofEntries(
			Map.entry(Toys.WAND, new Profile(0.09f, -14f, 1.25f)),
			Map.entry(Toys.VIBRATOR, new Profile(0.06f, 18f, 1.9f)),
			Map.entry(Toys.PLUG, new Profile(0.07f, 34f, 0.32f)),
			Map.entry(Toys.STRAP_ON, new Profile(0.04f, -22f, 0.24f)),
			Map.entry(Kink.RESTRAINTS, new Profile(0.06f, 20f, 0.58f, Play.BIND, Consent.BOND)),
			Map.entry(Kink.BLINDFOLD, new Profile(0.13f, -15f, 0.21f, Play.BLIND_ACT, Consent.BLIND)),
			Map.entry(Kink.GAG_ITEM, new Profile(0.1f, 24f, 0.3f, Play.GAG_ACT, Consent.GAG)),
			Map.entry(Kink.CLAMPS_ITEM, new Profile(0.06f, -28f, 0.72f, Play.CLAMP_ACT, Consent.CLAMP)),
			Map.entry(Kink.CANDLE, new Profile(0.09f, 12f, 0.19f, Play.WAX_ACT, Consent.WAX)),
			Map.entry(GolfGti.COLLAR, new Profile(0.08f, 20f, 0.35f, Play.COLLAR_TOGGLE, Consent.COLLAR)),
			Map.entry(GolfGti.LEASH, new Profile(0.04f, -19f, 0.5f)),
			Map.entry(Kink.CROSS_ITEM, new Profile(0.02f, 9f, 0.13f)),
			Map.entry(Kink.STOCKS_ITEM, new Profile(0.03f, -12f, 0.16f)));

	private static Item shown;
	private static int start;

	private AccessoryMotion() {
	}

	public static void register() {
		KeyBinding key = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.golfgti.accessory", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_Z, "key.categories.golfgti"));
		ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
			if (!ITEMS.containsKey(stack.getItem())) return;
			if (Toys.motor(stack) != Toybox.NONE) {
				lines.add(Text.translatable("message.golfgti.motor_hint", Toys.label(Toys.mode(stack))).formatted(Formatting.AQUA));
			}
			boolean inspectOnly = stack.isOf(GolfGti.LEASH) || stack.isOf(Kink.CROSS_ITEM) || stack.isOf(Kink.STOCKS_ITEM);
			lines.add(Text.translatable(inspectOnly ? "message.golfgti.inspect_hint" : "message.golfgti.accessory_hint", key.getBoundKeyLocalizedText()).formatted(Formatting.GRAY));
		});
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			ClientPlayerEntity player = client.player;
			if (player == null || shown == null || !player.getMainHandStack().isOf(shown) || player.age - start >= 30 || player.age < start) {
				shown = null;
			}
			while (key.wasPressed()) {
				if (player == null || client.currentScreen != null || player.isSpectator() || !player.isAlive() || shown != null && player.age - start < 10) continue;
				ItemStack stack = player.getMainHandStack();
				Profile profile = ITEMS.get(stack.getItem());
				if (profile == null) continue;
				shown = stack.getItem();
				start = player.age;
				if (!player.isSneaking() && Intimacy.choosing(player) && request(player, stack, profile)) continue;
				preview(player, stack);
			}
		});
	}

	private static void preview(ClientPlayerEntity player, ItemStack stack) {
		if (Toys.motor(stack) != Toybox.NONE) {
			player.playSound(Toys.sound(Toys.mode(stack)), 0.25f, 1f);
			player.sendMessage(Toys.label(Toys.mode(stack)), true);
		} else {
			if (stack.isOf(Kink.RESTRAINTS) || stack.isOf(Kink.CLAMPS_ITEM)) {
				player.playSound(SoundEvents.BLOCK_CHAIN_PLACE, 0.4f, 1.25f);
			} else if (stack.isOf(Kink.CANDLE)) {
				player.playSound(SoundEvents.BLOCK_CANDLE_AMBIENT, 0.6f, 1f);
			} else {
				player.playSound(SoundEvents.ITEM_ARMOR_EQUIP_LEATHER.value(), 0.45f, 1f);
			}
			player.sendMessage(stack.getName(), true);
		}
	}

	private static boolean request(ClientPlayerEntity player, ItemStack stack, Profile profile) {
		if (Toys.motor(stack) != Toybox.NONE || stack.isOf(Toys.PLUG) || stack.isOf(Toys.STRAP_ON)) {
			int position = stack.isOf(Toys.PLUG) ? Toybox.PLUG : stack.isOf(Toys.STRAP_ON) ? Toybox.REVERSE : Toybox.TOY_ALONG;
			ClientPlayNetworking.send(new ScenePositionPayload(position));
			return true;
		}
		if (!PlayClient.active(player) || profile.action < 0) return false;
		int[] state = PlayClient.state;
		int flags = state[PlayStatePayload.FLAGS];
		boolean release = stack.isOf(Kink.RESTRAINTS) && (flags & PlayStatePayload.BOUND) != 0;
		boolean remove = release || stack.isOf(GolfGti.COLLAR) && (flags & PlayStatePayload.COLLARED) != 0
				|| stack.isOf(Kink.BLINDFOLD) && (flags & PlayStatePayload.BLINDED) != 0
				|| stack.isOf(Kink.GAG_ITEM) && (flags & PlayStatePayload.GAGGED) != 0
				|| stack.isOf(Kink.CLAMPS_ITEM) && (flags & PlayStatePayload.CLAMPED) != 0;
		if (!remove && (state[PlayStatePayload.TRUST] < Consent.needs(profile.consent)
				|| (state[PlayStatePayload.REFUSED] & (1 << profile.consent)) != 0)) {
			player.sendMessage(Text.translatable("message.golfgti.accessory_locked"), true);
			return true;
		}
		ClientPlayNetworking.send(new PlayChoicePayload(release ? Play.UNBIND : profile.action, 0));
		return true;
	}

	public static void pose(BipedEntityModel<?> model, LivingEntity entity, float age) {
		if (!(entity instanceof ClientPlayerEntity player) || player.isSleeping() || player.hasVehicle() || Intimacy.pose(player) != 0) return;
		Profile profile = ITEMS.get(player.getMainHandStack().getItem());
		if (profile == null || player.getMainHandStack().getItem() != shown) return;
		float t = age - start;
		float amount = inspect(t);
		boolean right = player.getMainArm() == Arm.RIGHT;
		ModelPart arm = right ? model.rightArm : model.leftArm;
		arm.pitch = MathHelper.lerp(amount, arm.pitch, -1.35f - profile.lift);
		arm.yaw += (right ? -1f : 1f) * 0.32f * amount;
		arm.roll += (right ? 1f : -1f) * amount * (profile.roll * MathHelper.RADIANS_PER_DEGREE + 0.08f * MathHelper.sin(profile.speed * t));
	}

	private static float inspect(float t) {
		return WeaponMotion.ease(t / 6f) * WeaponMotion.ease((30f - t) / 8f);
	}

	public static void pose(MatrixStack m, ItemStack stack, AbstractClientPlayerEntity player, float delta) {
		Profile profile = ITEMS.get(stack.getItem());
		if (profile == null) return;
		float age = player.age + delta;
		float t = stack.getItem() == shown ? age - start : 0f;
		float inspect = inspect(t);
		float reach = Math.max(inspect, MathHelper.sin(MathHelper.PI * player.getHandSwingProgress(delta)));
		float side = player.getMainArm() == Arm.RIGHT ? 1f : -1f;
		int motor = Toys.motor(stack);
		float active = motor != Toybox.NONE && player.getAttachedOrElse(Toys.ACTIVE, 0) == motor ? 1f : inspect;
		float wave = MathHelper.sin(profile.speed * age);
		float motion = motor == Toybox.NONE ? reach : active * Toys.mode(stack).level(age);
		float drift = MathHelper.sin(age * 0.13f);
		m.translate(side * (-0.17f * reach + 0.005f * drift), profile.lift * reach + 0.008f * motion * wave, -0.08f * reach);
		m.translate(side * 0.56f, -0.52f, -0.72f);
		m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * (profile.roll * reach + (motor == Toybox.NONE ? 6f : 1.4f) * motion * wave)));
		m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (22f * inspect * MathHelper.sin(t * 0.22f) + 2f * drift)));
		m.translate(-side * 0.56f, 0.52f, 0.72f);
	}
}
