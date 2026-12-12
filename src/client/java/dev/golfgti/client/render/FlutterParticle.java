package dev.golfgti.client.render;

import dev.golfgti.client.config.GolfGtiConfig;
import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteProvider;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleFactory;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.util.math.MathHelper;

/** Small things that drift: bubbles of fizz that rise and wobble, and loose threads of cloth that turn as they fall. */
public class FlutterParticle extends SpriteBillboardParticle {
	/** size and life are base values; lift is the rise per tick (negative sinks); sway is how far it wanders sideways. */
	public record Look(float size, int life, float r, float g, float b, float lift, float sway, float spin) {
	}

	public static final Look FIZZ = new Look(0.028f, 18, 1f, 0.94f, 0.68f, 0.004f, 0.004f, 0f);
	public static final Look FIBRE = new Look(0.03f, 36, 1f, 1f, 1f, -0.0022f, 0.003f, 0.12f);

	private final float sway;
	private final float spin;
	private final float phase;

	private FlutterParticle(ClientWorld world, double x, double y, double z, double vx, double vy, double vz, FabricSpriteProvider sprites, Look look) {
		super(world, x, y, z);
		this.velocityX = vx;
		this.velocityY = vy;
		this.velocityZ = vz;
		this.scale = look.size() * (0.7f + this.random.nextFloat() * 0.6f);
		this.maxAge = look.life() + this.random.nextInt(Math.max(1, look.life() / 2));
		this.gravityStrength = -look.lift() * 25f;
		this.velocityMultiplier = 0.9f;
		this.collidesWithWorld = true;
		this.sway = look.sway();
		this.spin = (this.random.nextFloat() - 0.5f) * 2f * look.spin();
		this.phase = this.random.nextFloat() * 6.2832f;
		this.angle = this.random.nextFloat() * 6.2832f;
		this.prevAngle = this.angle;
		float tone = 0.92f + this.random.nextFloat() * 0.08f;
		setColor(look.r() * tone, look.g() * tone, look.b() * tone);
		setSprite(sprites.getSprite(this.random));
	}

	@Override
	public void tick() {
		this.prevAngle = this.angle;
		super.tick();
		if (this.dead) {
			return;
		}
		this.angle += this.spin;
		this.velocityX += MathHelper.sin(this.age * 0.5f + this.phase) * this.sway;
		this.velocityZ += MathHelper.cos(this.age * 0.43f + this.phase) * this.sway;
		float left = 1f - (float) this.age / this.maxAge;
		this.alpha = Math.min(1f, left * 3f);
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
			return new FlutterParticle(world, x, y, z, vx, vy, vz, this.sprites, this.look);
		}
	}
}
