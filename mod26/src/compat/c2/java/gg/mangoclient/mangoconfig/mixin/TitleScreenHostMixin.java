package gg.mangoclient.mangoconfig.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.platform.InputConstants;
import gg.mangoclient.mangoconfig.MangoTitleScreen;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MangoClient's home screen drawn on vanilla's own title screen (26.3, Compat.TITLE_IN_PLACE), instead of replacing it: mods that
 * hang their UI on the real title screen (proxy widgets, Screen render hooks, anything added in init) keep working. Vanilla's
 * buttons are hidden and drawn in our look (MangoTitleScreen.hostInit/adopt); vanilla still draws the panorama, but not its logo,
 * splash text and version line; ours is drawn right before Screen.extractRenderState, so every remaining widget is on top. The
 * friends overlay draws this screen under itself (with the mouse at -1, -1): ours comes along.
 */
@Mixin(TitleScreen.class)
public class TitleScreenHostMixin {
	@Unique
	private MangoTitleScreen mangoconfig$home;

	@Unique
	private MangoTitleScreen mangoconfig$home() {
		if (mangoconfig$home == null) mangoconfig$home = MangoTitleScreen.attachTo((Screen) (Object) this);
		return mangoconfig$home;
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void mangoconfig$init(CallbackInfo ci) {
		mangoconfig$home().hostInit();
	}

	@Inject(method = "extractRenderState", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/screens/Screen;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V"))
	private void mangoconfig$draw(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		mangoconfig$home().hostRender(ctx, mouseX, mouseY);
	}

	// Vanilla's logo, splash text and version line: ours has its own mango, wordmark and footer.
	@WrapWithCondition(method = "extractRenderState", require = 0, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/components/LogoRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IF)V"))
	private boolean mangoconfig$logo(LogoRenderer logo, GuiGraphicsExtractor ctx, int width, float alpha) {
		return false;
	}

	@WrapWithCondition(method = "extractRenderState", require = 0, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/components/SplashRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;ILnet/minecraft/client/gui/Font;F)V"))
	private boolean mangoconfig$splash(SplashRenderer splash, GuiGraphicsExtractor ctx, int width, Font font, float alpha) {
		return false;
	}

	@WrapWithCondition(method = "extractRenderState", require = 0, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V"))
	private boolean mangoconfig$version(GuiGraphicsExtractor ctx, Font font, String text, int x, int y, int colour) {
		return false;
	}

	// Realms' notification icons sit at vanilla's Realms button, under our column: off, as on the replacing title screen.
	@Inject(method = "realmsNotificationsEnabled", at = @At("HEAD"), cancellable = true, require = 0)
	private void mangoconfig$noRealmsNotifications(CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(false);
	}

	// Our buttons first; everything else (other mods' widgets) as vanilla handles it. Since 26.3 (SDL) the left button is 1, not
	// GLFW's 0: InputConstants says which.
	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$click(MouseButtonEvent click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
		if (click.button() == InputConstants.MOUSE_BUTTON_LEFT && mangoconfig$home().hostClick(click.x(), click.y())) cir.setReturnValue(true);
	}
}
