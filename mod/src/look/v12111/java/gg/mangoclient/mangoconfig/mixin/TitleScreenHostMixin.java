package gg.mangoclient.mangoconfig.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import gg.mangoclient.mangoconfig.MangoTitleScreen;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.LogoDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.SplashTextRenderer;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MangoClient's home screen drawn on vanilla's own title screen (1.21.11, Compat.TITLE_IN_PLACE), instead of replacing it: mods
 * that hang their UI on the real title screen (Essential's proxy widgets and its Screen.render hooks, anything added in init) keep
 * working. Vanilla's buttons are hidden and drawn in our look (MangoTitleScreen.hostInit/adopt); vanilla still draws the panorama,
 * but not its logo, splash text and version line; ours is drawn right before Screen.render, so every remaining widget is on top.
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

	@Inject(method = "render", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/screen/Screen;render(Lnet/minecraft/client/gui/DrawContext;IIF)V"))
	private void mangoconfig$draw(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		mangoconfig$home().hostRender(ctx, mouseX, mouseY);
	}

	// Vanilla's logo, splash text and version line: ours has its own mango, wordmark and footer.
	@WrapWithCondition(method = "render", require = 0, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/LogoDrawer;draw(Lnet/minecraft/client/gui/DrawContext;IF)V"))
	private boolean mangoconfig$logo(LogoDrawer logo, DrawContext ctx, int width, float alpha) {
		return false;
	}

	@WrapWithCondition(method = "render", require = 0, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/screen/SplashTextRenderer;render(Lnet/minecraft/client/gui/DrawContext;ILnet/minecraft/client/font/TextRenderer;F)V"))
	private boolean mangoconfig$splash(SplashTextRenderer splash, DrawContext ctx, int width, TextRenderer font, float alpha) {
		return false;
	}

	@WrapWithCondition(method = "render", require = 0, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/DrawContext;drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Ljava/lang/String;III)V"))
	private boolean mangoconfig$version(DrawContext ctx, TextRenderer font, String text, int x, int y, int colour) {
		return false;
	}

	// Realms' notification icons sit at vanilla's Realms button, under our column: off, as on the replacing title screen.
	@Inject(method = "isRealmsNotificationsGuiDisplayed", at = @At("HEAD"), cancellable = true, require = 0)
	private void mangoconfig$noRealmsNotifications(CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(false);
	}

	// Our buttons first; everything else (other mods' widgets) as vanilla handles it.
	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$click(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
		if (click.button() == 0 && mangoconfig$home().hostClick(click.x(), click.y())) cir.setReturnValue(true);
	}
}
