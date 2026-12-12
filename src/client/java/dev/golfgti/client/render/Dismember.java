package dev.golfgti.client.render;

import dev.golfgti.client.mixin.ModelPartAccessor;
import dev.golfgti.client.mixin.QuadrupedEntityModelAccessor;
import dev.golfgti.entity.CorpseEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.WeakHashMap;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.model.QuadrupedEntityModel;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;

/**
 * Draws a body without the parts it has lost, or one of those parts by itself, by hiding the rest of the creature's
 * own model for the length of one drawing. Two-legged and four-legged models are known by their build. Any model
 * made of named parts is read by those names, however deep they sit in it: a head is a head, and whatever is called
 * a leg, an arm, a wing, a fin, a tentacle or a claw is a limb, so that spiders, bees, squid, frogs and the like come
 * apart as well. Of a creature with nothing of the kind, nothing is hidden, and its pieces are drawn as flesh.
 */
public final class Dismember {
	/** What a model is made of: its head and limbs by the piece they are, and the rest of it under 0. */
	private static final class Layout {
		final Map<Integer, List<ModelPart>> parts = new HashMap<>();
		/** Where a part that sits inside others has its joint, those others' own included. */
		final Map<ModelPart, float[]> joints = new IdentityHashMap<>();
	}

	private static final Map<EntityModel<?>, Layout> LAYOUTS = new WeakHashMap<>();
	private static final List<ModelPart> UNSEEN = new ArrayList<>();
	private static final List<ModelPart> BARE = new ArrayList<>();
	private static int missing;
	private static int only;

	private Dismember() {
	}

	/** The next creature drawn is without these parts. */
	public static void whole(int parts) {
		missing = parts;
		only = 0;
	}

	/** Of the next creature drawn there is only this part. */
	public static void piece(int part) {
		only = part;
		missing = 0;
	}

	public static void done() {
		missing = 0;
		only = 0;
	}

	/** Called once the model of someone living is posed: what they have lost while they lived is left out as well. */
	public static void apply(EntityModel<?> model, int lost) {
		if (only != 0 || lost == 0) {
			apply(model);
			return;
		}
		int was = missing;
		missing |= lost;
		apply(model);
		missing = was;
	}

	/** Called once the model is posed. */
	public static void apply(EntityModel<?> model) {
		if (missing == 0 && only == 0) {
			return;
		}
		for (Map.Entry<Integer, List<ModelPart>> entry : layout(model).parts.entrySet()) {
			int part = entry.getKey();
			if (only != 0 ? part == only : (missing & part) == 0) {
				continue;
			}
			for (ModelPart hide : entry.getValue()) {
				if (part == 0) {
					// The trunk may hold the part that is drawn: only its own boxes are left out
					if (!hide.hidden) {
						hide.hidden = true;
						BARE.add(hide);
					}
				} else if (hide.visible) {
					hide.visible = false;
					UNSEEN.add(hide);
				}
			}
		}
	}

	/** Called once the creature is drawn: the model is shared with the living. */
	public static void restore() {
		for (ModelPart part : UNSEEN) {
			part.visible = true;
		}
		UNSEEN.clear();
		for (ModelPart part : BARE) {
			part.hidden = false;
		}
		BARE.clear();
	}

	/** The part of this model that a piece is drawn as, or null if the model has none such. */
	public static ModelPart find(EntityModel<?> model, int part) {
		List<ModelPart> found = layout(model).parts.get(part);
		return found == null || found.isEmpty() ? null : found.get(0);
	}

	/** Where that part's joint is in the model, in sixteenths of a block. */
	public static float[] joint(EntityModel<?> model, ModelPart part) {
		float[] joint = layout(model).joints.get(part);
		return joint != null ? joint : new float[] {part.pivotX, part.pivotY, part.pivotZ};
	}

	/** What this model is made of: its head and limbs under the piece each is, and the rest of it under 0. */
	public static Map<Integer, List<ModelPart>> parts(EntityModel<?> model) {
		return layout(model).parts;
	}

	private static Layout layout(EntityModel<?> model) {
		return LAYOUTS.computeIfAbsent(model, Dismember::read);
	}

