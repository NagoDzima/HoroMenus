package io.github.holomenus.mixin;

import io.github.holomenus.server.MenuTracker;
import java.util.OptionalInt;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The server only knows a menu's title at the moment it is opened
 * (it goes straight into the open-screen packet), so we grab it here.
 * Both overloads are hooked; require = 0 so a missing one never crashes the game.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {

    @Inject(method = "openMenu(Lnet/minecraft/world/MenuProvider;)Ljava/util/OptionalInt;",
            at = @At("HEAD"), require = 0)
    private void holomenus$captureTitle(MenuProvider provider, CallbackInfoReturnable<OptionalInt> cir) {
        MenuTracker.captureOpen((ServerPlayer) (Object) this, provider);
    }

    @Inject(method = "openMenu(Lnet/minecraft/world/MenuProvider;Ljava/util/function/Consumer;)Ljava/util/OptionalInt;",
            at = @At("HEAD"), require = 0)
    private void holomenus$captureTitleExtra(MenuProvider provider, Consumer<RegistryFriendlyByteBuf> extraData,
                                             CallbackInfoReturnable<OptionalInt> cir) {
        MenuTracker.captureOpen((ServerPlayer) (Object) this, provider);
    }
}
