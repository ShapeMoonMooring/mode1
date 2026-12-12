package dev.golfgti.client.render;

import dev.golfgti.client.config.GolfGtiConfig;
import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteProvider;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleFactory;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.SimpleParticleType;

/** Glowing fire sprite drawn additively: flames, exhaust backfire jets, blast fireballs and the flash of an explosion. */
public class FlameParticle extends SpriteBillboardParticle {
	/** growth is the scale multiplier per tick; flicker is how much the brightness wavers. */
	public record Look(float size, int life, float growth, float rise, float drag, float flicker, boolean spin) {
	}

	public static final Look FLAME = new Look(0.26f, 12, 0.97f, 0.012f, 0.92f, 0.25f, false);
	public static final Look BACKFIRE = new Look(0.3f, 5, 1.1f, 0.0f, 0.8f, 0.1f, false);
	public static final Look FIREBALL = new Look(1.7f, 18, 1.045f, 0.004f, 0.9f, 0.1f, true);
	public static final Look FLASH = new Look(3.5f, 4, 1.08f, 0f, 1f, 0f, false);

	private final SpriteProvider sprites;
	private final float flicker;
	private final float spin;
	private final float scaleStep;

	protected FlameParticle(ClientWorld world, double x, double y, double z, double vx, double vy, double vz,
			SpriteProvider sprites, Look look) {
		super(world, x, y, z);
		this.sprites = sprites;
		this.velocityX = vx;
		this.velocityY = vy;
		this.velocityZ = vz;
		float base = look.size() * (0.75f + this.random.nextFloat() * 0.5f);
		this.scale = base;
		this.maxAge = look.life() + this.random.nextInt(Math.max(1, look.life() / 3));
		this.gravityStrength = -look.rise() * 25f;
		this.velocityMultiplier = look.drag();
		this.collidesWithWorld = false;
		this.flicker = look.flicker();
		this.spin = look.spin() ? (this.random.nextFloat() - 0.5f) * 0.08f : 0f;
		this.angle = look.spin() ? this.random.nextFloat() * 6.2832f : 0f;
		this.prevAngle = this.angle;
		this.scaleStep = look.growth();
		setSprite(sprites.getSprite(0, this.maxAge));
	}

	@Override
	public void tick() {
		this.prevAngle = this.angle;
		super.tick();
		if (!this.dead) {
			setSprite(this.sprites.getSprite(this.age, this.maxAge));
			this.angle += this.spin;
			this.scale *= this.scaleStep;
			float left = 1f - (float) this.age / this.maxAge;
			this.alpha = Math.min(1f, left * 1.6f) * (1f - this.flicker * this.random.nextFloat());
		}
	}

	@Override
	protected int getBrightness(float tint) {
		return 0xF000F0;
	}

	@Override
	public ParticleTextureSheet getType() {
		return FxSheet.ADDITIVE;
	}

	public record Factory(FabricSpriteProvider sprites, Look look) implements ParticleFactory<SimpleParticleType> {
		@Override
		public Particle createParticle(SimpleParticleType type, ClientWorld world, double x, double y, double z, double vx, double vy, double vz) {
			if (!GolfGtiConfig.get().particles.keep(world.random)) {
				return null;
			}
			return new FlameParticle(world, x, y, z, vx, vy, vz, this.sprites, this.look);
		}
	}
}
