package dev.hoi.client.ui.hud;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.mixin.gui.GuiRenderStateAccess;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;

public final class HudPicture extends GuiRenderState {
    private final List<Consumer<GuiRenderState>> parts = new ArrayList<>();
    private final List<ScreenRectangle> areas = new ArrayList<>();
    private final String country = ClientCampaignHud.country();
    private final int width = Minecraft.getInstance().getWindow().getGuiScaledWidth(), height = Minecraft.getInstance().getWindow().getGuiScaledHeight();
    private HudPicture() {}
    public static HudPicture capture(Consumer<GuiGraphicsExtractor> content) {
        var picture = new HudPicture();
        HudVisibility.draw(() -> content.accept(new GuiGraphicsExtractor(Minecraft.getInstance(), picture, -1, -1)));
        return picture;
    }
    @Override public void addGuiElement(GuiElementRenderState element) { add(element.bounds(), state -> state.addGuiElement(element)); }
    @Override public void addText(GuiTextRenderState text) { add(text.bounds(), state -> state.addText(text)); }
    private void add(ScreenRectangle area, Consumer<GuiRenderState> part) {
        parts.add(part);
        if (area != null) areas.add(area);
    }
    public boolean valid() {
        var client = Minecraft.getInstance();
        return client.gui.overlay() == null && country.equals(ClientCampaignHud.country())
                && width == client.getWindow().getGuiScaledWidth() && height == client.getWindow().getGuiScaledHeight();
    }
    public boolean covers(double x, double y) { return areas.stream().anyMatch(area -> area.containsPoint((int)x, (int)y)); }
    public void draw(GuiGraphicsExtractor g) {
        var state = ((GuiRenderStateAccess)g).hoiRenderState();
        parts.forEach(part -> part.accept(state));
    }
}
