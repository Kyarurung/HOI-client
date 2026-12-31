package dev.hoi.client.ui;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;

final class UiTextQuad implements VertexConsumer {
    private final float[] x = new float[8], y = new float[8], u = new float[8], v = new float[8];
    private int count, color;
    private float z;
    void widen(VertexConsumer buffer, float pixel, boolean letter) {
        if (count < 4) return;
        float acrossX = x[3] - x[0], acrossY = y[3] - y[0], downX = x[1] - x[0], downY = y[1] - y[0];
        float across = Mth.sqrt(acrossX * acrossX + acrossY * acrossY), down = Mth.sqrt(downX * downX + downY * downY);
        if (across == 0 || down == 0) return;
        float bold = count < 8 ? 0 : Math.max(0, ((x[4] - x[0]) * acrossX + (y[4] - y[0]) * acrossY) / across);
        float room = letter ? UiTextOutline.ROOM * pixel : pixel;
        for (int i = 0; i < 4; i++) {
            boolean right = i > 1, below = i == 1 || i == 2;
            float a = right ? 1 + (room + bold) / across : -room / across, b = below ? 1 + room / down : -room / down;
            float s = letter ? a : right ? 1 : 0, t = letter ? b : below ? 1 : 0;
            buffer.addVertex(x[0] + acrossX * a + downX * b, y[0] + acrossY * a + downY * b, z).setColor(UiTextOutline.color(color))
                    .setUv(u[0] + (u[3] - u[0]) * s + (u[1] - u[0]) * t, v[0] + (v[3] - v[0]) * s + (v[1] - v[0]) * t)
                    .setUv2(Math.min(Short.MAX_VALUE, Math.round(bold / pixel * UiTextOutline.STEP)), letter ? UiTextOutline.EDGE | (right ? UiTextOutline.RIGHT : 0) | (below ? UiTextOutline.DOWN : 0) : 0);
        }
    }
    @Override public VertexConsumer addVertex(float x, float y, float z) {
        if (count < 8) { this.x[count] = x; this.y[count] = y; if (count == 0) this.z = z; }
        count++;
        return this;
    }
    @Override public VertexConsumer setColor(int color) { this.color = color; return this; }
    @Override public VertexConsumer setUv(float u, float v) {
        if (count <= 8) { this.u[count - 1] = u; this.v[count - 1] = v; }
        return this;
    }
    @Override public VertexConsumer setColor(int red, int green, int blue, int alpha) { return setColor(alpha << 24 | red << 16 | green << 8 | blue); }
    @Override public VertexConsumer setUv1(int u, int v) { return this; }
    @Override public VertexConsumer setUv2(int u, int v) { return this; }
    @Override public VertexConsumer setUv3(float u, float v) { return this; }
    @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    @Override public VertexConsumer setLineWidth(float width) { return this; }
}
