package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Visuals;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Weather & Time: the weather the client draws. Everything that shows rain -
 * the sky, the drops, the splashes and the sound - asks these two methods how
 * hard it rains, so answering here changes all of it and nothing else. The
 * integrated server's world is a World too and is left alone.
 */
@Mixin(Level.class)
public class WeatherMixin {
	@Inject(method = "getRainLevel", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$rain(float delta, CallbackInfoReturnable<Float> cir) {
		if (!((Object) this instanceof ClientLevel)) return;
		Float rain = Visuals.rainOverride();
		if (rain != null) cir.setReturnValue(rain);
	}

	@Inject(method = "getThunderLevel", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$thunder(float delta, CallbackInfoReturnable<Float> cir) {
		if (!((Object) this instanceof ClientLevel)) return;
		Float thunder = Visuals.thunderOverride();
		if (thunder != null) cir.setReturnValue(thunder);
	}
}
