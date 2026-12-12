package dev.golfgti.client.render;

import dev.golfgti.GolfGti;
import dev.golfgti.client.ClubSound;
import dev.golfgti.village.BartenderEntity;
import dev.golfgti.village.CarDealerEntity;
import dev.golfgti.village.Club;
import dev.golfgti.village.MechanicEntity;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.EntityModelPartNames;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;

/**
 * The shopkeepers: a man's figure with what marks his trade built on. The salesman wears a jacket open over
 * his tie and carries a clipboard; the mechanic has a peaked cap, a tool belt and a spanner in his hand; the
 * barman holds a bottle. The figure is drawn in the top half of the 64x64 sheet and the additions below it (see
 * tools/gen_village_blocks.py).
 *
 * <p>None of them stands still. Each lives a slow round of small jobs, begun at a moment of his own, whose parts
 * are blended in and out with eased windows and give way to the walk, and he turns to a customer who comes near.
 */
public class ShopNpcModel<T extends MobEntity> extends BipedEntityModel<T> {
	public static final EntityModelLayer DEALER = new EntityModelLayer(GolfGti.id("car_dealer"), "main");
	public static final EntityModelLayer MECHANIC = new EntityModelLayer(GolfGti.id("garage_mechanic"), "main");
	public static final EntityModelLayer BARTENDER = new EntityModelLayer(GolfGti.id("bartender"), "main");

	private static final float TAU = MathHelper.TAU;
	/** How close a player has to come before the shopkeeper takes notice, and how close for his full attention. */
	private static final float NOTICE = 6f;
	private static final float ATTENTIVE = 3f;
	/** How far into the beat the barman's head and heels are, shared by all: fades in and out with the music. */
	private static float groove;

	private final ModelPart bottle;
	private final ModelPart spanner;

	/** @param toolHand true if he holds something in his right hand, false for the left */
	public ShopNpcModel(ModelPart root, boolean toolHand) {
		super(root);
		// The arm that carries something is held as it would hold an item
		if (toolHand) {
			this.rightArmPose = ArmPose.ITEM;
		} else {
			this.leftArmPose = ArmPose.ITEM;
		}
		this.bottle = this.rightArm.hasChild("bottle") ? this.rightArm.getChild("bottle") : null;
		this.spanner = this.rightArm.hasChild("spanner") ? this.rightArm.getChild("spanner") : null;
	}

	public static TexturedModelData dealer() {
		ModelData data = BipedEntityModel.getModelData(Dilation.NONE, 0.0f);
		ModelPartData root = data.getRoot();
		ModelPartData body = root.getChild(EntityModelPartNames.BODY);
		body.addChild("jacket", ModelPartBuilder.create().uv(0, 32).cuboid(-4.0f, 0.0f, -2.0f, 8.0f, 12.0f, 4.0f, new Dilation(0.3f)), ModelTransform.NONE);
		body.addChild("tie", ModelPartBuilder.create().uv(26, 32).cuboid(-1.0f, 0.4f, -2.7f, 2.0f, 7.0f, 1.0f, new Dilation(-0.2f)), ModelTransform.NONE);
		root.getChild(EntityModelPartNames.LEFT_ARM).addChild("clipboard",
				ModelPartBuilder.create().uv(34, 32).cuboid(-1.0f, 5.5f, -3.2f, 4.0f, 5.0f, 1.0f), ModelTransform.NONE);
		return TexturedModelData.of(data, 64, 64);
	}

