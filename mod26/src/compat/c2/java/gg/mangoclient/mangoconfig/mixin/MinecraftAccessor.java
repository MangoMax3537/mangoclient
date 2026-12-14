package gg.mangoclient.mangoconfig.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.services.ProfileResult;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.server.Services;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.net.Proxy;
import java.util.concurrent.CompletableFuture;

/** What the in-game account switcher replaces when it signs in as another account (see Compat.switchSession). 26.3. */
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
