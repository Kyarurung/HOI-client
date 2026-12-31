package dev.hoi.client.screen.diplomacy;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.ScreenMenu;
import dev.hoi.client.screen.politics.PoliticsChoice;
import dev.hoi.protocol.agency.*;
import dev.hoi.protocol.country.*;
import dev.hoi.protocol.dialog.*;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.menu.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import java.util.*;

public final class DiplomacyCountryScreenChecks {
    public static void authoritativePoliticsTooltips(ClientGameTestContext context) {
        String directory = System.getenv("HOI_POLITICS_PREVIEW");
        if (directory == null) return;
        context.getInput().resizeWindow(2560, 1440);
        context.runOnClient(c -> c.options.guiScale().set(2));
        context.runOnClient(c -> {
            String prose = "첫 문장. 두 번째 문장!\n\n다음 구역: +1.25%. 유지됩니다.";
            String wrapped = dev.hoi.client.ui.tooltip.Tooltips.sentences(prose);
            if (!wrapped.equals("첫 문장.\n두 번째 문장!\n\n다음 구역: +1.25%.\n유지됩니다."))
                throw new AssertionError("Sentence wrapping changed paragraphs or decimals: " + wrapped);
            var colored = net.minecraft.network.chat.Component.literal("첫 문장. 다음 문장.").withColor(0x55FF55);
            var rewritten = dev.hoi.client.ui.tooltip.Tooltips.sentences(colored);
            if (!rewritten.getString().equals("첫 문장.\n다음 문장.") || !rewritten.visit((style, part) ->
                    style.getColor() != null && style.getColor().getValue() == 0x009F03 ? Optional.of(true) : Optional.empty(),
                    net.minecraft.network.chat.Style.EMPTY).orElse(false)) throw new AssertionError("Sentence wrapping lost style");
            for (String effect : List.of("안정도: §a+4%§r", "저항 활동 확률: §a-20%§r", "월간 인플레이션: §4+0.1%§r", "금리: §e+5%§r", "매일 사회자유주의 지지도: §a+0.01§r")) {
                var colors = new java.util.HashSet<Integer>();
                var icons = new java.util.concurrent.atomic.AtomicInteger();
                for (var line : dev.hoi.client.ui.tooltip.Tooltips.lines(c.font, effect, 1280))
                    line.accept((index, style, character) -> {
                        if (character >= 0xe000 && character <= 0xf8ff) icons.incrementAndGet();
                        if (style.getColor() != null) colors.add(style.getColor().getValue());
                        return true;
                    });
                int expected = effect.contains("§a") ? 0x009F03 : effect.contains("§4") ? 0xFF3232 : 0xFFBD00;
                if (icons.get() != 0 || !colors.contains(expected))
                    throw new AssertionError("Non-stat effects keep their value color without an inferred icon: " + effect + " " + colors);
            }
        });
        try {
            partyChartTooltips(context, directory);
            var menu = new MenuPayloads.OpenScreen(java.nio.file.Files.readString(
                    java.nio.file.Path.of(directory, "KNU.json"))).view();
            var previous = context.computeOnClient(c -> ClientCampaignHud.visible() ? HudPayloads.State.of(ClientCampaignHud.country(), ClientCampaignHud.hud()) : HudPayloads.State.HIDDEN);
            context.runOnClient(c -> ClientCampaignHud.accept(HudPayloads.State.of("KNU", menu.hud())));
            context.setScreen(() -> new ScreenMenu(menu));
            context.waitTicks(3);
            for (String key : List.of("supplies", "nuclear", "gdp", "debt")) {
                var point = context.computeOnClient(c -> {
                    int width = c.gui.screen().width;
                    var items = dev.hoi.client.ui.hud.HudMenuBar.indicators(menu.hud());
                    int x = dev.hoi.client.ui.hud.HudMenuBar.statsLeft(width);
                    int total = items.stream().mapToInt(dev.hoi.client.ui.hud.HudMenuBar.HudIndicator::width).sum();
                    for (var item : items) {
                        if (item.icon().equals("gdp")) x += Math.max(0, dev.hoi.client.ui.hud.HudMenuBar.statsRight(width)
                                - dev.hoi.client.ui.hud.HudMenuBar.statsLeft(width) - total - 3);
                        if (item.icon().equals(key)) {
                            if (item.raw() == null && !item.value().equals(item.icon().equals("supplies")?"0%":"0")) throw new AssertionError("Missing HUD value must display zero: " + key);
                            var text = new StringBuilder();
                            for (var line : dev.hoi.client.ui.hud.HudTooltip.body(c.font, width, menu.hud(), item))
                                line.accept((index, style, character) -> { text.appendCodePoint(character); return true; });
                            if (text.indexOf("—") >= 0) throw new AssertionError("Obsolete HUD placeholder: " + key);
                            double scale = c.getWindow().getGuiScale();
                            return new double[]{(x + item.width() / 2.0) * scale, 7 * scale};
                        }
                        x += item.width();
                    }
                    throw new AssertionError("Missing HUD indicator: " + key);
                });
                context.getInput().setCursorPos(point[0], point[1]);
                context.waitTicks(3);
                context.takeScreenshot("hoi-server-hud-" + key + "-gui2");
            }
            context.runOnClient(c -> ClientCampaignHud.accept(previous));
        } catch (java.io.IOException e) { throw new AssertionError("Server HUD snapshot unavailable", e); }
        for (String tag : List.of("KOR", "PRC")) {
            try {
                var menu = new MenuPayloads.OpenScreen(java.nio.file.Files.readString(java.nio.file.Path.of(directory, tag + ".json"))).view();
                String banner = tag.equals("KOR") ? "gfx_banner_kor_dominance_of_chaebols" : "gfx_prc_down_with_bureaucracy_banner";
                context.setScreen(() -> new ScreenMenu(menu));
                context.waitTicks(3);
                var point = context.computeOnClient(c -> {
                    var screen = (ScreenMenu)c.gui.screen();
                    var box = screen.politicsLayout().spirits();
                    int y = box.y() + box.height() / 2;
                    var texture = net.minecraft.resources.Identifier.fromNamespaceAndPath("hoi", "textures/gui/politics/art/" + banner + ".png");
                    if (c.getResourceManager().getResource(texture).isEmpty()) throw new AssertionError("Missing spirit description image: " + banner);
                    for (int x = box.x(); x < box.x() + box.width(); x++) {
                        var spirit = screen.politicsHover(x, y);
                        if (spirit != null && spirit.detail().contains(banner)) {
                            double scale = c.getWindow().getGuiScale();
                            return new double[]{x * scale, y * scale};
                        }
                    }
                    throw new AssertionError("Server spirit detail missing image marker: " + banner);
                });
                context.getInput().setCursorPos(point[0], point[1]);
                context.waitTicks(3); context.takeScreenshot("hoi-spirit-image-" + tag + "-gui2");
            } catch (java.io.IOException error) { throw new AssertionError(error); }
        }
        try {
            var menu = new MenuPayloads.OpenScreen(java.nio.file.Files.readString(java.nio.file.Path.of(directory, "PRK.json"))).view();
            context.setScreen(() -> new ScreenMenu(menu)); context.waitTicks(3);
            var point = context.computeOnClient(c -> {
                var screen = (ScreenMenu)c.gui.screen();
                var box = screen.politicsLayout().spirits();
                int y = box.y() + box.height() / 2;
                for (int x = box.x(); x < box.x() + box.width(); x++) {
                    var spirit = screen.politicsHover(x, y);
                    if (spirit != null && spirit.detail().contains("저항 활동 확률")) {
                        double scale = c.getWindow().getGuiScale();
                        return new double[]{x * scale, y * scale};
                    }
                }
                throw new AssertionError("Missing resistance activity translation");
            });
            context.getInput().setCursorPos(point[0], point[1]); context.waitTicks(3);
            context.takeScreenshot("hoi-resistance-activity-icon-gui2");
        } catch (java.io.IOException e) { throw new AssertionError(e); }
        try {
            var all = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(
                    java.nio.file.Path.of(directory, "all-country-spirits.json"))).getAsJsonObject();
            int rendered = 0;
            for (var country : all.entrySet()) for (var raw : country.getValue().getAsJsonArray()) {
                var entry = new com.google.gson.Gson().fromJson(raw, MenuView.Entry.class);
                context.runOnClient(c -> {
                    var images = java.util.regex.Pattern.compile("\\[image:([a-z0-9_/]+)\\]").matcher(entry.detail());
                    while (images.find()) {
                        var texture = net.minecraft.resources.Identifier.fromNamespaceAndPath("hoi", "textures/gui/" + images.group(1) + ".png");
                        if (c.getResourceManager().getResource(texture).isEmpty())
                            throw new AssertionError(country.getKey() + " " + entry.name() + " missing image: " + texture);
                    }
                });
                context.setScreen(() -> new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.literal(country.getKey())) {
                    @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g, int mx, int my, float delta) {
                        g.fill(0, 0, width, height, 0xFF202226);
                        dev.hoi.client.ui.politics.PoliticsTooltip.draw(g, font, entry, 20, 30, width, height, 0);
                    }
                });
                context.waitTicks(1);
                rendered++;
            }
            if (all.size() < 100 || rendered < 50) throw new AssertionError("All-country spirit fixture unexpectedly incomplete: " + rendered);
        } catch (java.io.IOException e) { throw new AssertionError(e); }
        String[] tags = {"KOR", "KOR", "KOR", "KOR", "KOR", "PRC", "KOR", "PRC", "PRK", "CAM"};
        String[] labels = {"내무장관", "금리법", "군사 훈련", "여성권", "산업 개발", "공군참모총장", "지도자", "지도자", "지도자", "지도자"};
        for (int i = 0; i < labels.length; i++) {
            final MenuView menu;
            try {
                menu = new MenuPayloads.OpenScreen(java.nio.file.Files.readString(
                        java.nio.file.Path.of(directory, tags[i] + ".json"))).view();
            } catch (java.io.IOException e) { throw new AssertionError("Server tooltip snapshot unavailable", e); }
            String label = labels[i];
            context.setScreen(() -> new ScreenMenu(menu));
            context.waitTicks(3);
            var point = context.computeOnClient(c -> {
                var screen = (ScreenMenu)c.gui.screen();
                int x, y;
                if (label.equals("지도자")) {
                    var box = screen.politicsLayout().leader();
                    x = box.x() + box.width() / 2;
                    y = box.y() + box.height() / 2;
                } else {
                    var button = screen.children().stream().filter(w -> w instanceof Button b
                            && b.getMessage().getString().startsWith(label + " · "))
                            .map(w -> (Button)w).findFirst().orElseThrow();
                    x = button.getX() + button.getWidth() / 2;
                    y = button.getY() + button.getHeight() / 2;
                }
                var entry = screen.politicsHover(x, y);
                if (entry == null || (!label.equals("지도자") && entry.detail().isBlank())) throw new AssertionError("Missing server effect tooltip: " + label);
                if (label.equals("지도자") && !entry.detail().equals(entry.detail().strip()))
                    throw new AssertionError("Leader tooltip has empty boundary rows: " + entry.detail());
                double scale = c.getWindow().getGuiScale();
                return new double[]{x * scale, y * scale};
            });
            context.getInput().setCursorPos(point[0], point[1]);
            context.waitTicks(3);
            context.takeScreenshot("hoi-server-policy-" + i + "-gui2");
        }
        try {
            var backdrop = new MenuPayloads.OpenScreen(java.nio.file.Files.readString(java.nio.file.Path.of(directory,"KOR.json"))).view();
            context.setScreen(() -> new ScreenMenu(backdrop));context.waitTicks(3);
            var economyPoint=context.computeOnClient(c -> {
                var screen=(ScreenMenu)c.gui.screen();
                var box=screen.politicsLayout().economy();
                double scale=c.getWindow().getGuiScale();
                return new double[]{(box.x()+box.width()/2.0)*scale,(box.y()+box.height()/2.0)*scale};
            });
            context.getInput().setCursorPos(economyPoint[0],economyPoint[1]);context.waitTicks(3);
            context.takeScreenshot("hoi-economic-model-icon-spacing-gui2");
            var partyPoint=context.computeOnClient(c -> {
                var screen=(ScreenMenu)c.gui.screen();
                int pane=dev.hoi.client.ui.UiPanelLayout.width(MenuTab.POLITICS,screen.width);
                var layout=new dev.hoi.client.ui.politics.PoliticsLayout(pane,dev.hoi.client.ui.hud.HudMenuBar.height(screen.width));
                var list=layout.parties();
                for(int i=0;i<20;i++) {
                    int x=list.x()+8,y=list.y()+4+i*11+5;
                    var entry=screen.politicsHover(x,y);
                    if(entry!=null && entry.icon().startsWith("politics/party/") && entry.progress() >= .4 && entry.progress() < .5) {
                        if(!entry.value().matches("[0-9]+\\.[0-9]{2}%"))throw new AssertionError("Party precision: "+entry.value());
                        double scale=c.getWindow().getGuiScale();return new double[]{x*scale,y*scale};
                    }
                }
                throw new AssertionError("No original 40-50 percent party tooltip");
            });
            context.getInput().setCursorPos(partyPoint[0],partyPoint[1]);context.waitTicks(3);
            context.takeScreenshot("hoi-party-source-precision-gui2");
            for(String power:List.of("0","2000","minority","economic","farming")) {
                var choices=new com.google.gson.Gson().fromJson(java.nio.file.Files.readString(java.nio.file.Path.of(directory,"choices-"+power+".json")),DialogView.class);
                context.setScreen(() -> new ScreenMenu(backdrop));context.waitTicks(3);
                context.runOnClient(c -> c.gui.setScreen(new PoliticsChoice(choices,c.gui.screen())));
                context.getInput().setCursorPos(1600,1000);context.waitTicks(3);
                context.takeScreenshot("hoi-politics-cost-"+power+"-gui2");
                var point=context.computeOnClient(c -> {
                    var screen=c.gui.screen();
                    var buttons=screen.children().stream().filter(w -> w instanceof Button).map(w -> (Button)w).toList();
                    var button=buttons.get(!power.equals("0")&&!power.equals("2000") ? buttons.size() - 1 : 1);
                    double scale=c.getWindow().getGuiScale();
                    return new double[]{(button.getX()+button.getWidth()/2.0)*scale,(button.getY()+button.getHeight()/2.0)*scale};
                });
                context.getInput().setCursorPos(point[0],point[1]);context.waitTicks(18);
                context.takeScreenshot("hoi-politics-choice-tooltip-"+power+"-gui2");
            }
            for (int index = 0; index < 6; index++) {
                var cabinet = new com.google.gson.Gson().fromJson(java.nio.file.Files.readString(java.nio.file.Path.of(directory, "cabinet-" + index + ".json")), DialogView.class);
                context.setScreen(() -> new ScreenMenu(backdrop)); context.waitTicks(2);
                context.runOnClient(c -> c.gui.setScreen(new PoliticsChoice(cabinet, c.gui.screen())));
                context.getInput().setCursorPos(1800, 1100); context.waitTicks(3);
                context.takeScreenshot("hoi-government-candidates-" + index + "-gui2");
            }
            var party=dev.hoi.client.ui.hud.HudMenuBar.indicators(backdrop.hud()).stream().filter(i -> i.icon().equals("party_support")).findFirst().orElseThrow();
            if(!party.value().matches("[0-9]+%"))throw new AssertionError("HUD party precision: "+party.value());
        } catch(java.io.IOException e) {throw new AssertionError("Cost snapshots unavailable",e);}
        try {
            var source = new MenuPayloads.OpenScreen(java.nio.file.Files.readString(
                    java.nio.file.Path.of(directory, "KOR.json"))).view();
            var pages = source.pages().stream().map(page -> page.tab() != MenuTab.POLITICS ? page
                    : new MenuView.Page(page.tab(), page.sections().stream().map(section -> !section.title().equals("국가 중점") ? section
                            : new MenuView.Section(section.title(), section.icon(), section.entries().stream().map(entry -> entry.progress() < 0 ? entry
                                    : new MenuView.Entry(entry.name(), entry.value(), entry.detail(), .5, entry.icon())).toList())).toList())).toList();
            context.setScreen(() -> new ScreenMenu(new MenuView(source.country(), source.countryName(), source.date(), source.speed(),
                    pages, source.hud(), source.manufacturers(), source.balance())));
            context.getInput().setCursorPos(1500, 800);
            context.waitTicks(3);
            context.takeScreenshot("hoi-focus-half-progress-fixture-gui2");
        } catch (java.io.IOException e) { throw new AssertionError("Server focus snapshot unavailable", e); }
        try {
            var foreign = new CountryPayloads.Response(java.util.UUID.randomUUID().toString(),
                    java.nio.file.Files.readString(java.nio.file.Path.of(directory, "diplomacy-PRC.json"))).view();
            context.setScreen(() -> new DiplomacyCountryScreen(foreign));
            context.getInput().setCursorPos(1500, 800);
            context.waitTicks(3);
            context.takeScreenshot("hoi-server-diplomacy-PRC-gui2");
            var spiritPoint = context.computeOnClient(c -> {
                var screen = (DiplomacyCountryScreen)c.gui.screen();
                int pane = screen.panelWidth();
                int top = dev.hoi.client.ui.hud.HudMenuBar.height(screen.width);
                var header = new DiplomacyHeader(foreign, pane);
                int y = DiplomacyHeader.spiritsTop(top, pane) + 10;
                for (int x = 0; x < pane; x++) {
                    var spirit = header.spiritAt(x, y, pane, top);
                    if (spirit != null && spirit.detail().contains("gfx_prc_down_with_bureaucracy_banner")) {
                        double scale = c.getWindow().getGuiScale();
                        return new double[]{x * scale, y * scale};
                    }
                }
                throw new AssertionError("Diplomacy spirit banner not available");
            });
            context.getInput().setCursorPos(spiritPoint[0], spiritPoint[1]);
            context.waitTicks(3); context.takeScreenshot("hoi-diplomacy-spirit-image-PRC-gui2");
            context.getInput().setCursorPos(65, 300);
            context.waitTicks(3);
            context.takeScreenshot("hoi-server-diplomacy-leader-PRC-gui2");
            context.getInput().setCursorPos(1500, 800);
            var changed = new CountryPayloads.Response(java.util.UUID.randomUUID().toString(),
                    java.nio.file.Files.readString(java.nio.file.Path.of(directory, "diplomacy-PRC-changed.json"))).view();
            context.runOnClient(c -> {
                var screen = (DiplomacyCountryScreen)c.gui.screen();
                screen.update(CountryPayloads.Response.of(java.util.UUID.randomUUID().toString(), changed));
                if (!screen.view().equals(foreign)) throw new AssertionError("Unissued party update accepted");
                screen.update(CountryPayloads.Response.of(screen.token(), changed));
                if (!screen.view().equals(changed)) throw new AssertionError("Party update not applied");
            });
            context.waitTicks(3);
            context.takeScreenshot("hoi-server-diplomacy-PRC-changed-gui2");
            var originalMenu = new MenuPayloads.OpenScreen(java.nio.file.Files.readString(
                    java.nio.file.Path.of(directory, "PRC.json"))).view();
            var changedMenu = new MenuPayloads.OpenScreen(java.nio.file.Files.readString(
                    java.nio.file.Path.of(directory, "PRC-changed.json"))).view();
            context.setScreen(() -> new ScreenMenu(originalMenu));
            context.waitTicks(3);
            context.takeScreenshot("hoi-server-parties-PRC-gui2");
            context.runOnClient(c -> ((ScreenMenu)c.gui.screen()).update(changedMenu));
            context.waitTicks(3);
            context.takeScreenshot("hoi-server-parties-PRC-changed-gui2");
        } catch (java.io.IOException e) { throw new AssertionError("Server diplomacy snapshot unavailable", e); }
        try {
            var menu = new MenuPayloads.OpenScreen(java.nio.file.Files.readString(java.nio.file.Path.of(directory, "KNU.json"))).view();
            context.setScreen(() -> new ScreenMenu(menu));
            context.getInput().setCursorPos(1500, 800);
            context.waitTicks(3);
            context.takeScreenshot("hoi-server-politics-KNU-gui2");
            var foreign = new CountryPayloads.Response(java.util.UUID.randomUUID().toString(),
                    java.nio.file.Files.readString(java.nio.file.Path.of(directory, "diplomacy-KNU.json"))).view();
            context.setScreen(() -> new DiplomacyCountryScreen(foreign));
            context.waitTicks(3);
            context.runOnClient(client -> {
                if (!foreign.name().equals("카렌 민족해방군")) throw new AssertionError("TFR Korean Myanmar name missing");
                if (((DiplomacyCountryScreen)client.gui.screen()).children().stream()
                        .filter(w -> w instanceof Button b && foreign.actions().entries().stream().anyMatch(a -> a.name().equals(b.getMessage().getString()))).count() != foreign.actions().entries().size())
                    throw new AssertionError("Myanmar diplomacy actions not rendered");
            });
            context.takeScreenshot("hoi-server-diplomacy-KNU-gui2");
        } catch (java.io.IOException e) { throw new AssertionError("Myanmar server snapshot unavailable", e); }
        context.getInput().setCursorPos(1500, 800);
        context.getInput().resizeWindow(1600, 1000);
        context.waitTicks(3);
    }
    public static void politicsHover(ClientGameTestContext context, MenuView source) {
        var head = entries(source, "정부").getFirst();
        context.setScreen(() -> new ScreenMenu(source));
        context.waitTicks(2);
        context.runOnClient(c -> {
            var screen = (ScreenMenu)c.gui.screen(); var layout = screen.politicsLayout();
            var policy = screen.children().stream().filter(w -> w instanceof Button b && b.getMessage().getString().equals(head.name() + " · " + head.value()))
                    .map(w -> (Button)w).findFirst().orElseThrow();
            var effects = screen.politicsHover(policy.getX() + 2, policy.getY() + 2);
            if (!head.equals(effects)) throw new AssertionError("Government hover exposes current effect values");
            for (int pane : new int[]{248,363,726}) {
                var sizing = new dev.hoi.client.ui.politics.PoliticsLayout(pane, 40);
                var focusImage = sizing.focusImage();
                if (Math.abs(sizing.x(187) + 107 * sizing.scale() * 49.5 / 107 - sizing.x(197 + 80 / 2.0)) > .5
                        || focusImage.width() != focusImage.height())
                    throw new AssertionError("Focus must center its original frame on the icon");
                var art = sizing.box(dev.hoi.client.ui.politics.PoliticsLayout.ART_X, dev.hoi.client.ui.politics.PoliticsLayout.ART_Y,
                        dev.hoi.client.ui.politics.PoliticsLayout.ART_WIDTH, dev.hoi.client.ui.politics.PoliticsLayout.ART_HEIGHT);
                var cells = List.of(sizing.leader(), sizing.focus(), sizing.union(), sizing.ideology(), sizing.spirits(), sizing.government(), sizing.election(),
                        sizing.parties(), sizing.economy(), sizing.economyName(), sizing.faction(), sizing.partyChart(), sizing.balance(), sizing.status(0), sizing.status(1));
                var originalOverlaps = java.util.Map.of(List.of(4, 7), 4, List.of(4, 12), 2, List.of(5, 9), 6, List.of(7, 12), 8);
                for (int a = 0; a < cells.size(); a++) {
                    var box = cells.get(a);
                    if (box.x() < art.x() || box.y() < art.y() || box.x() + box.width() > art.x() + art.width() || box.y() + box.height() > art.y() + art.height())
                        throw new AssertionError("Politics cell " + a + " must stay inside the original pol_view_bg_new art at pane " + pane);
                    for (int b = a + 1; b < cells.size(); b++) {
                        var other = cells.get(b);
                        int depth = Math.min(Math.min(box.x() + box.width(), other.x() + other.width()) - Math.max(box.x(), other.x()),
                                Math.min(box.y() + box.height(), other.y() + other.height()) - Math.max(box.y(), other.y()));
                        Integer original = originalOverlaps.get(List.of(a, b));
                        if (original == null ? depth > 0 : depth > Math.ceil(original * sizing.scale()) + 1)
                            throw new AssertionError("Politics cells " + a + " and " + b + " overlap beyond the original countrypoliticsview layout at pane " + pane);
                    }
                }
                if (sizing.contentTop() < art.y() + art.height())
                    throw new AssertionError("Ideas must start below the original politics art");
                if (sizing.election().y() + sizing.election().height() > sizing.government().y()
                        || sizing.election().x() + sizing.election().width() >= sizing.parties().x()
                        || sizing.partyChart().x() + sizing.partyChart().width() >= sizing.parties().x())
                    throw new AssertionError("Square cells and chart must not overlap their neighbours");
            }
            for (var box : List.of(layout.economy(), layout.ideology(), layout.faction()))
                if (screen.politicsHover(box.x() + 2, box.y() + 2) == null) throw new AssertionError("Political information cells must expose their tooltip even without extra details");
            for (var child : screen.children()) if (child instanceof Button button) {
                if (button.getMessage().getString().equals("세력")) throw new AssertionError("Faction emblem must not navigate from politics");
                if (button.getMessage().getString().equals("점령지") && button.active) throw new AssertionError("Empty occupation list must be disabled");
                if (button.getMessage().getString().equals("협력정부") && button.active) throw new AssertionError("The collaboration icon opens no window and must not take clicks");
            }
            var leader = layout.leader(); var image = layout.focusImage(); var title = layout.focusTitle();
            if (layout.election().x() + layout.election().width() >= layout.parties().x()
                    || layout.government().x() + layout.government().width() >= layout.parties().x())
                throw new AssertionError("Party names need the space beside government and election");
            if (!screen.politicsHover(leader.x()+5,leader.y()+10).equals(screen.politicsHover(leader.x()+5,leader.y()+leader.height()-8)))
                throw new AssertionError("Portrait and name must occupy one continuous cell");
            var focus = screen.children().stream().filter(w -> w instanceof Button b && b.getMessage().getString().equals("국가 중점"))
                    .map(w -> (Button)w).findFirst().orElseThrow();
            if (focus.isMouseOver(image.x()+2,image.y()+2) || !focus.isMouseOver(title.x()+2,title.y()+2))
                throw new AssertionError("Only focus title must be clickable");
        });
        var spirits = new ArrayList<>(entries(source, "국가 정신"));
        spirits.addAll(entries(DiplomacySourceViews.menu("mio-menu-prc"), "국가 정신"));
        context.setScreen(() -> new ScreenMenu(replaced(source, "국가 정신", spirits)));
        context.waitTicks(2);
        context.runOnClient(c -> {
            var screen = (ScreenMenu)c.gui.screen(); var strip=screen.politicsLayout().spirits(); int x=strip.x()+6,y=strip.y()+strip.height()/2;
            if(screen.politicsHover(strip.x()+1,y)!=null)throw new AssertionError("Spirit spacer must stay empty");
            var first=screen.politicsHover(x,y);screen.mouseScrolled(x,y,-3,0);
            var last=screen.politicsHover(x,y);
            if(first==null||last==null||first.equals(last))throw new AssertionError("Horizontal scroll must expose later spirits");
            screen.mouseScrolled(x,y,0,100);
            if(!first.equals(screen.politicsHover(x,y)))throw new AssertionError("Vertical wheel must restore strip");
            var layout=screen.politicsLayout();
            screen.mouseClicked(left(layout.x(699),layout.y(242)),false);
            if(first.equals(screen.politicsHover(x,y)))throw new AssertionError("The right arrow must expose the next spirit");
            screen.mouseClicked(left(layout.x(293),layout.y(242)),false);
            if(!first.equals(screen.politicsHover(x,y)))throw new AssertionError("The left arrow must restore the strip");
            screen.mouseClicked(left(layout.x(689),layout.y(242)),false);
            if(first.equals(screen.politicsHover(x,y)))throw new AssertionError("The end of the track must show the last spirits");
            screen.mouseDragged(left(layout.x(290),layout.y(242)),0,0);screen.mouseReleased(left(layout.x(290),layout.y(242)));
            if(!first.equals(screen.politicsHover(x,y)))throw new AssertionError("Dragging the handle back must restore the strip");
        });
        context.setScreen(() -> new ScreenMenu(source));
        context.waitTicks(2);
        context.runOnClient(c -> {
            var screen = (ScreenMenu)c.gui.screen(); var box = screen.politicsLayout().ideology();
            var entry = screen.politicsHover(box.x()+2, box.y()+2);
            var image = java.util.regex.Pattern.compile("\\[image:([^]]+)]").matcher(entry == null ? "" : entry.detail());
            if (!image.find()) throw new AssertionError("Description image is tooltip content");
            if (c.getResourceManager().getResource(net.minecraft.resources.Identifier.fromNamespaceAndPath("hoi", "textures/gui/" + image.group(1) + ".png")).isEmpty())
                throw new AssertionError("Original description image must exist: " + image.group(1));
        });
        var point = context.computeOnClient(c -> {
            var screen = (ScreenMenu)c.gui.screen(); var box = screen.politicsLayout().ideology();
            double scale = c.getWindow().getGuiScale();
            return new double[]{(box.x()+3)*scale, (box.y()+3)*scale};
        });
        context.getInput().setCursorPos(point[0],point[1]);
        context.waitTicks(28); context.takeScreenshot("hoi-politics-description-image");
        context.getInput().setCursorPos(1500,800);
        context.takeScreenshot("hoi-politics-layout");
        dev.hoi.client.ResearchScreenTest.gui2Screenshot(context, "hoi-politics-party-names");
        context.runOnClient(c -> {
            var screen = (ScreenMenu)c.gui.screen(); var list = screen.politicsLayout().parties();
            if (!screen.mouseScrolled(list.x() + 10, list.y() + 10, 0, -20))
                throw new AssertionError("Party list must scroll independently");
        });
        context.waitTicks(2); context.takeScreenshot("hoi-politics-party-list-scrolled");
        context.getInput().setCursorPos(1500,800);
        var single = spirits.getFirst();
        context.setScreen(() -> new ScreenMenu(replaced(replaced(source, "국가 정신", List.of(single)), "국가 중점", entries(DiplomacySourceViews.menu("kor-selected-menu"), "국가 중점"))));
        context.waitTicks(2);
        context.runOnClient(c -> {
            var screen = (ScreenMenu)c.gui.screen();
            var spirit = screen.politicsHover(screen.politicsLayout().spirits().x() + 6, screen.politicsLayout().spirits().y() + screen.politicsLayout().spirits().height()/2);
            if (!single.equals(spirit)) throw new AssertionError("A single spirit must start at the left edge");
        });
        context.takeScreenshot("hoi-politics-left-aligned-spirit");
        context.setScreen(() -> new ScreenMenu(source)); context.waitTicks(2);
    }
    private static void partyChartTooltips(ClientGameTestContext context, String directory) throws java.io.IOException {
        var cases = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(
                java.nio.file.Path.of(directory, "party-chart-cases.json"))).getAsJsonObject();
        if (cases.isEmpty()) throw new AssertionError("Server party chart cases are missing");
        for (var entry : cases.entrySet()) for (boolean selection : new boolean[]{false, true}) {
            String mode = selection ? "selection" : "politics";
            String json = java.nio.file.Files.readString(java.nio.file.Path.of(directory, "party-chart-" + entry.getKey() + "-" + mode + ".json"));
            var view = selection ? new MenuPayloads.SelectionPreview(json).view() : new MenuPayloads.OpenScreen(json).view();
            String icon = entry.getValue().getAsJsonArray().get(1).getAsString();
            var parties = view.page(MenuTab.POLITICS).sections().stream().flatMap(section -> section.entries().stream())
                    .filter(party -> party.icon().startsWith("politics/party/") && party.progress() >= 0).toList();
            var expected = parties.stream().filter(party -> party.icon().equals(icon)).findFirst().orElseThrow();
            double before = parties.subList(0, parties.indexOf(expected)).stream().mapToDouble(MenuView.Entry::progress).sum();
            double angle = (before + expected.progress() / 2) * Math.PI * 2;
            context.setScreen(() -> selection ? ScreenMenu.selection(view) : new ScreenMenu(view));
            context.waitTicks(3);
            var point = context.computeOnClient(c -> {
                var screen = (ScreenMenu)c.gui.screen(); var box = screen.politicsLayout().partyChart();
                double radius = dev.hoi.client.screen.politics.PoliticsPartyChart.radius(box.width()) / 2;
                double x = box.x() + dev.hoi.client.screen.politics.PoliticsPartyChart.centerX(box.width()) + Math.cos(angle) * radius;
                double y = box.y() + dev.hoi.client.screen.politics.PoliticsPartyChart.centerY(box.width()) - Math.sin(angle) * radius;
                if (!expected.equals(screen.politicsHover(x, y)))
                    throw new AssertionError("Chart must expose the complete server party entry: " + view.country() + " " + expected.name());
                if (screen.politicsHover(box.x() + 1, box.y() + 1) != null)
                    throw new AssertionError("Chart corner must not have a tooltip");
                var colors = new HashSet<Integer>();
                var rendered = new StringBuilder();
                for (var line : dev.hoi.client.ui.tooltip.Tooltips.exactLines(c.font, expected.detail(), 1280))
                    line.accept((index, style, character) -> {
                        if (style.getColor() != null) colors.add(style.getColor().getValue());
                        rendered.appendCodePoint(character);
                        return true;
                    });
                String drift = expected.detail().substring(expected.detail().indexOf("매일 변화:"));
                String plainDrift = drift.replaceAll("§.", "");
                if (rendered.indexOf(plainDrift) < 0) throw new AssertionError("Party drift precision changed: " + rendered);
                if (entry.getKey().equals("zero")) {
                    if (!expected.detail().contains("매일 변화: §e+0.00§r")) throw new AssertionError("Zero growth must use the source two-decimal format");
                } else {
                    int color = entry.getKey().equals("ruling-rise") || entry.getKey().equals("opposition-fall") ? 0x009F03 : 0xFF3232;
                    if (!colors.contains(color)) throw new AssertionError("Server drift lost its TFR color: " + expected.detail());
                }
                double scale = c.getWindow().getGuiScale();
                return new double[]{(x + (selection ? screen.selectionLeft() : 0)) * scale, y * scale};
            });
            context.getInput().setCursorPos(point[0], point[1]); context.waitTicks(3);
            context.takeScreenshot("hoi-server-" + view.country() + "-" + mode + "-party-chart-" + entry.getKey() + "-gui2");
        }
        context.getInput().setCursorPos(1500, 800);
    }
    private record Spirit(String name, String art, double stability) {}
    private static final List<Spirit> SPIRITS = List.of(new Spirit("중국공산당", "prc_chinese_communist_party", 15), new Spirit("분리주의자 문제", "prc_the_separatist_problem", -5),
            new Spirit("코로나바이러스 유행 경감", "generic_covid", -10), new Spirit("제로 코로나 정책", "prc_zero_covid_idea", 10), new Spirit("전국 봉쇄령", "prc_nationwide_lockdown_idea", 10),
            new Spirit("개방경제", "prc_open_economy_idea", -10), new Spirit("대중노선원칙", "prc_doctrine_of_the_mass_line_idea", 10), new Spirit("창홍타흑", "prc_new_red_culture_idea", -10),
            new Spirit("살아숨쉬는 관료제", "prc_organic_bureaucratism_idea", 5), new Spirit("식품 안전 개혁", "prc_food_safety_reforms", 5), new Spirit("전산 유교주의", "prc_digital_leninism_idea", 7.5),
            new Spirit("중화국수주의", "prc_chinese_exceptionalism_idea", -10), new Spirit("당내 배후중상", "prc_traitors_in_the_party_idea", -15), new Spirit("행정 충격", "prc_administrative_shock_idea", -10),
            new Spirit("공산당 내 숙청", "prc_purge_in_the_cpc_idea", -15), new Spirit("새로운 종교 정책", "prc_new_religious_policy_idea", -20), new Spirit("모두에게 번영을", "prc_prosperity_for_all_idea", 10),
            new Spirit("슈퍼컴퓨팅 스테이션 확장", "prc_expanding_supercomuter_stations_idea", 10), new Spirit("사회주의의 꿈", "prc_socialist_dream_idea", 10), new Spirit("사회주의 대동사회", "prc_socialist_harmonious_society_idea", 6),
            new Spirit("신중국혁명", "prc_new_chinese_revolution_idea", 11.5), new Spirit("중국의 신디지털 세기", "prc_chinas_new_digital_era_idea", 10), new Spirit("중국 특색 마르크스주의", "prc_marxism_with_chinese_characteristics_idea", 5),
            new Spirit("무병장수", "prc_long_and_happy_life_idea", 10));
    public static void adviserFrames(ClientGameTestContext context) {
        context.setScreen(() -> new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.literal("인물 프레임 검증")) {
            @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g, int mx, int my, float delta) {
                g.fill(0, 0, width, height, 0xFF202226);
                String[] ids = {"sov_mikhailov", "pak_jong_chon", "ast_rick_burr_chief", "hum_david_brian_stone_high_command", "mim_paul_d_rogers_high_command", "kor_lee_joung_soo_high_command"};
                for (int i = 0; i < ids.length; i++) {
                    int x = 20 + i * 195;
                    if (!dev.hoi.client.ui.UiAssets.draw(g, "politics/appointments/" + ids[i], x, 60, 124, 134))
                        throw new AssertionError("Adviser portrait is absent: " + ids[i]);
                    dev.hoi.client.ui.UiText.cell(g, font, List.of("예브게니 미하일로프", "박정천", "릭 버", "데이비드 브라이언 스톤 시니어", "폴 D. 로저스", "이정수").get(i), x - 10, 205, 180, 24, 0xFFFFFFFF, false);
                    dev.hoi.client.ui.UiAssets.draw(g, "politics/appointments/" + ids[i], x + 42, 245, 31, 34);
                }
            }
        });
        dev.hoi.client.ResearchScreenTest.gui2Screenshot(context, "hoi-adviser-original-frames");
    }
    public static List<MenuView.Section> politics() { return menu(CountryHud.UNKNOWN).page(MenuTab.POLITICS).sections(); }
    public static MenuView menu(CountryHud hud) {
        var source = DiplomacySourceViews.menu("kor-selected-menu");
        return replaced(new MenuView(source.country(), source.countryName(), source.date(), source.speed(), source.pages(), hud, source.manufacturers()), "국가 중점",
                List.of(new MenuView.Entry("21세기의 새로운 10년", "진행 중", "21세기의 새로운 10년이 밝았습니다...", .3, "politics/art/gfx_kor_a_new")));
    }
    private static List<MenuView.Entry> entries(MenuView menu, String title) {
        return menu.page(MenuTab.POLITICS).sections().stream().filter(section -> section.title().equals(title)).findFirst().orElseThrow().entries();
    }
    private static MenuView replaced(MenuView menu, String title, List<MenuView.Entry> entries) {
        var pages = menu.pages().stream().map(page -> page.tab() != MenuTab.POLITICS ? page : new MenuView.Page(page.tab(), page.sections().stream()
                .map(section -> section.title().equals(title) ? new MenuView.Section(section.title(), section.icon(), entries) : section).toList())).toList();
        return new MenuView(menu.country(), menu.countryName(), menu.date(), menu.speed(), pages, menu.hud(), menu.manufacturers());
    }
    public static void run(ClientGameTestContext context, CountryHud hud) {
        CountryPayloads.registerPayloadTypes(); CountryPayloads.registerPayloadTypes();
        context.runOnClient(client -> {
            for (var domain : AgencyIntelDomain.values()) if (client.getResourceManager().getResource(net.minecraft.resources.Identifier.parse("hoi:textures/gui/" + domain.icon + ".png")).isEmpty())
                throw new AssertionError("Missing vanilla intelligence icon: " + domain);
        });
        var reports = Arrays.stream(AgencyIntelDomain.values()).map(d -> new CountryView.Report(d,new double[]{59.6,29.6,56.6,34.3}[d.ordinal()],List.of(
                new MenuView.Entry(List.of("총 공장","총 사단 수","함대 수","총 항공기 수").get(d.ordinal()),List.of("69","13 - 21","18","373 - 476").get(d.ordinal()),""),
                new MenuView.Entry(List.of("가용 인력","배치한 병력","배치한 인력","배치한 공군 인력").get(d.ordinal()),List.of("152K","100K-138K","15K-18K","608-849").get(d.ordinal()),"")))).toList();
        var diplomacy = new ArrayList<MenuView.Entry>(List.of(
                new MenuView.Entry("관계", "비동맹", ""),
                new MenuView.Entry("집권 정당", "중국공산당", ""),
                new MenuView.Entry("이념", "덩샤오핑 이론", "", -1, "politics/art/gfx_ideology_prc_market_socialism"),
                new MenuView.Entry("지도자", "시진핑", "", -1, "politics/leaders/prc_xi_jinping"),
                new MenuView.Entry("다음 선거", "선거 없음", ""),
                new MenuView.Entry("안정도", "64.73%", "현재 안정도", .6473, "hud/stability"),
                new MenuView.Entry("전쟁 지지도", "43.21%", "현재 전쟁 지지도", .4321, "hud/war_support")));
        diplomacy.add(new MenuView.Entry("세력","동아시아 방위구상","",-1,"politics/art/gfx_faction_member"));
        for (var spirit : SPIRITS) diplomacy.add(new MenuView.Entry(spirit.name(), "", String.format(Locale.ROOT, "국가 정신\n£stability_modifier_texticon 안정도: %s%+.2f%%§r", spirit.stability() < 0 ? "§4" : "§a", spirit.stability()), -1, "politics/art/gfx_idea_" + spirit.art()));
        var fixture = new CountryView("KOR",hud,"PRC","중화인민공화국",false,List.of(new CountryView.Choice("KOR","대한민국"),new CountryView.Choice("PRC","중화인민공화국")),
                diplomacy,List.of(new MenuView.Entry("알려지지 않은 중점","","첩보 능력이 너무 낮아서 상대가 이미 완료한 국가중점에 대한 정보를 얻을 수 없습니다.")),reports,null,List.of(
                    new CountryView.Relation("세력","diplomacy/relations/faction",List.of(new CountryView.Choice("PRK","조선민주주의인민공화국"),new CountryView.Choice("LAO","라오 인민민주공화국"),new CountryView.Choice("CAM","캄보디아 왕국"),new CountryView.Choice("BRM","미얀마 연방공화국"),new CountryView.Choice("PRC","중화인민공화국"),new CountryView.Choice("VIN","베트남 사회주의 공화국"))),
                    new CountryView.Relation("군사 통행권","diplomacy/relations/offer_military_access_initiator",List.of(new CountryView.Choice("KOR","대한민국")))));
        context.setScreen(() -> new DiplomacyCountryScreen(fixture)); context.waitTicks(3); context.takeScreenshot("hoi-country-diplomacy"); dev.hoi.client.ResearchScreenTest.gui2Screenshot(context, "hoi-country-diplomacy");
        DiplomacyFlagOverlapTest.run(context, fixture);
        var sixSpirits = new CountryView(fixture.viewer(), fixture.hud(), fixture.target(), fixture.name(), fixture.shared(), fixture.countries(),
                diplomacy.subList(0, diplomacy.size() - 18), fixture.focuses(), fixture.reports(), fixture.actions(), fixture.relations());
        context.setScreen(() -> new DiplomacyCountryScreen(sixSpirits)); context.waitTicks(3);
        context.runOnClient(c -> {
            int pane = ((DiplomacyCountryScreen)c.gui.screen()).panelWidth(), top = dev.hoi.client.ui.hud.HudMenuBar.height(c.gui.screen().width);
            var header = new DiplomacyHeader(sixSpirits, pane);
            int x = DiplomacyHeader.scaled(140, pane) + 2, y = DiplomacyHeader.spiritsTop(top, pane) + 8;
            var first = header.spiritAt(x, y, pane, top);
            header.scrollSpirits(x, y, -20, pane, top);
            if (!first.equals(header.spiritAt(x, y, pane, top))) throw new AssertionError("One spirit row must not scroll into an empty row");
        });
        dev.hoi.client.ResearchScreenTest.gui2Screenshot(context, "hoi-country-six-spirits");
        var allFlags = context.computeOnClient(c -> c.getResourceManager().listResources("textures/gui/country",
                id -> id.getNamespace().equals("hoi") && id.getPath().matches("textures/gui/country/[a-z0-9]{3}/flag\\.png"))
                .keySet().stream().map(id -> id.getPath().split("/")[3].toUpperCase(Locale.ROOT)).sorted().toList());
        if (allFlags.isEmpty()) throw new AssertionError("Country flags unavailable for diplomacy coverage");
        for (String tag : allFlags) {
            var country = new CountryView(fixture.viewer(), fixture.hud(), tag, tag, false, fixture.countries(),
                    List.of(new MenuView.Entry("관계", "비동맹", "")), fixture.focuses(), fixture.reports(), null, List.of());
            context.setScreen(() -> new DiplomacyCountryScreen(country)); context.waitTicks(1);
            context.runOnClient(c -> {
                var screen = (DiplomacyCountryScreen)c.gui.screen();
                if (screen.children().stream().anyMatch(w -> w instanceof net.minecraft.client.gui.components.Button b
                        && b.getMessage().getString().startsWith("관계 ·")))
                    throw new AssertionError("Empty relations reopened the legacy diplomacy list: " + tag);
                if (screen.children().stream().noneMatch(w -> w instanceof net.minecraft.client.gui.components.Button b
                        && b.getMessage().getString().equals("외교")))
                    throw new AssertionError("Current diplomacy header missing: " + tag);
            });
        }
        System.out.println("Current diplomacy layout checked for " + allFlags.size() + " country flags");
        var source = DiplomacySourceViews.load("kor-diplomacy-PRK");
        context.setScreen(() -> new DiplomacyCountryScreen(DiplomacySourceViews.with(source, source.actions(), List.of()))); context.waitTicks(3);
        dev.hoi.client.ResearchScreenTest.gui2Screenshot(context, "hoi-country-empty-relations");
        var noFactionEntries = new ArrayList<>(diplomacy.stream().filter(e -> !e.name().equals("세력")).toList());
        noFactionEntries.add(new MenuView.Entry("세력", "세력 없음", "", -1, "politics/art/gfx_faction_member"));
        var noFaction = new CountryView(fixture.viewer(), fixture.hud(), fixture.target(), fixture.name(), fixture.shared(), fixture.countries(),
                noFactionEntries, fixture.focuses(), fixture.reports(), fixture.actions(), List.of());
        context.setScreen(() -> new DiplomacyCountryScreen(noFaction)); context.waitTicks(3);
        dev.hoi.client.ResearchScreenTest.gui2Screenshot(context, "hoi-country-no-faction");
        context.setScreen(() -> new DiplomacyCountryScreen(fixture)); context.waitTicks(3);
        context.getInput().resizeWindow(2560, 1440);
        context.runOnClient(c -> c.options.guiScale().set(2)); context.waitTicks(3);
        for (int index = 0; index < 2; index++) {
            int statIndex = index;
            var cursor = context.computeOnClient(c -> {
                var screen = (DiplomacyCountryScreen)c.gui.screen();
                int cell = Math.min(58, (screen.panelWidth() - 76) / 2);
                return new double[]{(screen.panelWidth() - 30 - cell * 2 + statIndex * cell + cell / 2.0) * c.getWindow().getGuiScale(),
                        (dev.hoi.client.ui.hud.HudMenuBar.height(screen.width) + 12) * c.getWindow().getGuiScale()};
            });
            context.getInput().setCursorPos(cursor[0], cursor[1]); context.waitTicks(3);
            context.takeScreenshot("hoi-diplomacy-stat-precision-" + index + "-gui2");
        }
        context.getInput().setCursorPos(1200, 1000);
        context.runOnClient(c -> {
            int pane = ((DiplomacyCountryScreen)c.gui.screen()).panelWidth(), top = dev.hoi.client.ui.hud.HudMenuBar.height(c.gui.screen().width);
            var header = new DiplomacyHeader(fixture, pane);
            int x = DiplomacyHeader.scaled(140, pane) + 2, y = DiplomacyHeader.spiritsTop(top, pane) + 8;
            var first = header.spiritAt(x, y, pane, top);
            if (first == null || !first.name().equals("중국공산당")) throw new AssertionError("Active spirit hover");
            int bottom = DiplomacyHeader.spiritsTop(top, pane) + Math.max(32, DiplomacyHeader.scaled(72, pane)) - 5;
            if (!header.spiritAt(pane - 22, y, pane, top).name().equals("개방경제"))
                throw new AssertionError("National spirits must use six columns");
            if (!header.scrollSpirits(x, y, -1, pane, top)
                    || !header.spiritAt(x, y, pane, top).name().equals("대중노선원칙"))
                throw new AssertionError("Vertical scrolling must advance to the next six spirits");
            if (!header.scrollSpirits(x, y, -20, pane, top)
                    || !header.spiritAt(pane - 22, bottom, pane, top).name().equals("무병장수"))
                throw new AssertionError("Vertical scroll must reach the final spirit row");
            header.scrollSpirits(x, y, 20, pane, top);
            if (!header.spiritAt(x, y, pane, top).equals(first)) throw new AssertionError("Spirit scroll must clamp at the first row");
            var bar = DiplomacyHeader.spiritBar(pane, top);
            if (!header.pressSpirits(bar.x(9), bar.y(60), pane, top) || !header.spiritAt(x, y, pane, top).name().equals("대중노선원칙"))
                throw new AssertionError("The lower arrow must advance one spirit row");
            if (header.releaseSpirits() || !header.pressSpirits(bar.x(9), bar.y(9), pane, top) || !header.spiritAt(x, y, pane, top).equals(first))
                throw new AssertionError("The upper arrow must return to the first row");
            if (!header.pressSpirits(bar.x(9), bar.y(52), pane, top) || !header.spiritAt(pane - 22, bottom, pane, top).name().equals("무병장수"))
                throw new AssertionError("The end of the track must show the last row");
            if (!header.dragSpirits(bar.y(0), pane, top) || !header.spiritAt(x, y, pane, top).equals(first) || !header.releaseSpirits() || header.dragSpirits(bar.y(60), pane, top))
                throw new AssertionError("The handle must follow the mouse until it is released");
            if (!c.gui.screen().mouseClicked(left(bar.x(9), bar.y(60)), false)) throw new AssertionError("Diplomacy must route spirit slider clicks");
            if (!c.gui.screen().mouseScrolled(x, y, 0, -20)) throw new AssertionError("Diplomacy must route vertical spirit scrolling");
        });
        context.waitTicks(3);
        context.takeScreenshot("hoi-country-spirits-scrolled-gui2");
        context.getInput().resizeWindow(1600, 1000); context.waitTicks(3);
        context.runOnClient(c -> {
            var screen=(DiplomacyCountryScreen)c.gui.screen();
            int pane=screen.panelWidth(),top=dev.hoi.client.ui.hud.HudMenuBar.height(screen.width);
            int y=DiplomacyHeader.body(top,pane)+DiplomacyHeader.scaled(21,pane);
            if(screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(15,y,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0)),false))
                throw new AssertionError("Diplomacy relation background must not be clickable");
            if(screen.children().stream().anyMatch(w->w instanceof net.minecraft.client.gui.components.Button b&&b.getMessage().getString().startsWith("세력 ·")))
                throw new AssertionError("Diplomacy relation row must not have hover/click widgets");
            int flagLeft=9+DiplomacyHeader.scaled(40,pane),flagWidth=DiplomacyHeader.scaled(47,pane),flagRight=9+DiplomacyHeader.scaled(200,pane);
            var selected=screen.flagAt(flagLeft+1,y);
            if(selected==null||!selected.tag().equals("PRK"))throw new AssertionError("Visible diplomacy flag target");
            int second=dev.hoi.client.ui.country.CountryFlagStack.left(1,6,flagLeft,flagRight-flagLeft,flagWidth);
            if(!screen.flagAt(second-1,y).tag().equals("PRK")||!screen.flagAt(second,y).tag().equals("LAO")||!screen.flagAt(flagRight-1,y).tag().equals("VIN")||screen.flagAt(flagRight,y)!=null)
                throw new AssertionError("Relation flags must overlap in source order and give only exposed regions their hit targets");
            String previous=screen.token();
            if(!screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(flagLeft+1,y,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0)),false)
                    ||screen.view()!=null||screen.token().equals(previous))throw new AssertionError("Flag click must open a fresh country request");
            screen.update(CountryPayloads.Response.of(screen.token(),fixture));
            if(screen.view()!=null)throw new AssertionError("Clicked flag must not accept another country's response");
            var response=new CountryView(fixture.viewer(),fixture.hud(),"PRK","조선민주주의인민공화국",false,fixture.countries(),
                    fixture.diplomacy(),fixture.focuses(),fixture.reports(),null,fixture.relations());
            screen.update(CountryPayloads.Response.of(screen.token(),response));
            if(screen.view()==null||!screen.view().target().equals("PRK"))throw new AssertionError("Clicked country's diplomacy did not open");
            c.gui.setScreen(new DiplomacyCountryScreen(fixture));
        });
        click(context,"첩보 장부");
        for (var d : AgencyIntelDomain.values()) { click(context,d.label+" 정보"); context.waitTicks(2); context.takeScreenshot("hoi-intel-"+d.name().toLowerCase(Locale.ROOT)); }
        context.getInput().resizeWindow(854,480);context.waitTicks(3);context.takeScreenshot("hoi-intel-compact");
        context.runOnClient(client -> {
            var screen=(DiplomacyCountryScreen)client.gui.screen();
            for(var child:screen.children()) if(child instanceof Button b && (b.getX()<0||b.getY()<0||b.getRight()>screen.width||b.getBottom()>screen.height)) throw new AssertionError("Foreign UI overflow");
            String old=screen.token();screen.select("KOR");
            screen.update(CountryPayloads.Response.of(old,fixture));
            if(screen.view()!=null)throw new AssertionError("Late foreign response leaked after target change");
            screen.update(new CountryPayloads.Response(screen.token(),""));
            if(client.gui.screen()!=null)throw new AssertionError("Revoked foreign UI must close");
        });
        DiplomacyJustificationTest.run(context);
        context.getInput().resizeWindow(1600,1000);context.waitTicks(3);
    }
    private static void click(ClientGameTestContext context,String label) {
        context.runOnClient(client -> ((Button)client.gui.screen().children().stream().filter(c -> c instanceof Button b && b.getMessage().getString().equals(label)).findFirst().orElseThrow()).onPress(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN,0,0)));
    }
    private static net.minecraft.client.input.MouseButtonEvent left(double x, double y) {
        return new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0));
    }
}
