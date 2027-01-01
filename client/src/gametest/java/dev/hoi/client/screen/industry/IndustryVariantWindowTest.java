package dev.hoi.client.screen.industry;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.protocol.industry.IndustryPayloads;
import dev.hoi.protocol.industry.IndustryPayloads.Action;
import dev.hoi.protocol.industry.IndustryView;
import dev.hoi.protocol.menu.MenuTab;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

public final class IndustryVariantWindowTest {
    private static final List<String[]> STAGES = List.of(new String[]{"exoskeleton", "보병 및 포병 장비 제작"}, new String[]{"mechanized", "보병 및 포병 장비 제작"}, new String[]{"mechanized-changed", "보병 및 포병 장비 제작"},
            new String[]{"saved", "보병 및 포병 장비 제작"}, new String[]{"spaa", "기갑 차량 제작"}, new String[]{"transport", "항공기 제작"}, new String[]{"helicopter", "항공기 제작"}, new String[]{"convoy", "함선 건조"});
    private static final List<IndustryPayloads.Request> requests = new ArrayList<>();
    private static IndustryScreen screen;
    private IndustryVariantWindowTest() {}
    public static void run(ClientGameTestContext context) {
        for (int[] size : List.of(new int[]{2560, 1440}, new int[]{1280, 720})) {
            context.getInput().resizeWindow(size[0], size[1]);
            context.runOnClient(client -> client.options.guiScale().set(2));
            for (var stage : STAGES) {
                var view = open(context, stage[0], stage[1]);
                context.getInput().setCursorPos(size[0] - 2, size[1] - 2);
                context.waitTicks(3);
                context.takeScreenshot("hoi-variant-" + stage[0] + "-" + size[0] + "-gui2");
                context.runOnClient(client -> contents(view));
            }
            tooltips(context, size[0]);
            upgrades(context);
            save(context);
            organizations(context, size[0]);
            window(context, size[0]);
        }
        context.setScreen(() -> null);
    }
    private static JsonObject fixture(String name) {
        try { return JsonParser.parseString(Files.readString(Path.of(Objects.requireNonNull(System.getenv("HOI_VARIANT_PREVIEW")), "kor-variant-" + name + ".json"))).getAsJsonObject(); }
        catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
    }
    private static IndustryView view(JsonObject json) { return new IndustryPayloads.Response(json.toString()).view(); }
    private static IndustryView.Equipment listed(IndustryView view) {
        var design = view.tankDesigner();
        return view.equipment().stream().filter(e -> e.unlocked() && design.chassis().equals(e.sourceEquipment()) && (!design.variant() || e.name().equals(design.name()))).findFirst().orElseThrow();
    }
    private static IndustryView open(ClientGameTestContext context, String stage, String category) {
        var json = fixture(stage);
        var opened = view(json);
        json.remove("tankDesigner");
        json.addProperty("revision", opened.revision() - 1);
        var before = view(json);
        var listed = listed(opened);
        String row = "생산: " + listed.name();
        requests.clear();
        context.setScreen(() -> screen = new IndustryScreen(MenuTab.PRODUCTION, before.session(), before, requests::add));
        context.waitTicks(1);
        context.runOnClient(client -> {
            click(button(category), InputConstants.MOUSE_BUTTON_LEFT);
            var list = screen.children().stream().filter(widget -> widget instanceof Button button && button.getMessage().getString().startsWith("생산: ")).map(Button.class::cast).findFirst().orElseThrow();
            int x = list.getX() + 10, y = list.getY() + 5;
            for (int i = 0; i < 200 && find(row) == null; i++) screen.mouseScrolled(x, y, 0, -1);
            var entry = button(row);
            var icon = screen.children().stream().filter(widget -> widget instanceof Button button && button.getMessage().getString().equals("파생형 제작") && button.getY() >= entry.getY() && button.getBottom() <= entry.getBottom()).map(Button.class::cast).findFirst().orElseThrow();
            click(icon, InputConstants.MOUSE_BUTTON_LEFT);
            var request = requests.getLast();
            check(request.action() == Action.TANK_OPEN && request.item().equals(listed.id()), "The row icon opens the variant window of its own equipment");
            screen.update(opened);
            requests.clear();
        });
        context.waitTicks(2);
        return opened;
    }
    private static void contents(IndustryView view) {
        var design = view.tankDesigner();
        check(name().getValue().equals(design.name()), "The name box starts with the opened name");
        check(button("함선 건조").active && find("생산: " + listed(view).name()) != null, "The production window and its equipment list stay usable");
        for (var upgrade : design.upgrades()) {
            check(button(upgrade.name() + " 증가").active == upgrade.level() < upgrade.maximum(), "The plus button stops at the highest level");
            check(button(upgrade.name() + " 감소").active == upgrade.level() > 0, "The minus button stops at level zero");
        }
        check(button("파생형 저장").active == (design.experience() > 0), "Only a changed variant can be saved");
        check(button("파생형 군수산업체").active == !design.designTeam().choices().isEmpty(), "The organization slot opens only with candidates");
        check(!button("최신 특성으로 개량").active, "Nothing to refit without an outdated organization");
        check(requests.isEmpty(), "Showing the window sends nothing");
    }
    private static void tooltips(ClientGameTestContext context, int width) {
        open(context, "mechanized", "보병 및 포병 장비 제작");
        point(context, "신뢰도 증가");
        context.waitTicks(3);
        context.takeScreenshot("hoi-variant-tooltip-" + width + "-gui2");
        context.waitTicks(40);
        context.takeScreenshot("hoi-variant-tooltip-delayed-" + width + "-gui2");
        point(context, "파생형 저장");
        context.waitTicks(3);
        context.takeScreenshot("hoi-variant-tooltip-save-" + width + "-gui2");
        point(context, "파생형 군수산업체");
        context.waitTicks(3);
        context.takeScreenshot("hoi-variant-tooltip-organization-" + width + "-gui2");
    }
    private static void upgrades(ClientGameTestContext context) {
        var view = open(context, "mechanized", "보병 및 포병 장비 제작");
        context.runOnClient(client -> {
            click(button("장갑 증가"), InputConstants.MOUSE_BUTTON_LEFT);
            var request = requests.getFirst();
            check(requests.size() == 1 && request.action() == Action.TANK_UPGRADE && request.item().equals("tank_armor_upgrade") && request.amount() == 1 && request.revision() == view.revision(), "One click raises one level");
            click(button("장갑 증가"), InputConstants.MOUSE_BUTTON_LEFT);
            check(requests.size() == 1, "A pending request blocks repeated clicks");
        });
        open(context, "mechanized", "보병 및 포병 장비 제작");
        context.getInput().holdShift();
        context.waitTick();
        context.runOnClient(client -> {
            click(button("장갑 증가"), InputConstants.MOUSE_BUTTON_LEFT);
            check(requests.size() == 1 && requests.getFirst().amount() == 5, "Shift raises to the highest level");
        });
        context.getInput().releaseShift();
        context.waitTick();
    }
    private static void save(ClientGameTestContext context) {
        var changed = open(context, "mechanized-changed", "보병 및 포병 장비 제작");
        context.runOnClient(client -> {
            click(button("파생형 저장"), InputConstants.MOUSE_BUTTON_LEFT);
            check(requests.size() == 1 && requests.getFirst().action() == Action.TANK_SAVE && requests.getFirst().item().equals(changed.tankDesigner().name()), "Saving sends the shown name");
        });
        open(context, "saved", "보병 및 포병 장비 제작");
        context.runOnClient(client -> {
            var name = name();
            var event = new MouseButtonEvent(name.getX() + 2, name.getY() + 2, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
            screen.mouseClicked(event, false);
            screen.mouseReleased(event);
            check(screen.getFocused() == name, "Clicking the name box starts typing");
            name.setValue("");
        });
        context.waitTick();
        context.runOnClient(client -> check(!button("파생형 저장").active, "An empty name cannot be saved"));
        context.getInput().typeChars("K-2 흑표 2차 양산형");
        context.waitTicks(2);
        context.runOnClient(client -> {
            var json = fixture("saved");
            json.addProperty("revision", json.get("revision").getAsLong() + 1);
            screen.update(view(json));
            check(screen.getFocused() == name() && name().getValue().equals("K-2 흑표 2차 양산형"), "A refresh keeps the typed name and the cursor");
        });
        context.waitTick();
        context.runOnClient(client -> {
            click(button("파생형 저장"), InputConstants.MOUSE_BUTTON_LEFT);
            check(requests.stream().filter(request -> request.action() == Action.TANK_SAVE).map(IndustryPayloads.Request::item).toList().equals(List.of("K-2 흑표 2차 양산형")), "A saved variant is renamed");
        });
        open(context, "transport", "항공기 제작");
        context.runOnClient(client -> name().setValue("C-130J 슈퍼 허큘리스"));
        context.waitTick();
        context.runOnClient(client -> {
            click(button("파생형 저장"), InputConstants.MOUSE_BUTTON_LEFT);
            check(requests.size() == 1 && requests.getFirst().action() == Action.TANK_SAVE && requests.getFirst().item().equals("C-130J 슈퍼 허큘리스"), "Unchanged base equipment can be renamed");
        });
    }
    private static void organizations(ClientGameTestContext context, int width) {
        var view = open(context, "mechanized", "보병 및 포병 장비 제작");
        var choice = view.tankDesigner().designTeam().choices().getFirst().manufacturer();
        context.runOnClient(client -> click(button("파생형 군수산업체"), InputConstants.MOUSE_BUTTON_LEFT));
        context.waitTicks(2);
        context.takeScreenshot("hoi-variant-organizations-" + width + "-gui2");
        context.runOnClient(client -> {
            screen.keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 0, 0));
            check(find(choice.name()) == null && find("파생형 저장") != null && find("생산: " + listed(view).name()) != null && requests.isEmpty(), "ESC closes only the organization list");
            click(button("파생형 군수산업체"), InputConstants.MOUSE_BUTTON_LEFT);
            click(button(choice.name()), InputConstants.MOUSE_BUTTON_LEFT);
            check(requests.size() == 1 && requests.getFirst().action() == Action.TANK_DESIGN_TEAM && requests.getFirst().other().equals(choice.id()), "The organization list assigns its exact entry");
        });
    }
    private static void window(ClientGameTestContext context, int width) {
        open(context, "mechanized", "보병 및 포병 장비 제작");
        context.runOnClient(client -> {
            var close = button("파생형 제작 창 닫기");
            int x = close.getX(), y = close.getY();
            var press = new MouseButtonEvent(x - 30, y + 5, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
            var moved = new MouseButtonEvent(press.x() - 40, press.y() + 25, press.buttonInfo());
            screen.mouseClicked(press, false);
            screen.mouseDragged(moved, -40, 25);
            screen.mouseReleased(moved);
            check(button("파생형 제작 창 닫기").getX() == x - 40 && button("파생형 제작 창 닫기").getY() == y + 25, "The window follows the drag");
            check(requests.isEmpty(), "Dragging over the equipment list orders nothing");
        });
        context.waitTicks(2);
        context.takeScreenshot("hoi-variant-moved-" + width + "-gui2");
        context.runOnClient(client -> {
            screen.keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 0, 0));
            check(requests.size() == 1 && requests.getFirst().action() == Action.TANK_CLOSE, "ESC closes the variant window first");
            var json = fixture("mechanized");
            json.remove("tankDesigner");
            json.addProperty("revision", json.get("revision").getAsLong() + 1);
            screen.update(view(json));
            check(find("파생형 저장") == null && find("보병 및 포병 장비 제작") != null, "Closing returns to the production window");
        });
    }
    private static EditBox name() { return screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).filter(box -> box.getMessage().getString().equals("파생형 이름")).findFirst().orElseThrow(); }
    private static Button find(String name) { return screen.children().stream().filter(widget -> widget instanceof Button button && button.getMessage().getString().equals(name)).map(Button.class::cast).findFirst().orElse(null); }
    private static Button button(String name) { return Objects.requireNonNull(find(name), () -> "Missing control " + name); }
    private static void point(ClientGameTestContext context, String name) {
        var point = context.computeOnClient(client -> { var button = button(name); double scale = client.getWindow().getGuiScale(); return new double[]{(button.getX() + button.getWidth() / 2.0) * scale, (button.getY() + button.getHeight() / 2.0) * scale}; });
        context.getInput().setCursorPos(point[0], point[1]);
    }
    private static void click(Button button, int mouse) {
        var event = new MouseButtonEvent(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0, new MouseButtonInfo(mouse, 0));
        screen.mouseClicked(event, false);
        screen.mouseReleased(event);
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
