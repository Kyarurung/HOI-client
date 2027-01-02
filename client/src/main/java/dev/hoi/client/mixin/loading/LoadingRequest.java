package dev.hoi.client.mixin.loading;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.hoi.client.loading.LoadingDownload;
import java.net.URLConnection;
import net.minecraft.util.HttpUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(HttpUtil.class)
public abstract class LoadingRequest {
    @ModifyExpressionValue(method = "downloadFile", at = @At(value = "INVOKE", target = "Ljava/net/URL;openConnection(Ljava/net/Proxy;)Ljava/net/URLConnection;"))
    private static URLConnection hoiEndSilence(URLConnection request, @Local(argsOnly = true) HttpUtil.DownloadProgressListener listener) {
        if (listener instanceof LoadingDownload download && download.hoi()) {
            request.setConnectTimeout(LoadingDownload.SILENCE);
            request.setReadTimeout(LoadingDownload.SILENCE);
        }
        return request;
    }
}