	private static Layout read(EntityModel<?> model) {
		Layout layout = new Layout();
		Map<Integer, List<ModelPart>> parts = layout.parts;
		if (model instanceof BipedEntityModel<?> biped) {
			put(parts, CorpseEntity.HEAD, biped.head, biped.hat);
			put(parts, CorpseEntity.ARM_R, biped.rightArm);
			put(parts, CorpseEntity.ARM_L, biped.leftArm);
			put(parts, CorpseEntity.LEG_R, biped.rightLeg);
			put(parts, CorpseEntity.LEG_L, biped.leftLeg);
			put(parts, 0, biped.body);
			if (model instanceof CitizenModel citizen) {
				// What hangs from the trunk is the trunk's: left out with it, and not drawn beside a limb by itself
				put(parts, 0, citizen.trunk());
			}
			if (model instanceof PlayerEntityModel<?> player) {
				put(parts, CorpseEntity.ARM_R, player.rightSleeve);
				put(parts, CorpseEntity.ARM_L, player.leftSleeve);
				put(parts, CorpseEntity.LEG_R, player.rightPants);
				put(parts, CorpseEntity.LEG_L, player.leftPants);
				put(parts, 0, player.jacket);
			}
		} else if (model instanceof QuadrupedEntityModel<?>) {
			QuadrupedEntityModelAccessor legs = (QuadrupedEntityModelAccessor) model;
			put(parts, CorpseEntity.HEAD, legs.golfgti$head());
			put(parts, CorpseEntity.ARM_R, legs.golfgti$rightFrontLeg());
			put(parts, CorpseEntity.ARM_L, legs.golfgti$leftFrontLeg());
			put(parts, CorpseEntity.LEG_R, legs.golfgti$rightHindLeg());
			put(parts, CorpseEntity.LEG_L, legs.golfgti$leftHindLeg());
			put(parts, 0, legs.golfgti$body());
		} else if (model instanceof SinglePartEntityModel<?> single) {
			named(layout, single.getPart(), 0f, 0f, 0f, new int[1], 0);
		}
		return layout;
	}

	/**
	 * Which piece a part of this name is: {@link CorpseEntity#HEAD}, a limb, or 0 for the trunk and whatever else.
	 * A limb that is neither left nor right, as a squid's tentacles are, is given a place by its turn among them.
	 */
	static int pieceOf(String name, int turn) {
		if (name.equals("head") || name.startsWith("head_") && !name.contains("leg")) {
			return CorpseEntity.HEAD;
		}
		boolean loose = name.contains("tentacle") || name.contains("fin") && !name.contains("finger") || name.startsWith("rod");
		boolean limb = loose || name.contains("arm") || name.contains("wing") || name.contains("claw") || name.contains("leg") || name.contains("foot");
		if (!limb || name.contains("armor")) {
			return 0;
		}
		boolean upper = name.contains("arm") || name.contains("wing") || name.contains("claw") || name.contains("front") || name.contains("fore");
		boolean left = name.contains("left");
		boolean right = name.contains("right");
		if (loose || !left && !right) {
			return CorpseEntity.ARM_R << (turn & 3);
		}
		return upper ? left ? CorpseEntity.ARM_L : CorpseEntity.ARM_R : left ? CorpseEntity.LEG_L : CorpseEntity.LEG_R;
	}

	private static void named(Layout layout, ModelPart part, float x, float y, float z, int[] turn, int depth) {
		put(layout.parts, 0, part);
		if (depth > 6) {
			return;
		}
		// By name, so that the turn of each limb is the same every time
		for (Map.Entry<String, ModelPart> child : new TreeMap<>(((ModelPartAccessor) (Object) part).golfgti$children()).entrySet()) {
			ModelPart found = child.getValue();
			int piece = pieceOf(child.getKey(), turn[0]);
			float jx = x + found.pivotX;
			float jy = y + found.pivotY;
			float jz = z + found.pivotZ;
			if (piece == 0) {
				named(layout, found, jx, jy, jz, turn, depth + 1);
				continue;
			}
			if (piece != CorpseEntity.HEAD && (!child.getKey().contains("left") && !child.getKey().contains("right") || child.getKey().contains("tentacle") || child.getKey().contains("fin"))) {
				turn[0]++;
			}
			put(layout.parts, piece, found);
			layout.joints.put(found, new float[] {jx, jy, jz});
		}
	}

	private static void put(Map<Integer, List<ModelPart>> parts, int part, ModelPart... found) {
		List<ModelPart> list = parts.computeIfAbsent(part, key -> new ArrayList<>());
		for (ModelPart one : found) {
			list.add(one);
		}
	}
}
