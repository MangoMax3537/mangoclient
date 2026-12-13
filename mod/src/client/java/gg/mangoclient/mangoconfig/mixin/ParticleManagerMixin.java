package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Pvp;
import gg.mangoclient.mangoconfig.Visuals;
import net.minecraft.entity.Entity;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleType;
import net.minecraft.particle.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * No Explosions: crystal, TNT and wind charge particles never spawn.
 *
 * Every explosion the client hears about becomes a particle through this one
 * method, so cancelling here catches them all - and returning null is a value
 * vanilla already hands back when a particle is out of range, so every caller
 * copes with it.
 *
 * Particles (Visuals) hooks in at the same places: effects it hides never
 * spawn, every finished particle passes one more method on its way into the
 * world where it can be thinned out, and crit and sharpness bursts can be
 * started more than once.
 */
@Mixin(ParticleManager.class)
public class ParticleManagerMixin {
	@Inject(
		method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)"
			+ "Lnet/minecraft/client/particle/Particle;",
		at = @At("HEAD"), cancellable = true)
	private void mangoconfig$noExplosions(ParticleEffect parameters, double x, double y, double z,
			double velocityX, double velocityY, double velocityZ, CallbackInfoReturnable<Particle> cir) {
		if (Visuals.dropEffect(parameters)) {
			cir.setReturnValue(null);
			return;
		}
		if (!Pvp.noExplosions.value) return;
		ParticleType<?> type = parameters.getType();
		if (type == ParticleTypes.EXPLOSION || type == ParticleTypes.EXPLOSION_EMITTER) {
			cir.setReturnValue(null);
			return;
		}
		// The wind charge ones only exist from 1.20.5, so they go by name.
		net.minecraft.util.Identifier id = gg.mangoclient.mangoconfig.compat.Bridge.particleId(type);
		if (id != null && "minecraft".equals(id.getNamespace()) && WIND.contains(id.getPath())) {
			cir.setReturnValue(null);
		}
	}

	@Unique
	private static final java.util.Set<String> WIND = java.util.Set.of(
		"gust", "small_gust", "gust_emitter_large", "gust_emitter_small");

	@Unique
	private boolean mangoconfig$repeating;

	@Inject(method = "addParticle(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$thinOut(Particle particle, CallbackInfo ci) {
		if (Visuals.dropParticle(particle)) ci.cancel();
	}

	@Inject(method = "addEmitter(Lnet/minecraft/entity/Entity;Lnet/minecraft/particle/ParticleEffect;)V",
		at = @At("HEAD"))
	private void mangoconfig$moreHitParticles(Entity entity, ParticleEffect effect, CallbackInfo ci) {
		if (mangoconfig$repeating) return;
		int extra = Visuals.extraHitBursts(effect);
		if (extra <= 0) return;
		mangoconfig$repeating = true;
		try {
			for (int i = 0; i < extra; i++) ((ParticleManager) (Object) this).addEmitter(entity, effect);
		} finally {
			mangoconfig$repeating = false;
		}
	}
}
