package gg.mangoclient.mangoconfig.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.ProfileResult;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.server.Services;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.net.Proxy;
import java.util.concurrent.CompletableFuture;

/** What the in-game account switcher replaces when it signs in as another account (see Compat.switchSession). 26.1-26.2: the profile result is still authlib's yggdrasil one. The switcher itself stays off here (Compat.switchSession), the accessor only keeps the families alike. */
@Mixin(Minecraft.class)
public interface MinecraftAccessor {
	@Mutable
	@Accessor("user")
	void mangoconfig$setUser(User user);

	@Mutable
	@Accessor("profileFuture")
	void mangoconfig$setProfileFuture(CompletableFuture<ProfileResult> future);

	@Mutable
	@Accessor("userApiService")
	void mangoconfig$setUserApiService(UserApiService service);

	@Mutable
	@Accessor("userPropertiesFuture")
	void mangoconfig$setUserPropertiesFuture(CompletableFuture<UserApiService.UserProperties> future);

	@Mutable
	@Accessor("profileKeyPairManager")
	void mangoconfig$setProfileKeyPairManager(ProfileKeyPairManager manager);

	@Accessor("services")
	Services mangoconfig$services();

	@Accessor("proxy")
	Proxy mangoconfig$proxy();
}
