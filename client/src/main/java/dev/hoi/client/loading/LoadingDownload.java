package dev.hoi.client.loading;

import java.util.OptionalLong;
import net.minecraft.util.HttpUtil;

public record LoadingDownload(HttpUtil.DownloadProgressListener original, boolean hoi) implements HttpUtil.DownloadProgressListener {
    public static final int SILENCE = 30_000;
    private static volatile boolean active;
    private static volatile long received, total;
    static boolean active() { return active; }
    static float progress() { return active && total > 0 ? (float)received / total : 0; }
    static void reset() { active = false; received = total = 0; }
    @Override public void requestStart() { received = total = 0; active = true; original.requestStart(); }
    @Override public void downloadStart(OptionalLong size) { total = size.orElse(0); original.downloadStart(size); }
    @Override public void downloadedBytes(long bytes) { received = bytes; original.downloadedBytes(bytes); }
    @Override public void requestFinished(boolean success) { reset(); original.requestFinished(success); }
}
