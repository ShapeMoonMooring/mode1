package dev.golfgti.client.render;

import dev.golfgti.client.config.GolfGtiConfig;
import dev.golfgti.village.Stream;
import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteProvider;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleFactory;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.SimpleParticleType;

/**
 * A thrown droplet of water or clod of earth (or clump of snow) that falls and is gone when it lands. Water is
 * drawn as a bead when it is slow and as a drop, then a streak, as it gets faster, always tail first.
 */
public class DropletParticle extends SpriteBillboardParticle {
	/** What a droplet is: water, a clod of earth, the yellow stream of the acts of love or its white spurts. */
	public static final int WATER = 0, CLOD = 1, STREAM = 2, SPURT = 3;
	private final boolean clod;
	private final int kind;
	private final FabricSpriteProvider sprites;
	private final int bead;
	private float facing;

	private DropletParticle(ClientWorld world, double x, double y, double z, double vx, double vy, double vz,
			FabricSpriteProvider sprites, int kind) {
		super(world, x, y, z);
		this.kind = kind;
		this.clod = kind == CLOD;
		this.sprites = sprites;
		this.velocityX = vx;
		this.velocityY = vy;
		this.velocityZ = vz;
		this.collidesWithWorld = true;
		this.gravityStrength = 1f;
		this.velocityMultiplier = 0.98f;
		this.bead = this.random.nextInt(2);
		if (clod) {
			setSprite(sprites.getSprite(this.random));
			this.scale = 0.045f + this.random.nextFloat() * 0.05f;
			this.maxAge = 22 + this.random.nextInt(16);
			int rgb = SmokeParticle.groundColour(world, x, y, z);
			float tone = 0.8f + this.random.nextFloat() * 0.3f;
			setColor((rgb >> 16 & 255) / 255f * tone, (rgb >> 8 & 255) / 255f * tone, (rgb & 255) / 255f * tone);
			this.angle = this.random.nextFloat() * 6.2832f;
			this.prevAngle = this.angle;
		} else if (kind == STREAM || kind == SPURT) {
			// Thrown from one body to another: it is in the air as long as the server worked its speed for, and is gone where it lands
			setSprite(sprites.getSprite(this.bead, 3));
			this.scale = 0.05f + this.random.nextFloat() * 0.03f;
			this.maxAge = Stream.FLIGHT;
			if (kind == STREAM) {
				setColor(1f, 0.86f + 0.08f * this.random.nextFloat(), 0.22f);
				this.alpha = 0.85f;
			} else {
				setColor(1f, 1f, 0.96f);
				this.alpha = 0.95f;
			}
		} else {
			setSprite(sprites.getSprite(frame(), 3));
			this.scale = 0.04f + this.random.nextFloat() * 0.035f;
			this.maxAge = 12 + this.random.nextInt(10);
			setColor(0.85f, 0.93f, 1f);
			this.alpha = 0.9f;
		}
	}

	private int frame() {
		double speed = Math.sqrt(this.velocityX * this.velocityX + this.velocityY * this.velocityY + this.velocityZ * this.velocityZ);
		return speed > 0.32 ? 3 : speed > 0.18 ? 2 : this.bead;
	}

	@Override
	public void tick() {
		this.prevAngle = this.angle;
		super.tick();
		if (this.onGround) {
			markDead();
		} else if (this.clod) {
			this.angle += 0.3f;
		} else if (this.kind == STREAM || this.kind == SPURT) {
			setSprite(this.sprites.getSprite(this.bead, 3));
		} else {
			setSprite(this.sprites.getSprite(frame(), 3));
			float left = 1f - (float) this.age / this.maxAge;
			this.alpha = 0.9f * Math.min(1f, left * 3f);
		}
	}

	@Override
	public void buildGeometry(VertexConsumer consumer, Camera camera, float tickDelta) {
		if (!this.clod) {
			this.facing = Streak.roll(camera, this.velocityX, this.velocityY, this.velocityZ, this.facing);
			this.angle = this.facing;
			this.prevAngle = this.facing;
		}
		super.buildGeometry(consumer, camera, tickDelta);
	}

	@Override
	public ParticleTextureSheet getType() {
		return this.clod ? ParticleTextureSheet.PARTICLE_SHEET_OPAQUE : ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;
	}

	public record Factory(FabricSpriteProvider sprites, int kind) implements ParticleFactory<SimpleParticleType> {
		@Override
		public Particle createParticle(SimpleParticleType type, ClientWorld world, double x, double y, double z, double vx, double vy, double vz) {
			if (!GolfGtiConfig.get().particles.keep(world.random)) {
				return null;
			}
			return new DropletParticle(world, x, y, z, vx, vy, vz, this.sprites, this.kind);
		}
	}
}
