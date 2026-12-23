package com.murthinext.ae2pr.item.dense_matter_cannon;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
final class SingularityConvergeFX extends TextureSheetParticle {

    private final SpriteSet sprites;
    private float baseSize;

    private SingularityConvergeFX(
            ClientLevel level,
            double x,
            double y,
            double z,
            double vx,
            double vy,
            double vz,
            SpriteSet spriteSet) {
        super(level, x, y, z);
        this.sprites = spriteSet;
        this.hasPhysics = false;
        this.gravity = 0.0F;
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.lifetime = 7;
        // 复用原版 DragonBreathParticle 紫红色系染色
        this.rCol = Mth.nextFloat(this.random, 0.7176471F, 0.8745098F);
        this.gCol = 0.0F;
        this.bCol = Mth.nextFloat(this.random, 0.8235294F, 0.9764706F);
        this.baseSize = 0.075F + this.random.nextFloat() * 0.035F;
        this.quadSize = this.baseSize;
        this.alpha = 0.95F;
        this.setSpriteFromAge(spriteSet);
    }

    @Override
    public Particle scale(float factor) {
        this.baseSize *= factor;
        this.quadSize = this.baseSize;
        return this;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    protected int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;

        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }

        this.setSpriteFromAge(this.sprites);
        this.move(this.xd, this.yd, this.zd);
        this.xd *= 1.12D;
        this.yd *= 1.12D;
        this.zd *= 1.12D;
        float remain = 1.0F - (float) this.age / this.lifetime;
        this.quadSize = this.baseSize * (0.45F + 0.55F * remain);
        this.alpha = Math.min(1.0F, remain * 1.45F);
    }

    static final class Factory implements ParticleProvider<SimpleParticleType> {

        private final SpriteSet spriteSet;

        Factory(SpriteSet spriteSet) {
            this.spriteSet = spriteSet;
        }

        @Override
        public Particle createParticle(
                SimpleParticleType data,
                ClientLevel level,
                double x,
                double y,
                double z,
                double xSpeed,
                double ySpeed,
                double zSpeed) {
            return new SingularityConvergeFX(level, x, y, z, xSpeed, ySpeed, zSpeed, spriteSet);
        }
    }
}
