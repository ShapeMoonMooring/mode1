package dev.golfgti.client.render;

import dev.golfgti.client.config.GolfGtiConfig;
import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleFactory;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.util.math.BlockPos;

/** Billowing puff: exhaust, tyre smoke, engine smoke, steam, ground dust and spray mist. It plays its frames over its life, turns slowly, swells and thins out. */
public class SmokeParticle extends SpriteBillboardParticle {
	/** size and life are base values; tone is the tint; rise is lift per tick (negative gravity); spin is the turn per tick. */
	public record Look(float size, int life, float r, float g, float b, float alpha, float growth, float rise, float drag, float spin, boolean ground) {
	}

	public static final Look EXHAUST = new Look(0.12f, 15, 0.66f, 0.7f, 0.78f, 0.42f, 1.07f, 0.004f, 0.9f, 0.05f, false);
	public static final Look TIRE = new Look(0.42f, 34, 0.97f, 0.97f, 0.98f, 0.62f, 1.045f, 0.004f, 0.93f, 0.03f, false);
	public static final Look DARK = new Look(0.7f, 46, 0.2f, 0.2f, 0.22f, 0.72f, 1.04f, 0.012f, 0.95f, 0.02f, false);
	public static final Look STEAM = new Look(0.26f, 20, 0.95f, 0.97f, 1f, 0.34f, 1.07f, 0.02f, 0.94f, 0.04f, false);
	public static final Look DUST = new Look(0.34f, 22, 1f, 1f, 1f, 0.5f, 1.05f, 0.002f, 0.9f, 0.04f, true);
	public static final Look MIST = new Look(0.4f, 16, 0.86f, 0.92f, 1f, 0.3f, 1.06f, 0.0f, 0.88f, 0.02f, false);
	public static final Look WISP = new Look(0.2f, 38, 0.82f, 0.84f, 0.88f, 0.4f, 1.025f, 0.006f, 0.93f, 0.01f, false);

	private final SpriteProvider sprites;
	private final float startAlpha;
	private final float growth;
	private final float spin;

	protected SmokeParticle(ClientWorld world, double x, double y, double z, double vx, double vy, double vz,
			SpriteProvider sprites, Look look) {
		super(world, x, y, z);
		this.sprites = sprites;
		this.velocityX = vx;
		this.velocityY = vy;
		this.velocityZ = vz;
		this.scale = look.size() * (0.75f + this.random.nextFloat() * 0.5f);
		this.maxAge = look.life() + this.random.nextInt(Math.max(1, look.life() / 3));
		this.startAlpha = look.alpha() * (0.85f + this.random.nextFloat() * 0.15f);
		this.alpha = 0f;
		this.growth = look.growth();
		this.gravityStrength = -look.rise() * 25f;
		this.velocityMultiplier = look.drag();
		this.collidesWithWorld = false;
		this.angle = this.random.nextFloat() * 6.2832f;
		this.prevAngle = this.angle;
		this.spin = (this.random.nextFloat() - 0.5f) * 2f * look.spin();
		float tone = 0.9f + this.random.nextFloat() * 0.1f;
		float r = look.r();
		float g = look.g();
		float b = look.b();
		if (look.ground()) {
			int rgb = groundColour(world, x, y, z);
			r = ((rgb >> 16 & 255) / 255f) * 0.8f + 0.12f;
			g = ((rgb >> 8 & 255) / 255f) * 0.8f + 0.12f;
			b = ((rgb & 255) / 255f) * 0.8f + 0.12f;
		}
		setColor(r * tone, g * tone, b * tone);
		setSprite(sprites.getSprite(0, this.maxAge));
	}

	/** Map colour of the block under a point, or a neutral dust colour when there is none. */
	public static int groundColour(ClientWorld world, double x, double y, double z) {
		BlockPos pos = BlockPos.ofFloored(x, y - 0.4, z);
		BlockState state = world.getBlockState(pos);
		int rgb = state.getMapColor(world, pos).color;
		return rgb == 0 || state.getMapColor(world, pos) == MapColor.CLEAR ? 0xA89A84 : rgb;
	}

	@Override
	public void tick() {
		this.prevAngle = this.angle;
		super.tick();
		if (!this.dead) {
			setSprite(this.sprites.getSprite(this.age, this.maxAge));
			this.angle += this.spin;
			this.scale *= this.growth;
			float left = 1f - (float) this.age / this.maxAge;
			float fade = left * left * (3f - 2f * left);
			this.alpha = this.startAlpha * Math.min(1f, (this.age + 1) / 3f) * fade;
		}
	}

	@Override
	public ParticleTextureSheet getType() {
		return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;
	}

	public record Factory(FabricSpriteProvider sprites, Look look) implements ParticleFactory<SimpleParticleType> {
		@Override
		public Particle createParticle(SimpleParticleType type, ClientWorld world, double x, double y, double z, double vx, double vy, double vz) {
			if (!GolfGtiConfig.get().particles.keep(world.random)) {
				return null;
			}
			return new SmokeParticle(world, x, y, z, vx, vy, vz, this.sprites, this.look);
		}
	}
}
