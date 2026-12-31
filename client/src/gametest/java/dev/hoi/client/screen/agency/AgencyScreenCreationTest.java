package dev.hoi.client.screen.agency;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.commander.CommanderConfirmation;
import dev.hoi.client.ui.UiGlow;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiPanelLayout;
import dev.hoi.protocol.agency.*;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.menu.MenuTab;
import java.awt.image.BufferedImage;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import static com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT;

public final class AgencyScreenCreationTest {
    private static final String SESSION = UUID.randomUUID().toString(), CREATE = "정보기관 창설", CANCEL = "사업 취소";
    private static final AgencyView.Confirm CONFIRM = new AgencyView.Confirm("cancel_project", "정보기관 창설 취소", "정말로 정보기관 창설을 §R취소§!하시겠습니까?");
    private record Expected(boolean spy, boolean purple, boolean cancel, boolean notice, boolean glow) {}
    public static void run(ClientGameTestContext context) {
        var previous = context.computeOnClient(client -> ClientCampaignHud.country().isEmpty() ? HudPayloads.State.HIDDEN : HudPayloads.State.of(ClientCampaignHud.country(), ClientCampaignHud.hud()));
        context.runOnClient(client -> ClientCampaignHud.accept(HudPayloads.State.of("KOR", ClientCampaignHud.hud())));
        context.getInput().resizeWindow(2560, 1440);
        context.runOnClient(client -> client.options.guiScale().set(2));
        context.getInput().setCursorPos(1500, 800);
        try {
            var sent = new ArrayList<AgencyPayloads.Request>();
            var before = view("미설립", List.of(), counted(create("§G클릭§!하여 첩보기관 창설하기.", true)));
            var agency = new AgencyScreen[1];
            context.setScreen(() -> agency[0] = new AgencyScreen(null, before.session(), before, request -> {
                if (request.kind() == AgencyPayloads.Kind.REFRESH) agency[0].update(next(agency[0].snapshot(), agency[0].snapshot())); else sent.add(request);
            }));
            check(context, "hoi-agency-before-creation", new Expected(false, true, false, true, true));
            context.runOnClient(client -> {
                require(button(client.gui.screen(), CREATE).active && button(client.gui.screen(), CANCEL) == null, "Only the creation cell accepts clicks before creation");
                branches(client.gui.screen(), false);
            });
            hover(context, 60, 80, "hoi-agency-creation-hover");
            hover(context, 526, 18, "hoi-agency-close-tooltip");
            counters(context);
            click(context, 60, 80);
            require(sent.getLast().item().equals("create") && sent.getLast().revision() == agency[0].snapshot().revision(), "Creation uses the issued action and revision");
            update(context, view("미설립", List.of(), counted(create("민간공장이 부족합니다.", false))));
            check(context, "hoi-agency-creation-unfunded", new Expected(false, false, false, true, false));
            int requests = sent.size();
            click(context, 60, 80);
            require(sent.size() == requests, "A creation without factories cannot be sent");
            update(context, view("창설 중", List.of(CONFIRM), counted(item("cancel_project", "upgrades", "기관 설립 · 15일 남음", "정보기관 창설 취소", true, .5))));
            var covered = check(context, "hoi-agency-creation-progress", new Expected(false, false, true, true, false));
            context.runOnClient(client -> {
                require(button(client.gui.screen(), CREATE) == null, "The creation cell does not accept clicks while creating");
                branches(client.gui.screen(), false);
            });
            click(context, 60, 80);
            require(sent.size() == requests, "Only the cancel cross ends the creation");
            hover(context, 509, 77, "hoi-agency-creation-cancel-hover");
            for (String choice : List.of("cancel", "ok")) {
                click(context, 509, 77);
                context.waitTicks(2);
                if (choice.equals("ok")) context.takeScreenshot("hoi-agency-creation-cancel-confirm-gui2");
                context.runOnClient(client -> {
                    require(client.gui.screen() instanceof CommanderConfirmation && sent.size() == requests, "Cancelling a creation asks first");
                    ((Button)((CommanderConfirmation)client.gui.screen()).choiceButton(choice)).onPress(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0));
                    require(client.gui.screen() instanceof AgencyScreen, "The answer returns to the agency");
                });
                require(sent.size() == requests + (choice.equals("ok") ? 1 : 0), "Only the confirmed answer is sent");
            }
            require(sent.getLast().item().equals("cancel_project") && sent.getLast().revision() == agency[0].snapshot().revision(), "Cancellation uses the latest revision");
            update(context, view("", List.of(), item("recruit", "agents", "0 / 1", "모집된 요원", false, -1),
                    item("counter_intelligence", "summary", "0.05", "", false, -1), item("cryptology_unlocked", "summary", "false", "", false, -1)));
            var open = check(context, "hoi-agency-established", new Expected(true, false, false, false, false));
            covered(covered, open, origin(context));
            centered(open, origin(context));
            context.runOnClient(client -> {
                require(button(client.gui.screen(), CREATE) == null && button(client.gui.screen(), CANCEL) == null && button(client.gui.screen(), "정보원 모집") != null, "An established agency drops the creation cells");
                branches(client.gui.screen(), true);
            });
        } catch (java.io.IOException error) { throw new java.io.UncheckedIOException(error); }
        finally {
            context.setScreen(() -> null);
            context.runOnClient(client -> ClientCampaignHud.accept(previous));
            context.getInput().resizeWindow(1600, 1000);
            context.waitTicks(3);
        }
    }
    private static AgencyView view(String status, List<AgencyView.Confirm> confirms, AgencyView.Item... items) {
        return new AgencyView(SESSION, 1, "KOR", "국가정보원", status, List.of(items), "", List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), null, confirms);
    }
    private static AgencyView next(AgencyView current, AgencyView value) {
        return new AgencyView(value.session(), current.revision() + 1, value.country(), value.name(), value.status(), value.items(), "", List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), null, value.confirms());
    }
    private static AgencyView.Item create(String detail, boolean enabled) { return item("create", "agents", "민간공장 5개 · 30일", detail, enabled, -1); }
    private static AgencyView.Item item(String id, String group, String value, String detail, boolean enabled, double progress) {
        return new AgencyView.Item(id, group, id, value, detail, "agency/recruit", "", enabled, progress, List.of());
    }
    private static AgencyView.Item[] counted(AgencyView.Item first) {
        return new AgencyView.Item[]{first,
                item("operative_count", "summary", "0 / 1", "모집된 요원: §60§r\n가능한 슬롯: §61§r\n  교섭꾼: §a+1§r\n\n§c아직 첩보기관이 창설되지 않았습니다.§r", false, -1),
                item("captured_count", "summary", "0", "적에게 포획된 정보원", false, -1), item("killed_count", "summary", "0", "적에게 사살당한 정보원", false, -1)};
    }
    private static void update(ClientGameTestContext context, AgencyView next) {
        context.runOnClient(client -> { var screen = (AgencyScreen)client.gui.screen(); screen.update(next(screen.snapshot(), next)); });
    }
    private static BufferedImage check(ClientGameTestContext context, String name, Expected expected) throws java.io.IOException {
        BufferedImage image = null;
        for (int[] window : new int[][]{{1920, 1080}, {2560, 1440}}) {
            context.getInput().resizeWindow(window[0], window[1]);
            image = measure(context, name + "-" + window[0] + "-gui2", expected);
        }
        return image;
    }
    private static void covered(BufferedImage off, BufferedImage on, int[] origin) {
        int[] layer = {36, 35, 32};
        int total = 0, count = 0, text = brightest(off, origin, 30, 205, 520, 240), lit = brightest(on, origin, 30, 205, 520, 240);
        for (int y = 197; y < 248; y++) for (int x = 21; x < 525; x++) for (int channel = 0; channel < 3; channel++) {
            int shift = 16 - channel * 8;
            int expected = ((on.getRGB(origin[0] + x, origin[1] + y) >> shift & 255) * 105 + layer[channel] * 150) / 255;
            total += Math.abs((off.getRGB(origin[0] + x, origin[1] + y) >> shift & 255) - expected); count++;
        }
        System.out.println("AGENCY_COVERED text=" + text + " lit=" + lit + " difference=" + (double)total / count);
        require(lit > 250 && text > 115 && text < 135, "The category names keep the original brightness: " + text + "/" + lit);
        require(total < count, "The category buttons without an agency are the open ones under the original layer: " + (double)total / count);
    }
    private static void centered(BufferedImage image, int[] origin) {
        var labels = List.of("정보공동체", "정보 순환", "정보 수집", "휴민트", "신호 정보", "분야");
        int first = 0;
        for (int i = 0; i < labels.size(); i++) {
            int column = i == 5 ? 2 : i, from = i == 5 ? 29 : 3, to = i == 2 ? 29 : 55, left = 98, right = 0, top = 56, bottom = 0;
            for (int y = from; y < to; y++) for (int x = 1; x < 98; x++) {
                if ((image.getRGB(origin[0] + 21 + 102 * column + x, origin[1] + 195 + y) & 255) < 200) continue;
                left = Math.min(left, x); right = Math.max(right, x + 1); top = Math.min(top, y); bottom = Math.max(bottom, y + 1);
            }
            if (i == 2) first = top;
            if (i == 5) top = first;
            String measured = labels.get(i) + " left=" + (left - 1) + " right=" + (98 - right) + " top=" + (top - 1) + " bottom=" + (56 - bottom);
            System.out.println("AGENCY_CENTERED " + measured);
            require(right > left && Math.abs(left - 1 - (98 - right)) <= 1, "The category name is not in the middle of its button: " + measured);
            require(i == 2 || Math.abs(top - 1 - (56 - bottom)) <= 2, "The category name is not halfway up its button: " + measured);
        }
    }
    private static BufferedImage measure(ClientGameTestContext context, String name, Expected expected) throws java.io.IOException {
        context.waitTicks(3);
        var image = pulse(context, name, false);
        var lit = pulse(context, name + "-lit", true);
        var origin = origin(context);
        int glow = mean(lit, origin, 45, 66, 200, 72, 8) - mean(image, origin, 45, 66, 200, 72, 8);
        int spy = brightest(image, origin, 225, 48, 325, 55), cross = brightest(image, origin, 497, 65, 521, 89), notice = brightest(image, origin, 295, 338, 500, 372);
        int tint = mean(image, origin, 150, 66, 220, 80, 0) - mean(image, origin, 150, 66, 220, 80, 8);
        int branches = mean(image, origin, 36, 165, 46, 183, 8), operations = mean(image, origin, 36, 295, 46, 313, 8);
        int text = brightest(image, origin, 180, 545, 400, 600), days = mean(image, origin, 421, 110, 444, 125, 16) - mean(image, origin, 421, 110, 444, 125, 0);
        var actual = new Expected(spy > 100, tint > 12, !expected.spy() && cross > 200, !expected.spy() && notice > 180, glow > 10);
        String measured = name + " spy=" + spy + " tint=" + tint + " cross=" + cross + " notice=" + notice + " headers=" + branches + "/" + operations + " text=" + text + " days=" + days + " glow=" + glow;
        System.out.println("AGENCY_CREATION " + measured);
        require(actual.equals(expected), "The agency shows the cells of another state: " + measured);
        require(expected.glow() || glow == 0, "The creation glow changes a cell that cannot be used: " + measured);
        require(Math.abs(branches - operations) <= 6, "The operations header is dimmed: " + measured);
        require(text > 180, "The empty operations list hides its notice: " + measured);
        require(expected.spy() || days > 12, "The remaining days lose their original colour: " + measured);
        return image;
    }
    private static BufferedImage pulse(ClientGameTestContext context, String name, boolean lit) throws java.io.IOException {
        context.runOnClient(client -> UiGlow.hold(lit ? 1000 : 0));
        context.waitTicks(2);
        try { return javax.imageio.ImageIO.read(context.takeScreenshot(name).toFile()); }
        finally { context.runOnClient(client -> UiGlow.hold(0)); }
    }
    private static void counters(ClientGameTestContext context) throws java.io.IOException {
        var plain = javax.imageio.ImageIO.read(context.takeScreenshot("hoi-agency-before-counters").toFile());
        var origin = origin(context);
        for (var counter : Map.of("operatives", 70, "captured", 147, "killed", 214).entrySet()) {
            var hovered = hover(context, counter.getValue(), 355, "hoi-agency-before-counter-" + counter.getKey());
            int changed = 0;
            for (int y = 300; y < 450; y++) for (int x = 30; x < 540; x++) if (plain.getRGB(origin[0] + x, origin[1] + y) != hovered.getRGB(origin[0] + x, origin[1] + y)) changed++;
            require(changed > 1500, "The " + counter.getKey() + " counter shows its original tooltip without an agency: " + changed);
        }
    }
    private static int[] origin(ClientGameTestContext context) {
        return context.computeOnClient(client -> {
            int width = client.gui.screen().width;
            var frame = UiMenuStyle.frame(UiMenuStyle.window(MenuTab.INTELLIGENCE), width, UiPanelLayout.width(MenuTab.INTELLIGENCE, width));
            require(frame.scale() == .5f, "GUI 2 draws the original pixels one to one");
            return new int[]{Math.round(frame.x() * 2), Math.round(frame.y() * 2)};
        });
    }
    private static int brightest(BufferedImage image, int[] origin, int left, int top, int right, int bottom) {
        int result = 0;
        for (int y = top; y < bottom; y++) for (int x = left; x < right; x++) {
            int rgb = image.getRGB(origin[0] + x, origin[1] + y);
            result = Math.max(result, ((rgb >> 16 & 255) * 299 + (rgb >> 8 & 255) * 587 + (rgb & 255) * 114) / 1000);
        }
        return result;
    }
    private static int mean(BufferedImage image, int[] origin, int left, int top, int right, int bottom, int shift) {
        int total = 0;
        for (int y = top; y < bottom; y++) for (int x = left; x < right; x++) total += image.getRGB(origin[0] + x, origin[1] + y) >> shift & 255;
        return total / ((right - left) * (bottom - top));
    }
    private static BufferedImage hover(ClientGameTestContext context, int x, int y, String name) throws java.io.IOException {
        var origin = origin(context);
        context.getInput().setCursorPos(origin[0] + x, origin[1] + y);
        context.waitTicks(3);
        var image = javax.imageio.ImageIO.read(context.takeScreenshot(name).toFile());
        context.getInput().setCursorPos(1500, 800);
        context.waitTicks(1);
        return image;
    }
    private static void click(ClientGameTestContext context, int x, int y) {
        var origin = origin(context);
        context.runOnClient(client -> {
            var event = new MouseButtonEvent((origin[0] + x) / 2.0, (origin[1] + y) / 2.0, new MouseButtonInfo(MOUSE_BUTTON_LEFT, 0));
            client.gui.screen().mouseClicked(event, false); client.gui.screen().mouseReleased(event);
        });
    }
    private static Button button(net.minecraft.client.gui.screens.Screen screen, String label) {
        return screen.children().stream().filter(child -> child instanceof Button b && b.getMessage().getString().equals(label)).map(Button.class::cast).findFirst().orElse(null);
    }
    private static void branches(net.minecraft.client.gui.screens.Screen screen, boolean active) {
        for (String label : List.of("정보공동체", "정보 순환", "정보 수집 분야", "휴민트", "신호 정보"))
            require(button(screen, label).active == active, label + " accepts clicks only for an established agency");
        for (String label : List.of("작전", "암호학")) require(button(screen, label).active, label + " can be selected in every state");
    }
    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