	public static TexturedModelData mechanic() {
		ModelData data = BipedEntityModel.getModelData(Dilation.NONE, 0.0f);
		ModelPartData root = data.getRoot();
		root.getChild(EntityModelPartNames.HEAD).addChild("cap_peak",
				ModelPartBuilder.create().uv(0, 32).cuboid(-4.0f, -6.0f, -7.0f, 8.0f, 1.0f, 3.0f), ModelTransform.NONE);
		ModelPartData body = root.getChild(EntityModelPartNames.BODY);
		body.addChild("belt", ModelPartBuilder.create().uv(0, 37).cuboid(-4.5f, 9.0f, -2.5f, 9.0f, 2.0f, 5.0f), ModelTransform.NONE);
		body.addChild("pouch", ModelPartBuilder.create().uv(30, 37).cuboid(2.0f, 10.0f, -3.5f, 2.0f, 3.0f, 1.0f), ModelTransform.NONE);
		ModelPartData arm = root.getChild(EntityModelPartNames.RIGHT_ARM);
		// Hung on a pivot in the hand, where it is turned: the cuboids lie where they always did
		ModelPartData spanner = arm.addChild("spanner", ModelPartBuilder.create().uv(0, 45).cuboid(-0.5f, -0.5f, -5.0f, 1.0f, 1.0f, 7.0f), ModelTransform.pivot(-1.0f, 9.0f, -3.0f));
		spanner.addChild("spanner_jaw", ModelPartBuilder.create().uv(18, 45).cuboid(-1.5f, -1.0f, -7.0f, 3.0f, 2.0f, 2.0f), ModelTransform.NONE);
		return TexturedModelData.of(data, 64, 64);
	}

	/** The barman of the Vanilla Unicorn: a bottle in his hand. */
	public static TexturedModelData bartender() {
		ModelData data = BipedEntityModel.getModelData(Dilation.NONE, 0.0f);
		ModelPartData arm = data.getRoot().getChild(EntityModelPartNames.RIGHT_ARM);
		// Pivoted in the hand so that it can be tipped to pour
		ModelPartData bottle = arm.addChild("bottle", ModelPartBuilder.create().uv(0, 32).cuboid(-1.0f, -1.0f, -2.5f, 2.0f, 2.0f, 5.0f), ModelTransform.pivot(-1.0f, 9.0f, -2.5f));
		bottle.addChild("bottle_neck", ModelPartBuilder.create().uv(14, 32).cuboid(-0.5f, -0.5f, -4.5f, 1.0f, 1.0f, 2.0f), ModelTransform.NONE);
		return TexturedModelData.of(data, 64, 64);
	}

	@Override
	public void setAngles(T entity, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
		super.setAngles(entity, limbAngle, limbDistance, age, headYaw, headPitch);
		float calm = 1f;
		if (!entity.isAlive() || entity.hasVehicle() || entity.isSleeping() || entity.hurtTime > 0 || entity.handSwinging) {
			calm = 0f;
		}
		// The walk has the limbs
		calm *= 1f - smooth(limbDistance / 0.25f);

		float time = age + Math.floorMod(entity.getId() * 7919, 6000);
		float near = 0f;
		PlayerEntity player = entity.getWorld().getClosestPlayer(entity, NOTICE);
		if (player != null) {
			near = 1f - smooth((float) (entity.distanceTo(player) - ATTENTIVE) / (NOTICE - ATTENTIVE));
		}
		float serve = entity instanceof MechanicEntity mechanic ? mechanic.attention() / (float) MechanicEntity.ATTEND : 0f;
		serve = smooth(serve);

		// What the poses below move by degrees: put back where they start
		this.body.pivotY = 0f;
		this.body.pivotZ = 0f;
		this.head.pivotY = 0f;
		this.head.pivotZ = 0f;
		// The game never sets the head's roll, so what is added to it each frame would pile up
		this.head.roll = 0f;
		this.rightArm.pivotY = 2f;
		this.leftArm.pivotY = 2f;
		float lean = 0f;
		float hold = calm;
		stance(time, hold);
		if (entity instanceof BartenderEntity) {
			groove += ((ClubSound.playing() ? 1f : 0f) - groove) * 0.04f;
			lean = bartender(time, hold, Math.max(near * 0.7f, serve));
		} else if (entity instanceof MechanicEntity) {
			lean = mechanic(time, hold, Math.max(near * 0.7f, serve));
		} else if (entity instanceof CarDealerEntity) {
			lean = dealer(time, hold, near);
		}
		bend(lean);
		if (entity.handSwingProgress > 0f) {
			// A punch: the arm drawn back and driven out, the shoulders into it
			float punch = MathHelper.sin(entity.handSwingProgress * MathHelper.PI);
			this.rightArm.pitch = -1.6f * punch;
			this.body.yaw = -0.3f * punch;
		}
		this.hat.copyTransform(this.head);
	}

