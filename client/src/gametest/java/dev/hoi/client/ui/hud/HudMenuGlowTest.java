package dev.hoi.client.ui.hud;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.ui.UiGlow;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.menu.MenuTab;
import dev.hoi.protocol.menu.MenuView;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

public final class HudMenuGlowTest {
    private static final int TAB_Y = 35, TAB_WIDTH = 55, TAB_HEIGHT = 41, DECISIONS_X = 109, PRODUCTION_X = 387;
    private HudMenuGlowTest() {}
    public static void run(ClientGameTestContext game, MenuView menu) {
        String country = menu.country();
        var previous = game.computeOnClient(c -> ClientCampaignHud.visible() ? HudPayloads.State.of(ClientCampaignHud.country(), ClientCampaignHud.hud()) : HudPayloads.State.HIDDEN);
        try {
            for (int[] size : new int[][]{{1920, 1080}, {2560, 1440}}) photos(game, country, menu.hud(), size[0], size[1]);
            flows(game, country, menu.hud());
        } finally {
            game.setScreen(() -> null);
            game.runOnClient(c -> { UiGlow.hold(0); HudMenuBar.clear(); ClientCampaignHud.accept(previous); });
        }
    }
    static Map<String, String> texts() {
        return Map.of("TOPBAR_DECISIONVIEW", "결정", "TOPBAR_DECISIONVIEW_DESC", "결정을 내리고 국가에 일어나는 사건에 대응합니다.\n",
                "TOPBAR_DECISIONS_TIMEOUT_DESC", "§Y사건 혹은 결정의 시간제한§! ($AMOUNT|R$)\n$LIST$\n", "TOPBAR_DECISIONS_CAN_TAKE_DESC", "§Y내릴 수 있는 결정§! ($AMOUNT|G$)\n$LIST$\n",
                "TOPBAR_TIMEOUT_ITEM_LOC", "$NAME$ ($DAYS|R0$일 남음)", "TOPBAR_DECISIONS_DESC", "§G우클릭§!하여 현재 내릴 수 있는 모든 결정의 알림을 끕니다");
    }
    static final List<String> DECISIONS = List.of("감염자 자택격리", "민주당과 협치", "한일관계 개선 시도", "K2C1 교체사업", "돌봄 서비스 제공", "개인화기 현대화", "합동성 강화 훈련",
            "국내 게임사 지원", "전자전 능력 개선", "동남아 무역망 확대", "금융업 정부 지원", "LCC 고속철 도입", "데이터특구 특별법 제정", "국내 제약회사 지원 확대");
    static List<CountryHud.DecisionAlerts.Item> available(int count) {
        var items = new ArrayList<CountryHud.DecisionAlerts.Item>();
        for (int i = 1; i <= count; i++) items.add(new CountryHud.DecisionAlerts.Item("hoi-test-available-" + i, DECISIONS.get(i - 1), 0));
        return items;
    }
    static final CountryHud.DecisionAlerts.Item MISSION = new CountryHud.DecisionAlerts.Item("hoi-test-mission@0", "공적들의 움직임", 20, false);
    static final CountryHud.DecisionAlerts.Item EVENT = new CountryHud.DecisionAlerts.Item("event/7", "민정 이양 약속", 12, true);
    static CountryHud quiet(CountryHud hud) {
        return hud.withDecisionAlerts(13, new CountryHud.DecisionAlerts(available(13), List.of(MISSION), texts())).withUnlockedEquipment(10);
    }
    static CountryHud alerted(CountryHud hud) {
        return hud.withDecisionAlerts(14, new CountryHud.DecisionAlerts(available(14), List.of(EVENT, MISSION), texts())).withUnlockedEquipment(12);
    }
    private static void photos(ClientGameTestContext game, String country, CountryHud hud, int width, int height) {
        String size = width + "x" + height + "-gui2";
        game.getInput().resizeWindow(width, height);
        game.runOnClient(c -> { c.options.guiScale().set(2); HudMenuBar.clear(); ClientCampaignHud.accept(HudPayloads.State.of(country, quiet(hud))); });
        game.setScreen(() -> null);
        game.getInput().setCursorPos(width / 2.0, height - 40);
        game.waitTicks(3);
        float scale = game.computeOnClient(c -> HudMenuBar.scale(c.getWindow().getGuiScaledWidth()));
        check(scale == 1f, "The top bar is drawn at its native size at GUI scale 2: " + size);
        check(game.computeOnClient(c -> !HudMenuBar.added(MenuTab.DECISIONS, quiet(hud)) && !HudMenuBar.added(MenuTab.PRODUCTION, quiet(hud))), "No glow before anything new is added: " + size);
        var off = read(game, "hoi-menu-glow-off-" + size);
        game.runOnClient(c -> ClientCampaignHud.accept(HudPayloads.State.of(country, alerted(hud))));
        game.waitTicks(2);
        check(game.computeOnClient(c -> HudMenuBar.added(MenuTab.DECISIONS, alerted(hud)) && HudMenuBar.added(MenuTab.PRODUCTION, alerted(hud))), "A new timing-out event and a new design light both glows: " + size);
        int[][] decisions = game.computeOnClient(c -> frames("decisions")), production = game.computeOnClient(c -> frames("production"));
        for (var time : List.of(Map.entry(0, "trough"), Map.entry(500, "rising"), Map.entry(1000, "peak"), Map.entry(1500, "falling"), Map.entry(2000, "again"))) {
            game.runOnClient(c -> UiGlow.hold(time.getKey()));
            game.waitTicks(2);
            var shot = read(game, "hoi-menu-glow-" + time.getValue() + "-" + size);
            compare(off, shot, production, time.getKey(), time.getKey(), PRODUCTION_X, -1, -1, "production " + time.getValue() + " " + size);
            compare(off, shot, decisions, time.getKey(), time.getKey(), DECISIONS_X, 100, 148, "decisions " + time.getValue() + " " + size);
        }
        game.runOnClient(c -> UiGlow.hold(-1));
        game.waitFor(c -> Math.abs(UiGlow.shown("menu/production") % 2000 - 1000) < 40);
        compare(off, read(game, "hoi-menu-glow-running-" + size), production, 900, 1000, PRODUCTION_X, -1, -1, "running production " + size);
        game.runOnClient(c -> UiGlow.hold(0));
    }
    private static void flows(ClientGameTestContext game, String country, CountryHud hud) {
        game.runOnClient(c -> { HudMenuBar.clear(); ClientCampaignHud.accept(HudPayloads.State.of(country, quiet(hud))); });
        game.setScreen(() -> null); game.waitTicks(2);
        game.runOnClient(c -> {
            check(!HudMenuBar.added(MenuTab.DECISIONS, quiet(hud)), "A timing-out mission does not light the decisions glow");
            check(!HudMenuBar.added(MenuTab.PRODUCTION, quiet(hud)), "The first unlocked-equipment count is the seen baseline");
            ClientCampaignHud.accept(HudPayloads.State.of(country, alerted(hud)));
        });
        game.waitTicks(2);
        game.runOnClient(c -> {
            check(HudMenuBar.added(MenuTab.DECISIONS, alerted(hud)), "A new timing-out event lights the decisions glow");
            check(UiGlow.shown("menu/decisions") < 500, "The glow animation starts from its first frame when shown: " + UiGlow.shown("menu/decisions"));
        });
        game.waitFor(c -> UiGlow.shown("menu/decisions") > 600);
        game.setScreen(() -> new TabScreen(country, MenuTab.DECISIONS)); game.waitTicks(2);
        game.runOnClient(c -> {
            check(!HudMenuBar.added(MenuTab.DECISIONS, alerted(hud)), "Opening the decisions screen marks every timing-out event and decision seen");
            check(HudMenuBar.added(MenuTab.PRODUCTION, alerted(hud)), "Opening decisions leaves the production glow");
        });
        long[] paused = game.computeOnClient(c -> new long[]{UiGlow.shown("menu/decisions"), UiGlow.shown("menu/production"), Util.getMillis()});
        game.waitFor(c -> Util.getMillis() - paused[2] > 700);
        game.runOnClient(c -> check(UiGlow.shown("menu/decisions") == paused[0] && UiGlow.shown("menu/production") > paused[1] + 300, "Only a shown glow moves on"));
        game.setScreen(() -> null); game.waitTicks(2);
        var next = hud.withDecisionAlerts(14, new CountryHud.DecisionAlerts(available(14), List.of(EVENT, new CountryHud.DecisionAlerts.Item("event/8", "국내 첫 코로나 확진", 13, true), MISSION), texts())).withUnlockedEquipment(12);
        game.runOnClient(c -> {
            check(!HudMenuBar.added(MenuTab.DECISIONS, alerted(hud)), "Seen events stay seen after the decisions screen closes");
            ClientCampaignHud.accept(HudPayloads.State.of(country, next));
        });
        game.waitTicks(2);
        game.runOnClient(c -> {
            check(HudMenuBar.added(MenuTab.DECISIONS, next), "Another timing-out event lights the glow again");
            long shown = UiGlow.shown("menu/decisions");
            check(shown >= paused[0] && shown < paused[0] + 700, "The glow goes on from where it was hidden like the original: " + paused[0] + " -> " + shown);
        });
        game.setScreen(() -> new TabScreen(country, MenuTab.PRODUCTION)); game.waitTicks(2);
        game.runOnClient(c -> {
            check(!HudMenuBar.added(MenuTab.PRODUCTION, next), "Opening production clears the production glow");
            check(HudMenuBar.added(MenuTab.DECISIONS, next), "Opening production leaves the decisions glow");
            ClientCampaignHud.accept(HudPayloads.State.of(country, next.withUnlockedEquipment(13)));
        });
        game.waitTicks(2);
        game.runOnClient(c -> {
            check(HudMenuBar.added(MenuTab.PRODUCTION, next.withUnlockedEquipment(13)), "A design added while production is open lights the glow as in the original");
            var button = c.gui.screen().children().stream().filter(child -> child instanceof HudMenuBar.HudTabButton b && b.getMessage().getString().equals(MenuTab.PRODUCTION.label() + " 메뉴"))
                    .map(child -> (HudMenuBar.HudTabButton) child).findFirst().orElseThrow();
            button.mouseClicked(new MouseButtonEvent(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
            check(!HudMenuBar.added(MenuTab.PRODUCTION, next.withUnlockedEquipment(13)), "Clicking the production button clears the production glow");
        });
        check(UiGlow.blendTexel(0x00FFFFFF, 0x6DF07169, 0) == 0x00FFFFFF && UiGlow.blendTexel(0x00FFFFFF, 0x6DF07169, 255) == 0x6DF07169
                && UiGlow.blendTexel(0x00000000, 0xFFFFFFFF, 128) == 0x80808080, "Glow frames blend every channel linearly like the original blend-frames shader");
    }
    private static final class TabScreen extends Screen {
        private final String country;
        private final MenuTab tab;
        TabScreen(String country, MenuTab tab) { super(Component.literal("HOI glow test")); this.country = country; this.tab = tab; }
        @Override protected void init() { HudMenuBar.buttons(width, country, tab, selected -> {}).forEach(this::addRenderableWidget); }
    }
    private static int[][] frames(String kind) {
        int[][] frames = new int[2][];
        for (int frame = 0; frame < 2; frame++) {
            var resource = Minecraft.getInstance().getResourceManager().getResource(Identifier.parse("hoi:textures/gui/menu/glow/" + kind + "/frame_" + frame + ".png")).orElseThrow();
            try (var input = resource.open(); var image = NativeImage.read(input)) {
                check(image.getWidth() == TAB_WIDTH && image.getHeight() == TAB_HEIGHT, "Glow frame has the button size: " + kind);
                frames[frame] = new int[TAB_WIDTH * TAB_HEIGHT];
                for (int i = 0; i < frames[frame].length; i++) frames[frame][i] = image.getPixel(i % TAB_WIDTH, i / TAB_WIDTH);
            } catch (IOException failure) {
                throw new AssertionError(failure);
            }
        }
        return frames;
    }
    private static int texel(int[][] frames, int index, int time) {
        return UiGlow.blendTexel(frames[time / 1000 % frames.length][index], frames[(time / 1000 + 1) % frames.length][index], (int)Math.round(time % 1000 * .255));
    }
    private static void compare(BufferedImage off, BufferedImage shot, int[][] frames, int from, int to, int left, int skipFrom, int skipTo, String label) {
        int checked = 0, wrong = 0, changed = 0;
        for (int y = 0; y < TAB_HEIGHT; y++) for (int x = 0; x < TAB_WIDTH; x++) {
            int px = left + x, py = TAB_Y + y;
            if (px >= skipFrom && px < skipTo) continue;
            int under = off.getRGB(px, py), shown = shot.getRGB(px, py);
            int low = composite(texel(frames, y * TAB_WIDTH + x, from), under), high = composite(texel(frames, y * TAB_WIDTH + x, to), under);
            checked++;
            if (difference(under, shown) > 8) changed++;
            for (int shift = 0; shift < 24; shift += 8) {
                int a = low >> shift & 0xFF, b = high >> shift & 0xFF, c = shown >> shift & 0xFF;
                if (c < Math.min(a, b) - 3 || c > Math.max(a, b) + 3) { wrong++; break; }
            }
        }
        check(checked > 600 && wrong * 100 <= checked, "The " + label + " glow covers its button exactly: " + wrong + " of " + checked + " pixels differ");
        check(to != 1000 || changed * 2 > checked, "The " + label + " glow is drawn over the button art: " + changed + " of " + checked);
        for (int y = TAB_Y - 4; y < TAB_Y; y++) for (int x = left - 4; x < left + TAB_WIDTH + 4; x++)
            check(difference(off.getRGB(x, y), shot.getRGB(x, y)) <= 2, "No glow strip above the " + label + " button at " + x + "," + y);
    }
    public static int composite(int argb, int under) {
        int alpha = argb >>> 24, out = 0;
        for (int shift = 0; shift < 24; shift += 8)
            out |= ((argb >> shift & 0xFF) * alpha + (under >> shift & 0xFF) * (255 - alpha) + 127) / 255 << shift;
        return out;
    }
    public static int difference(int a, int b) {
        int most = 0;
        for (int shift = 0; shift < 24; shift += 8) most = Math.max(most, Math.abs((a >> shift & 0xFF) - (b >> shift & 0xFF)));
        return most;
    }
    public static BufferedImage read(ClientGameTestContext game, String name) {
        try { return ImageIO.read(game.takeScreenshot(name).toFile()); }
        catch (IOException failure) { throw new AssertionError(failure); }
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
