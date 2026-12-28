package dev.hoi.client.screen.agency;

import dev.hoi.protocol.agency.AgencyView.Item;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.resources.Identifier;

public final class AgencyScreenChecks {
    private static void press(AgencyScreen screen, String label) {
        var button = screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().equals(label)).map(c -> (net.minecraft.client.gui.components.Button)c).findFirst().orElseThrow();
        screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() * .7, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
    }
    private static List<AgencyUpgradeButton> upgrades(AgencyScreen screen) {
        return screen.children().stream().filter(AgencyUpgradeButton.class::isInstance).map(AgencyUpgradeButton.class::cast).toList();
    }
    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
    private static void window(ClientGameTestContext context, List<Item> items, Item running) {
        var requests = new java.util.ArrayList<dev.hoi.protocol.agency.AgencyPayloads.Request>();
        var entries = new java.util.ArrayList<>(items);
        entries.add(new Item("cancel_project", "upgrades", running.title(), "국내 정보 · 12일 남음", "국내 정보 개선 취소", "agency/recruit", "", true, .6, List.of()));
        var view = new dev.hoi.protocol.agency.AgencyView("agency-window", 1, "KOR", "국가정보원", "", entries, "");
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
                require(shown.size() == 23 == fits, "Only a window lower than the original list scrolls: " + shown.size());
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
                require(requests.size() == 1 && requests.getFirst().item().equals("cancel_project"), "The cross cancels the running upgrade: " + requests);
                screen.keyPressed(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE, 0, 0));
                require(client.gui.screen() == screen && upgrades(screen).isEmpty(), "Escape closes only the upgrade window");
            });
        }
        context.getInput().resizeWindow(1600, 1000);
        context.waitTicks(2);
    }
    public static void run(ClientGameTestContext context, List<Item> items) {
        var partial = items.stream().filter(i -> i.id().equals("upgrade:domestic_intelligence")).findFirst().orElseThrow();
        if (AgencyScreen.upgradeStages(partial) != 4 || AgencyScreen.upgradeLevel(partial) != 2
                || !AgencyScreen.upgradeIndicator(partial).equals("agency/researched/11"))
            throw new AssertionError("Two of four agency levels must use the original two-stripe indicator");
        var requests = new java.util.ArrayList<dev.hoi.protocol.agency.AgencyPayloads.Request>();
        var view = new dev.hoi.protocol.agency.AgencyView("agency-click", 1, "KOR", "국가정보원", "", items, "");
        context.setScreen(() -> new AgencyScreen(null, view.session(), view, requests::add));
        context.waitTicks(2);
        context.runOnClient(client -> {
            var screen = (AgencyScreen)client.gui.screen();
            var tab = screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().equals("정보공동체")).map(c -> (net.minecraft.client.gui.components.Button)c).findFirst().orElseThrow();
            screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(tab.getX()+tab.getWidth()/2.0,tab.getY()+tab.getHeight()/2.0,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0)),false);
            var button = screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().equals(partial.title())).map(c -> (net.minecraft.client.gui.components.Button)c).findFirst().orElseThrow();
            screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(button.getX()+button.getWidth()/2.0,button.getY()+47,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0)),false);
            if (requests.size()!=1 || !requests.getFirst().item().equals(partial.id())) throw new AssertionError("Clicking the visible enabled upgrade label must send its issued request: " + requests);
        });
        for (boolean stillEnabled : new boolean[]{true, false}) {
            requests.clear();
            context.setScreen(() -> new AgencyScreen(null, view.session(), view, requests::add));
            context.runOnClient(client -> {
                var screen = (AgencyScreen)client.gui.screen();
                press(screen, "정보공동체");
                for (int i = 0; i < 60; i++) screen.tick();
                press(screen, partial.title()); press(screen, partial.title());
                if (requests.size() != 1 || requests.getFirst().kind() != dev.hoi.protocol.agency.AgencyPayloads.Kind.REFRESH)
                    throw new AssertionError("Upgrade waits for the in-flight refresh revision");
                var updated = items.stream().map(i -> i.id().equals(partial.id()) ? new Item(i.id(), i.group(), i.title(), i.value(), i.detail(), i.texture(), i.button(), stillEnabled, i.progress(), i.parameters()) : i).toList();
                var next = new dev.hoi.protocol.agency.AgencyView(view.session(), 2, view.country(), view.name(), "", updated, "");
                screen.update(next); screen.update(next);
                if (requests.size() != (stillEnabled ? 2 : 1)) throw new AssertionError("Queued click must run once only if still available");
                if (stillEnabled && (requests.getLast().revision() != 2 || !requests.getLast().item().equals(partial.id())))
                    throw new AssertionError("Queued action must use the refreshed issued choice");
            });
        }
        window(context, items, partial);
        var searchItems = new java.util.ArrayList<>(items);
        searchItems.add(new Item("search_fixture", "operations", "대상 검색", "", "", "agency/cryptology", "선택", true, -1,
                List.of(new dev.hoi.protocol.agency.AgencyView.Parameter("대상 국가", List.of(new dev.hoi.protocol.agency.AgencyView.Choice("KOR", "대한민국"), new dev.hoi.protocol.agency.AgencyView.Choice("JAP", "일본"))))));
        var searchable = new dev.hoi.protocol.agency.AgencyView(view.session(), 1, view.country(), view.name(), "", searchItems, "");
        context.setScreen(() -> new AgencyScreen(null, view.session(), searchable, requests::add));
        context.runOnClient(client -> {
            var screen = (AgencyScreen)client.gui.screen();
            press(screen, "작전"); press(screen, "대상 검색"); press(screen, "대상 국가: 대한민국");
            var input = (net.minecraft.client.gui.components.EditBox)screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.EditBox).findFirst().orElseThrow();
            input.setValue("대한민국"); input.setCursorPosition(1); input.setHighlightPos(3);
            screen.update(new dev.hoi.protocol.agency.AgencyView(view.session(), 2, view.country(), view.name(), "", searchItems, ""));
            if (!screen.children().contains(input) || screen.getFocused() != input || !input.isFocused()
                    || input.getCursorPosition() != 1 || !input.getHighlighted().equals("한민"))
                throw new AssertionError("Agency search retains its editor, focus and selection across refresh");
            input.insertText("국");
            if (!input.getValue().equals("대국국") || screen.getFocused() != input) throw new AssertionError("Search filtering must not reset typing");
        });
        context.runOnClient(client -> {
            for(String path:List.of("section","operatives","tab0","tab1","operation_row0","operation_row1","target","clipboard_top","operation_bottom"))
                if(client.getResourceManager().getResource(Identifier.parse("hoi:textures/gui/agency/ui/"+path+".png")).isEmpty())
                    throw new AssertionError("Missing original agency UI asset " + path);
            for (int i = 0; i < 14; i++)
                if (client.getResourceManager().getResource(Identifier.parse("hoi:textures/gui/agency/researched/" + i + ".png")).isEmpty())
                    throw new AssertionError("Missing original agency indicator frame " + i);
        });
    }
}