	/** What all of them do: breathe, shift from foot to foot, turn the shoulders and tilt the head a little. */
	private void stance(float t, float w) {
		float breath = MathHelper.sin(t * TAU / 84f);
		float shift = MathHelper.sin(t * TAU / 260f);
		float turn = MathHelper.sin(t * TAU / 310f + 1f);
		this.rightArm.pivotY -= 0.18f * breath * w;
		this.leftArm.pivotY -= 0.18f * breath * w;
		this.rightArm.roll += 0.02f * breath * w;
		this.leftArm.roll -= 0.02f * breath * w;
		this.body.yaw += 0.06f * turn * w;
		this.head.yaw -= 0.03f * turn * w;
		this.rightLeg.pitch += 0.05f * shift * w;
		this.leftLeg.pitch -= 0.05f * shift * w;
		this.rightLeg.roll += 0.025f * shift * w;
		this.leftLeg.roll += 0.025f * shift * w;
		this.head.roll += 0.05f * MathHelper.sin(t * TAU / 140f) * w;
		this.head.pitch += 0.03f * MathHelper.sin(t * TAU / 190f + 2f) * w;
		this.head.yaw += 0.06f * MathHelper.sin(t * TAU / 230f) * w;
	}

	/** The salesman: reads his clipboard and notes on it, and greets whoever comes near with an open hand. */
	private float dealer(float t, float w, float near) {
		float c = cycle(t, 520f);
		float read = window(c, 0.12f, 0.52f, 0.05f) * (1f - 0.85f * near) * w;
		float write = window(c, 0.2f, 0.46f, 0.05f) * read;
		float greet = near * w;
		float lean = 0.07f * read;

		reach(this.leftArm, -0.85f, 0.35f, 0.05f, read);
		this.head.pitch += 0.38f * read;
		float scribble = MathHelper.sin(t * 0.55f);
		reach(this.rightArm, -1.15f + 0.05f * MathHelper.sin(t * 1.1f), -0.55f + 0.07f * scribble, -0.1f, write);

		// An open hand held out to the customer, turning a little as he speaks, and a nod
		reach(this.rightArm, -1.0f + 0.07f * MathHelper.sin(t * 0.12f), 0.5f, 0.15f * MathHelper.sin(t * 0.17f), greet);
		this.head.pitch += 0.1f * Math.max(0f, MathHelper.sin(t * TAU / 70f)) * greet;
		return lean;
	}

	/** The mechanic: hand on hip, rubs his hands, leans in to look closely, wipes his brow. Turns to a customer. */
	private float mechanic(float t, float w, float attend) {
		float c = cycle(t, 640f);
		float rub = window(c, 0.30f, 0.40f, 0.04f) * (1f - attend);
		float inspect = window(c, 0.44f, 0.64f, 0.05f) * (1f - attend);
		float brow = window(c, 0.72f, 0.82f, 0.05f) * (1f - attend);
		float akimbo = MathHelper.clamp(1f - rub - inspect - brow, 0f, 1f) * (1f - attend);
		float lean = 0.42f * inspect * w;

		reach(this.leftArm, 0.15f, 0.1f, -0.65f, akimbo * w);
		if (this.spanner != null) {
			this.spanner.yaw = 0.3f * MathHelper.sin(t * 0.07f) * akimbo * w;
		}

		float rubbing = MathHelper.sin(t * 0.9f);
		reach(this.rightArm, -1.05f + 0.1f * rubbing, -0.6f, 0f, rub * w);
		reach(this.leftArm, -1.05f - 0.1f * rubbing, 0.6f, 0f, rub * w);
		this.head.pitch += 0.2f * rub * w;

		// Bent over the work: one hand steadies, the other turns the spanner a notch at a time
		float notch = MathHelper.sin(t * 0.45f);
		reach(this.rightArm, -1.1f + 0.15f * notch, -0.25f, 0f, inspect * w);
		reach(this.leftArm, -1.2f, 0.3f, 0f, inspect * w);
		this.head.pitch += 0.5f * inspect * w;
		if (this.spanner != null) {
			this.spanner.yaw += (0.55f * notch - this.spanner.yaw) * inspect * w;
		}

		// The forearm across the forehead
		reach(this.leftArm, -2.45f, 0.4f + 0.25f * MathHelper.sin(t * 0.5f), 0f, brow * w);
		this.head.pitch -= 0.12f * brow * w;

		// A customer: the other hand held out to him, the spanner put still
		reach(this.leftArm, -1.0f, -0.4f, 0f, attend * w);
		this.head.pitch += 0.1f * Math.max(0f, MathHelper.sin(t * TAU / 80f)) * attend * w;
		return lean;
	}

