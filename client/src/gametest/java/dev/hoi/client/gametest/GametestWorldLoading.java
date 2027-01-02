package dev.hoi.client.gametest;

import dev.hoi.client.loading.LoadingScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.impl.client.gametest.world.TestWorldBuilderImpl;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TestWorldBuilderImpl.class)
abstract class GametestWorldLoading {
    @Shadow @Final private ClientGameTestContext context;
    @Inject(method = "create", at = @At("RETURN"))
    private void hoi$waitForLoadingScreen(CallbackInfoReturnable<TestSingleplayerContext> info) {
        context.waitFor(client -> !LoadingScreen.shown(), 400);
    }
}
