package dev.hoi.client.screen.agency;

import dev.hoi.protocol.agency.AgencyPayloads;
import dev.hoi.protocol.agency.AgencyView;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.commander.CommanderConfirmation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.resources.Identifier;

public final class AgencyScreenChecks {
    private static net.minecraft.client.gui.components.Button button(AgencyScreen screen, String label) {
        return screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().equals(label)).map(c -> (net.minecraft.client.gui.components.Button)c).findFirst().orElseThrow(() -> new AssertionError("Missing control " + label));
    }
    private static void press(AgencyScreen screen, String label) {
        var button = button(screen, label);
        screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() * .7, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
    }
    private static List<AgencyUpgradeButton> upgrades(AgencyScreen screen) {
        return screen.children().stream().filter(AgencyUpgradeButton.class::isInstance).map(AgencyUpgradeButton.class::cast).toList();
    }
    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
    private static AgencyView source(String name) {
        try { return new AgencyPayloads.Response(Files.readString(Path.of(System.getenv("HOI_AGENCY_OPERATION_PREVIEW"), name + ".json"))).view(); }
        catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
    }
    private static void window(ClientGameTestContext context, AgencyView view) {
        var requests = new java.util.ArrayList<AgencyPayloads.Request>();
        var previous = context.computeOnClient(client -> ClientCampaignHud.country().isEmpty() ? HudPayloads.State.HIDDEN : HudPayloads.State.of(ClientCampaignHud.country(), ClientCampaignHud.hud()));
        context.runOnClient(client -> ClientCampaignHud.accept(HudPayloads.State.of(view.country(), ClientCampaignHud.hud())));
        context.runOnClient(client -> client.options.guiScale().set(2));
        for (int[] size : new int[][]{{2560, 1440}, {1920, 1080}, {1280, 720}}) {
            requests.clear();
            context.getInput().resizeWindow(size[0], size[1]);
            context.waitTicks(2);
            context.setScreen(() -> new AgencyScreen(null, view.session(), view, requests::add));
            context.runOnClient(client -> press((AgencyScreen)client.gui.screen(), "정보공동체"));
            context.getInput().setCursorPos(4, size[1] - 4);
            context.waitTicks(3);
            context.takeScreenshot("hoi-agency-upgrades-running-" + size[0] + "-gui2");
            boolean fits = size[1] >= 1080;
            context.runOnClient(client -> {
                var screen = (AgencyScreen)client.gui.screen();
                var shown = upgrades(screen);
                require(shown.size() == 24 == fits, "Only a window lower than the original list scrolls: " + shown.size());
                var first = shown.getFirst();
                int left = first.getX(), top = first.getY();
                if (!fits) {
                    screen.mouseScrolled(left, top, 0, -1);
                    require(upgrades(screen).getFirst().getY() + upgrades(screen).getFirst().getHeight() < top + first.getHeight(), "The wheel scrolls the upgrades");
                    screen.mouseScrolled(left, top, 0, 1);
                    require(upgrades(screen).getFirst().getY() == top, "The wheel returns to the first branch");
                }
                press(screen, "개선 창 닫기"); press(screen, "신호 정보");
                var last = upgrades(screen).getLast();
                require(last.getHeight() == first.getHeight(), "The branch button brings its branch into the window: " + last.getHeight() + "/" + first.getHeight());
                require(upgrades(screen).stream().allMatch(b -> screen.covers(b.getX(), b.getY() - 30) && screen.covers(b.getX() + b.getWidth(), b.getY() + b.getHeight())), "Upgrades stay below the header and inside the window");
            });
            context.waitTicks(3);
            context.takeScreenshot("hoi-agency-upgrades-branch-" + size[0] + "-gui2");
            context.runOnClient(client -> {
                var screen = (AgencyScreen)client.gui.screen();
                press(screen, "개선 창 닫기"); press(screen, "정보공동체");
                var cancel = screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button b && b.active && b.getMessage().getString().equals("사업 취소")).map(c -> (net.minecraft.client.gui.components.Button)c).toList();
                require(cancel.size() == 1, "The running upgrade carries the cancel button: " + cancel.size());
                var cross = cancel.getFirst();
                screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(cross.getX() + cross.getWidth() / 2.0, cross.getY() + cross.getHeight() / 2.0, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
                require(requests.isEmpty() && client.gui.screen() instanceof CommanderConfirmation, "The cross asks before it cancels the running upgrade: " + requests);
                ((net.minecraft.client.gui.components.Button)((CommanderConfirmation)client.gui.screen()).choiceButton("ok")).onPress(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0));
                require(client.gui.screen() == screen && requests.size() == 1 && requests.getFirst().item().equals("cancel_project"), "The answer cancels the running upgrade: " + requests);
                screen.keyPressed(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE, 0, 0));
                require(client.gui.screen() == screen && upgrades(screen).isEmpty(), "Escape closes only the upgrade window");
            });
        }
        context.setScreen(() -> null);
        context.runOnClient(client -> ClientCampaignHud.accept(previous));
        context.getInput().resizeWindow(1600, 1000);
        context.waitTicks(2);
    }
    public static void run(ClientGameTestContext context) {
        var view = source("prc-agency-recruit-candidates");
        var running = source("prc-agency-upgrade-running");
        var upgrade = view.items().stream().filter(i -> i.id().equals("upgrade:DOMESTIC_INTELLIGENCE")).findFirst().orElseThrow();
        var requests = new java.util.ArrayList<AgencyPayloads.Request>();
        context.setScreen(() -> new AgencyScreen(null, view.session(), view, requests::add));
        context.waitTicks(2);
        context.runOnClient(client -> {
            var screen = (AgencyScreen)client.gui.screen();
            for (var label : List.of("모집된 요원", "적에게 포획된 요원", "적에게 사살당한 정보원"))
                require(!button(screen, label).active, "Operative indicators keep tooltips without accepting clicks");
            press(screen, "정보공동체");
            require(!button(screen, "암호학").active, "Upgrade overlay blocks background tabs");
            press(screen, upgrade.title());
            require(requests.size() == 1 && requests.getFirst().item().equals(upgrade.id()), "Clicking the visible enabled upgrade label must send its issued request: " + requests);
            press(screen, "개선 창 닫기");
            require(!button(screen, "정보원 모집").active, "Pending agency action disables recruitment");
            screen.update(new AgencyView(view.session(), 0, "", "", "", List.of(), "정보기관을 다시 열어주세요. "));
            require(client.gui.screen() == null, "Revocation closes even a newer private snapshot");
        });
        for (boolean stillEnabled : new boolean[]{true, false}) {
            requests.clear();
            context.setScreen(() -> new AgencyScreen(null, view.session(), view, requests::add));
            context.runOnClient(client -> {
                var screen = (AgencyScreen)client.gui.screen();
                press(screen, "정보공동체");
                for (int i = 0; i < 60; i++) screen.tick();
                press(screen, upgrade.title()); press(screen, upgrade.title());
                require(requests.size() == 1 && requests.getFirst().kind() == AgencyPayloads.Kind.REFRESH, "Upgrade waits for the in-flight refresh revision");
                var next = stillEnabled ? new AgencyView(view.session(), view.revision() + 1, view.country(), view.name(), view.status(), view.items(), "", view.candidates()) : running;
                screen.update(next); screen.update(next);
                require(requests.size() == (stillEnabled ? 2 : 1), "Queued click must run once only if still available");
                require(!stillEnabled || requests.getLast().revision() == next.revision() && requests.getLast().item().equals(upgrade.id()), "Queued action must use the refreshed issued choice");
            });
        }
        window(context, running);
        context.runOnClient(client -> {
            for(String path:List.of("section","operatives","tab0","tab1","operation_row0","operation_row1","operation_bottom"))
                if(client.getResourceManager().getResource(Identifier.parse("hoi:textures/gui/agency/ui/"+path+".png")).isEmpty())
                    throw new AssertionError("Missing original agency UI asset " + path);
            for (int i = 0; i < 14; i++)
                if (client.getResourceManager().getResource(Identifier.parse("hoi:textures/gui/agency/researched/" + i + ".png")).isEmpty())
                    throw new AssertionError("Missing original agency indicator frame " + i);
        });
    }
}
