package dev.hoi.client.mixin.loading;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.hoi.client.loading.LoadingDownload;
import dev.hoi.client.loading.LoadingScreen;
import net.minecraft.client.resources.server.DownloadedPackSource;
import net.minecraft.util.HttpUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DownloadedPackSource.class)
public abstract class LoadingPack {
    @ModifyReturnValue(method = "createDownloadNotifier", at = @At("RETURN"))
    private HttpUtil.DownloadProgressListener hoiReadProgress(HttpUtil.DownloadProgressListener listener) { return new LoadingDownload(listener, LoadingScreen.hoi()); }
}