	/** The barman: polishes the bottle with a cloth, pours for a customer, and keeps his head to the music. */
	private float bartender(float t, float w, float attend) {
		float c = cycle(t, 600f);
		float polish = window(c, 0.05f, 0.38f, 0.05f) * (1f - attend) * w;
		float pourCycle = cycle(t, 170f);
		float pour = window(pourCycle, 0.08f, 0.8f, 0.2f) * attend * w;
		float circle = t * TAU / 38f;

		// Cloth hand circling over the bottle held up in the other
		reach(this.rightArm, -0.8f, -0.4f, 0f, polish);
		reach(this.leftArm, -1.0f + 0.12f * MathHelper.sin(circle), 0.55f + 0.14f * MathHelper.cos(circle), 0f, polish);
		this.head.pitch += 0.15f * polish;

		reach(this.rightArm, -1.15f, -0.3f, 0f, pour);
		reach(this.leftArm, -0.9f, 0.5f, 0f, pour * 0.8f);
		if (this.bottle != null) {
			this.bottle.pitch = 1.9f * pour;
		}
		this.head.pitch += 0.12f * pour;
		// Waiting on a customer, with the bottle held ready
		reach(this.rightArm, -0.9f, -0.3f, 0f, attend * w * (1f - pour));

		float beat = TAU * ClubSound.clock(t) / Club.BEAT;
		float g = groove * w;
		this.head.pitch += 0.07f * (0.5f + 0.5f * MathHelper.cos(beat)) * g;
		this.rightLeg.roll += 0.04f * MathHelper.sin(beat * 0.5f) * g;
		this.leftLeg.roll += 0.04f * MathHelper.sin(beat * 0.5f) * g;
		this.rightLeg.pitch -= 0.12f * Math.max(0f, MathHelper.sin(beat * 0.5f)) * g;
		return 0f;
	}

	/** Bends the figure forward from the hips, the head and shoulders carried with it. */
	private void bend(float angle) {
		float sin = MathHelper.sin(angle);
		float cos = MathHelper.cos(angle);
		this.body.pitch = angle;
		this.body.pivotY = 12f - 12f * cos;
		this.body.pivotZ = -12f * sin;
		this.head.pivotY = this.body.pivotY;
		this.head.pivotZ = this.body.pivotZ;
		this.rightArm.pivotY += this.body.pivotY + 2f * cos - 2f;
		this.leftArm.pivotY += this.body.pivotY + 2f * cos - 2f;
		this.rightArm.pivotZ = this.body.pivotZ + 2f * sin;
		this.leftArm.pivotZ = this.body.pivotZ + 2f * sin;
	}

	/** Takes an arm part of the way to a pose. */
	private static void reach(ModelPart part, float pitch, float yaw, float roll, float amount) {
		part.pitch += (pitch - part.pitch) * amount;
		part.yaw += (yaw - part.yaw) * amount;
		part.roll += (roll - part.roll) * amount;
	}

	private static float cycle(float time, float length) {
		return MathHelper.floorMod(time, length) / length;
	}

	/** 0 before a, 1 between a+fade and b-fade, 0 after b: eased at both ends. */
	private static float window(float c, float a, float b, float fade) {
		return smooth((c - a) / fade) * (1f - smooth((c - (b - fade)) / fade));
	}

	private static float smooth(float x) {
		float t = MathHelper.clamp(x, 0f, 1f);
		return t * t * (3f - 2f * t);
	}
}
