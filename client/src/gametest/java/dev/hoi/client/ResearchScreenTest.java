package dev.hoi.client;

import dev.hoi.client.audio.AudioChecks;
import dev.hoi.client.map.scene.SceneSurfaceRenderChecks;
import dev.hoi.client.screen.research.ResearchArtChecks;
import dev.hoi.client.screen.research.ResearchDetails;
import dev.hoi.client.screen.research.ResearchLayout;
import dev.hoi.client.screen.research.ResearchPresentation;
import dev.hoi.client.screen.research.ResearchScreen;
import dev.hoi.client.screen.research.ResearchSlotButton;
import dev.hoi.client.screen.research.ResearchTabButton;
import dev.hoi.client.screen.research.ResearchTextChecks;
import dev.hoi.client.screen.research.ResearchTreeLabels;
import dev.hoi.client.screen.research.ResearchTreeLines;
import dev.hoi.client.screen.research.ResearchSourceLayout;
import dev.hoi.client.screen.dialog.DialogCompletionChecks;
import dev.hoi.client.screen.industry.IndustryConstructionTest;
import dev.hoi.client.screen.diplomacy.DiplomacyCountryScreenChecks;
import dev.hoi.client.screen.dialog.DialogScreenChecks;
import dev.hoi.client.screen.ScreenMenu;
import dev.hoi.client.screen.industry.IndustryScreen;
import dev.hoi.client.screen.industry.IndustryScreenChecks;
import dev.hoi.client.screen.industry.IndustryRegimentChecks;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.UiMenuButton;
import dev.hoi.client.ui.UiPanelLayout;
import dev.hoi.protocol.country.*;
import dev.hoi.protocol.hud.*;
import dev.hoi.protocol.menu.*;
import dev.hoi.protocol.research.*;
import net.minecraft.network.chat.Component;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

public final class ResearchScreenTest implements FabricClientGameTest {
    public static void gui2Screenshot(ClientGameTestContext context, String name) {
        context.getInput().resizeWindow(2560, 1440);
        context.runOnClient(client -> client.options.guiScale().set(2)); context.waitTicks(3);
        context.takeScreenshot(name + "-gui2");
        context.runOnClient(client -> client.options.guiScale().set(2));
        context.getInput().resizeWindow(1600, 1000); context.waitTicks(3);
    }
    private static final KeyEvent ENTER = new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0);
    private static final KeyEvent ESCAPE = new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE, 0, 0);
    @Override public void runTest(ClientGameTestContext context) {
        dev.hoi.client.ui.UiNativeFontChecks.watch(context);
        try { suites(context); } finally { dev.hoi.client.ui.UiNativeFontChecks.finish(context); }
        dev.hoi.client.ui.UiNativeFontChecks.check();
    }
    private static void suites(ClientGameTestContext context) {
        context.runOnClient(client -> { dev.hoi.client.ui.UiText.holdMarquee(true); dev.hoi.client.ui.UiPanelSlideTest.settle(); dev.hoi.client.ui.UiGlow.hold(0); });
        dev.hoi.client.ui.hud.HudFrameChecks.server(true);
        context.runOnClient(client -> {
            var dispatcher = new com.mojang.brigadier.CommandDispatcher<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource>();
            HoiClient.registerCommands(dispatcher);
            check(dispatcher.getRoot().getChild("hoi") == null, "Never shadow the server /hoi command");
            check(dispatcher.getRoot().getChild("hoi-research") == null, "Removed research shortcut stays absent");
            check(dispatcher.getRoot().getChild("준비") == null && dispatcher.getRoot().getChild("시작") == null, "Lobby commands belong to the server");
            ResearchPayloads.registerPayloadTypes(); ResearchPayloads.registerPayloadTypes();
        });
        if(System.getProperty("hoi.testSuite","all").equals("authoritative-fields")) {
            loadPack(context);
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.ScreenAuthoritativeFieldsTest.run(context,fixtureMenu());}
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("network-campaign")) {
            dev.hoi.client.screen.ScreenNetworkCampaignTest.run(context);
            return;
        }
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.getGlobalReceivers().contains(dev.hoi.protocol.map.MapModePayloads.Select.TYPE.id()))
                ClientCampaignHud.accept(HudPayloads.State.of("KOR", dev.hoi.client.screen.diplomacy.DiplomacySourceViews.hud()));
        });
        loadPack(context);
        if(Set.of("all","map-models").contains(System.getProperty("hoi.testSuite","all"))){
            try(var world=context.worldBuilder().create()){dev.hoi.client.map.scene.SceneMapModelTest.run(context,world.getServer()::runCommand);}
            if(System.getProperty("hoi.testSuite","all").equals("map-models"))return;
        }
        if(Set.of("all","v34").contains(System.getProperty("hoi.testSuite","all"))&&System.getenv("HOI_V34_PREVIEW")!=null){
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.ScreenServerChangesTest.run(context,fixtureMenu());}
            if(System.getProperty("hoi.testSuite","all").equals("v34"))return;
        }
        if(Set.of("all","d2b").contains(System.getProperty("hoi.testSuite","all"))) {
            try(var world=context.worldBuilder().create()) {
                dev.hoi.client.screen.research.ResearchInteractionTest.run(context,fixtureResearch());
                dev.hoi.client.screen.decision.DecisionMarqueeTest.run(context,fixtureMenu().hud());
                dev.hoi.client.ui.hud.HudTooltipLayerTest.run(context,fixtureMenu());
                dev.hoi.client.screen.focus.FocusHoverTest.run(context);
            }
            if(System.getProperty("hoi.testSuite","all").equals("d2b"))return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("air-scales")) {
            try (var world = context.worldBuilder().create()) {
                dev.hoi.client.map.commander.CommanderAirBasePanelsTest.run(context, fixtureMenu());
            }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("research-catalog")) {
            try (var world = context.worldBuilder().create()) {
                fullTfrCatalog(context);
                context.setScreen(() -> null);
            }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("hud-tooltips")) {
            try (var world = context.worldBuilder().create()) { hudHover(context, fixtureMenu()); }
            return;
        }
        if (Set.of("all", "hud-glow").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.ui.hud.HudMenuGlowTest.run(context, fixtureMenu()); }
            if (System.getProperty("hoi.testSuite", "all").equals("hud-glow")) return;
        }
        if (Set.of("all", "hud-menu-tooltips").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.ui.hud.HudMenuTooltipTest.run(context, fixtureMenu()); }
            if (System.getProperty("hoi.testSuite", "all").equals("hud-menu-tooltips")) return;
        }
        if (Set.of("all", "hud-alerts").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) { world.getConnection().waitForChunksRender(); dev.hoi.client.ui.hud.HudAlertBarTest.run(context, fixtureMenu(), fixtureResearch()); }
            if (System.getProperty("hoi.testSuite", "all").equals("hud-alerts")) return;
        }
        if (Set.of("all", "hud-tablist").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.ui.hud.HudWarRibbonRenderTest.run(context); }
            if (System.getProperty("hoi.testSuite", "all").equals("hud-tablist")) return;
        }
        if (Set.of("all", "hud-continuity").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.map.commander.CommanderHudContinuityTest.run(context, fixtureMenu()); }
            if (System.getProperty("hoi.testSuite", "all").equals("hud-continuity")) return;
        }
        if (Set.of("all", "loading").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.loading.LoadingScreenTest.maps(context, fixtureMenu()); }
            dev.hoi.client.loading.LoadingScreenTest.join(context, fixtureMenu().hud());
            if (System.getProperty("hoi.testSuite", "all").equals("loading")) return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("loading-time")) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.loading.LoadingTimeTest.run(context, fixtureMenu().hud()); }
            return;
        }
        if (Set.of("all", "window-behind").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.ui.hud.HudBehindScreenTest.run(context, fixtureMenu()); }
            if (System.getProperty("hoi.testSuite", "all").equals("window-behind")) return;
        }
        if (Set.of("all", "panel-slide").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.ui.UiPanelSlideTest.run(context); }
            if (System.getProperty("hoi.testSuite", "all").equals("panel-slide")) return;
        }
        if (Set.of("all", "window-slide").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.ui.UiWindowSlideScreenTest.run(context); }
            if (System.getProperty("hoi.testSuite", "all").equals("window-slide")) return;
        }
        if (Set.of("all", "sprite-motion").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.ui.UiSpriteMotionScreenTest.run(context); }
            if (System.getProperty("hoi.testSuite", "all").equals("sprite-motion")) return;
        }
        if (Set.of("all", "window-fade").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.ui.UiWindowFadeScreenTest.run(context); }
            if (System.getProperty("hoi.testSuite", "all").equals("window-fade")) return;
        }
        if (Set.of("all", "country-select").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.lobby.LobbyScreenTest.run(context); }
            if (System.getProperty("hoi.testSuite", "all").equals("country-select")) return;
        }
        if (Set.of("all", "session").contains(System.getProperty("hoi.testSuite", "all"))) {
            ClientSessionResetTest.run(context, fixtureMenu().hud());
            if (System.getProperty("hoi.testSuite", "all").equals("session")) return;
        }
        if (Set.of("all", "hud-time").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.ui.hud.HudTimeControlsTest.run(context, fixtureMenu()); }
            if (System.getProperty("hoi.testSuite", "all").equals("hud-time")) return;
        }
        if (Set.of("all", "overview").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.commander.CommanderOverviewTest.run(context, fixtureMenu()); }
            if (System.getProperty("hoi.testSuite", "all").equals("overview")) return;
        }
        if(Set.of("all","naval-invasion-map").contains(System.getProperty("hoi.testSuite","all"))){
            try(var world=context.worldBuilder().create()){dev.hoi.client.map.naval.NavalInvasionOrdersTest.run(context,fixtureMenu(),world.getServer()::runCommand);dev.hoi.client.map.naval.NavalInvasionSourceTest.run(context,fixtureMenu(),world.getServer()::runCommand);}
            if(System.getProperty("hoi.testSuite","all").equals("naval-invasion-map"))return;
        }
        if(Set.of("all","paradrop-map").contains(System.getProperty("hoi.testSuite","all"))){
            try(var world=context.worldBuilder().create()){dev.hoi.client.map.air.AirParadropOverlayTest.run(context,fixtureMenu(),world.getServer()::runCommand);dev.hoi.client.map.air.AirParadropSourceTest.run(context,fixtureMenu(),world.getServer()::runCommand);}
            if(System.getProperty("hoi.testSuite","all").equals("paradrop-map"))return;
        }
        if(Set.of("all","plan-map").contains(System.getProperty("hoi.testSuite","all"))){
            try(var world=context.worldBuilder().create()){dev.hoi.client.map.commander.CommanderPlanRenderTest.run(context,fixtureMenu(),world.getServer());}
            if(System.getProperty("hoi.testSuite","all").equals("plan-map"))return;
        }
        if (Set.of("all", "campaign-source").contains(System.getProperty("hoi.testSuite", "all")) && System.getenv("HOI_CAMPAIGN_PREVIEW") != null) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.ScreenCampaignSourceTest.run(context); }
            if (System.getProperty("hoi.testSuite", "all").equals("campaign-source")) return;
        }
        if (Set.of("all", "ui-headers").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.ui.UiNativeFontTest.run(context); dev.hoi.client.ui.UiMenuHeadingTest.run(context, fixtureMenu()); }
            if (System.getProperty("hoi.testSuite", "all").equals("ui-headers")) return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("mio-availability")) {
            try(var world=context.worldBuilder().create()) { dev.hoi.client.screen.industry.IndustryMioAvailabilityTest.run(context); }
            return;
        }
        if(Set.of("all","design-team-candidates").contains(System.getProperty("hoi.testSuite","all"))) {
            try(var world=context.worldBuilder().create()) {
                dev.hoi.client.screen.agency.AgencyDesignTeamCandidatesTest.run(context);
                dev.hoi.client.screen.research.ResearchSlotTooltipTest.runSource(context);
            }
            if(System.getProperty("hoi.testSuite","all").equals("design-team-candidates"))return;
        }
        if(Set.of("all","variant-window").contains(System.getProperty("hoi.testSuite","all"))) {
            try(var world=context.worldBuilder().create()) { dev.hoi.client.screen.industry.IndustryVariantWindowTest.run(context); }
            if(System.getProperty("hoi.testSuite","all").equals("variant-window"))return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("selection-review")) {
            try(var world=context.worldBuilder().create()){dev.hoi.client.map.commander.CommanderSelectionTest.run(context,fixtureMenu());dev.hoi.client.map.commander.CommanderHudTest.runArmyGroups(context,fixtureMenu());}
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("presentation-review")) {
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.industry.IndustryQueueDragTest.run(context,fixtureMenu().hud());dev.hoi.client.map.commander.CommanderPresentationTest.run(context,fixtureMenu());dev.hoi.client.map.commander.CommanderSelectionTest.run(context,fixtureMenu());dev.hoi.client.screen.map.MapSeaAccessTest.run(context);}
            return;
        }
        if(Set.of("all","commander-presentation").contains(System.getProperty("hoi.testSuite","all"))) {
            try(var world=context.worldBuilder().create()){dev.hoi.client.map.commander.CommanderPresentationTest.run(context,fixtureMenu());dev.hoi.client.map.commander.CommanderSelectionTest.run(context,fixtureMenu());}
            if(System.getProperty("hoi.testSuite","all").equals("commander-presentation"))return;
        }
        if(Set.of("all","sea-access").contains(System.getProperty("hoi.testSuite","all"))) {
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.map.MapSeaAccessTest.run(context);}
            if(System.getProperty("hoi.testSuite","all").equals("sea-access"))return;
        }
        if(Set.of("all","trade").contains(System.getProperty("hoi.testSuite","all"))) {
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.industry.IndustryTradeTest.run(context);}
            if(System.getProperty("hoi.testSuite","all").equals("trade"))return;
        }
        if(Set.of("all","logistics").contains(System.getProperty("hoi.testSuite","all"))) {
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.industry.IndustryLogisticsTest.run(context);}
            if(System.getProperty("hoi.testSuite","all").equals("logistics"))return;
        }
        if(Set.of("all","queue-drag").contains(System.getProperty("hoi.testSuite","all"))) {
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.industry.IndustryQueueDragTest.run(context,fixtureMenu().hud());}
            if(System.getProperty("hoi.testSuite","all").equals("queue-drag"))return;
        }
        if(Set.of("all","production-scrollbars").contains(System.getProperty("hoi.testSuite","all"))) {
            try(var world=context.worldBuilder().create()){
                dev.hoi.client.screen.industry.IndustryProductionScrollTest.run(context);
                dev.hoi.client.screen.industry.IndustryConstructionScrollTest.run(context,fixtureMenu().hud());
            }
            if(System.getProperty("hoi.testSuite","all").equals("production-scrollbars"))return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("tooltip-layout")){
            try(var world=context.worldBuilder().create()){
                dev.hoi.client.ui.tooltip.TooltipSpacingTest.geometry(context);
                dev.hoi.client.screen.ScreenTooltipSpacingTest.run(context);
                dev.hoi.client.screen.army.ArmyDivisionDialogsTest.run(context,fixtureMenu());
            }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("research-slots")) {
            try (var world = context.worldBuilder().create()) {
                context.getInput().resizeWindow(854, 480); context.waitTicks(3);
                for (int count : List.of(5, 6)) {
                    var view = fixtureResearch();
                    var slots = java.util.stream.IntStream.range(0, count).mapToObj(i -> new ResearchView.Slot(i, "", 0)).toList();
                    var compact = new ResearchView(view.session(), view.revision(), view.country(), view.countryName(), view.day(), view.date(), view.speed(), slots, view.technologies(), view.message());
                    context.setScreen(() -> new ResearchScreen(compact, request -> {})); context.waitTicks(2);
                    context.runOnClient(client -> checkCompactSlots(client.gui.screen(), count));
                    context.takeScreenshot("hoi-compact-research-slots-" + count);
                }
                dev.hoi.client.screen.research.ResearchSlotTooltipTest.run(context, fixtureResearch());
            }
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("source-layout")){
            try(var world=context.worldBuilder().create()){
                dev.hoi.client.screen.industry.IndustryOrganizationAssignmentTest.run(context);
                dev.hoi.client.screen.commander.CommanderOfficerContractTest.run(context);
                dev.hoi.client.screen.industry.IndustryDivisionDesignerTest.run(context);
            }
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("portrait-research")){
            try(var world=context.worldBuilder().create()){
                dev.hoi.client.map.commander.CommanderLeaderControlsTest.run(context,fixtureMenu());
                dev.hoi.client.map.commander.CommanderPresentationTest.run(context,fixtureMenu());
                dev.hoi.client.screen.research.ResearchSectionsTest.run(context);
            }
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("screen-polish")){
            try(var world=context.worldBuilder().create()){
                dev.hoi.client.screen.industry.IndustryDivisionDesignerTest.run(context);
                dev.hoi.client.screen.industry.IndustryProductionOfferTest.run(context);
                dev.hoi.client.screen.research.ResearchSectionsTest.run(context);
            }
            return;
        }
        if(Set.of("all","division-designer").contains(System.getProperty("hoi.testSuite","all"))){
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.industry.IndustryDivisionDesignerTest.run(context);}
            if(System.getProperty("hoi.testSuite","all").equals("division-designer"))return;
        }
        if(Set.of("all","mio-types","mio-long-type").contains(System.getProperty("hoi.testSuite","all"))){
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.industry.IndustryOrganizationTest.types(context);}
            if(!System.getProperty("hoi.testSuite","all").equals("all"))return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("source-scrollbars")){
            try(var world=context.worldBuilder().create()){
                dev.hoi.client.screen.commander.CommanderOfficerContractTest.run(context);
                dev.hoi.client.screen.commander.CommanderRosterTest.run(context);
                dev.hoi.client.screen.industry.IndustryOrganizationAssignmentTest.run(context);
                dev.hoi.client.screen.industry.IndustryOrganizationTest.run(context);
                dev.hoi.client.screen.army.ArmyDivisionDialogsTest.run(context,fixtureMenu());
                dev.hoi.client.screen.commander.CommanderOfficerComparisonTest.run(context);
                dev.hoi.client.screen.commander.CommanderPreferredTacticsTest.run(context);
            }
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("officer-comparison")){try(var world=context.worldBuilder().create()){dev.hoi.client.screen.commander.CommanderOfficerComparisonTest.run(context);dev.hoi.client.screen.commander.CommanderPreferredTacticsTest.run(context);}return;}
        if(System.getProperty("hoi.testSuite","all").equals("final-review")){
            try(var world=context.worldBuilder().create()){
                dev.hoi.client.screen.industry.IndustryOrganizationAssignmentTest.run(context);
                dev.hoi.client.screen.industry.IndustryOrganizationTest.run(context);
                dev.hoi.client.map.commander.CommanderArmyTooltipTest.run(context,fixtureMenu());
                dev.hoi.client.screen.army.ArmyDivisionDialogsTest.run(context,fixtureMenu());
            }
            return;
        }
        if(Set.of("all","final-contract").contains(System.getProperty("hoi.testSuite","all"))){
            try(var world=context.worldBuilder().create()){
                dev.hoi.client.screen.research.ResearchSectionsTest.run(context);
                dev.hoi.client.screen.occupation.OccupationTerritoryReturnTest.run(context);
                dev.hoi.client.screen.commander.CommanderOfficerContractTest.run(context);
            }
            if(System.getProperty("hoi.testSuite","all").equals("final-contract"))return;
        }
        if(Set.of("all","production-offer").contains(System.getProperty("hoi.testSuite","all"))){
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.industry.IndustryProductionOfferTest.run(context);}
            if(System.getProperty("hoi.testSuite","all").equals("production-offer"))return;
        }
        if(Set.of("all","text-cells").contains(System.getProperty("hoi.testSuite","all"))){
            try(var world=context.worldBuilder().create()){
                var failures=new java.util.ArrayList<>(dev.hoi.client.screen.industry.IndustryProductionCellsTest.run(context));
                failures.addAll(dev.hoi.client.map.commander.CommanderMissionNumbersTest.run(context));
                if(!failures.isEmpty())throw new AssertionError(failures.size()+" texts are out of place:\n"+String.join("\n",failures));
            }
            if(System.getProperty("hoi.testSuite","all").equals("text-cells"))return;
        }
        if(Set.of("all","organization-assignment").contains(System.getProperty("hoi.testSuite","all"))){
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.industry.IndustryOrganizationAssignmentTest.run(context);}
            if(System.getProperty("hoi.testSuite","all").equals("organization-assignment"))return;
        }
        if(Set.of("all","organizations").contains(System.getProperty("hoi.testSuite","all"))){
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.industry.IndustryOrganizationTest.run(context);}
            if(System.getProperty("hoi.testSuite","all").equals("organizations"))return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("sea-transfer")){
            try(var world=context.worldBuilder().create()){
                dev.hoi.client.map.commander.CommanderMissionOverlayRenderTest.run(context,world.getServer()::runCommand);
                dev.hoi.client.map.scene.SceneTransportModelTest.run(context,world.getServer()::runCommand);
                dev.hoi.client.map.commander.CommanderSeaTransferTest.run(context,world.getServer()::runCommand);
            }
            return;
        }
        if(Set.of("all","advisor-politics").contains(System.getProperty("hoi.testSuite","all"))){
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.politics.PoliticsAdvisorTest.run(context);}
            if(System.getProperty("hoi.testSuite","all").equals("advisor-politics"))return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("fullscreen-ui")) {
            context.runOnClient(client -> client.options.guiScale().set(2));
            try (var world = context.worldBuilder().create()) {
                dev.hoi.client.screen.doctrine.DoctrineScreenSourceTest.runFullscreenHeader(context);
                dev.hoi.client.screen.focus.FocusScreenChecks.run(context);
                dev.hoi.client.screen.research.ResearchBackgroundTest.run(context);
                dev.hoi.client.screen.research.ResearchSectionsTest.run(context);
            }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("research-background")) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.research.ResearchBackgroundTest.run(context); }
            return;
        }
        if (Set.of("all", "asset-preparation").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) {
                if (System.getProperty("hoi.testSuite", "all").equals("asset-preparation")) dev.hoi.client.ui.country.CountryDisplaysRenderTest.run(context, fixtureMenu());
                dev.hoi.client.screen.research.ResearchBackgroundTest.run(context);
                dev.hoi.client.map.scene.SceneTransportModelTest.run(context, world.getServer()::runCommand);
                if(System.getProperty("hoi.testSuite","all").equals("all"))dev.hoi.client.map.scene.SceneNuclearBlastTest.run(context,world.getServer()::runCommand);
                if(System.getProperty("hoi.testSuite","all").equals("all"))dev.hoi.client.map.commander.CommanderSeaTransferTest.run(context,world.getServer()::runCommand);
            }
            if (System.getProperty("hoi.testSuite", "all").equals("asset-preparation")) return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("country-assets")){
            try(var world=context.worldBuilder().create()){dev.hoi.client.ui.country.CountryDisplaysRenderTest.run(context,fixtureMenu());}
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("focus-detail")) {
            context.runOnClient(client -> client.options.guiScale().set(2));
            try (var world = context.worldBuilder().create()) {
                dev.hoi.client.screen.focus.FocusScreenChecks.run(context);
            }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("focus-hover")) {
            try (var world = context.worldBuilder().create()) {
                dev.hoi.client.screen.focus.FocusHoverTest.run(context);
                DialogCompletionChecks.focusSymbol(context);
            }
            return;
        }
        if (Set.of("all", "story-signals").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) {
                dev.hoi.client.ui.country.CountryDisplaysRenderTest.run(context, fixtureMenu());
                dev.hoi.client.audio.AudioStorySignalsTest.run(context);
            }
            if (System.getProperty("hoi.testSuite", "all").equals("story-signals")) return;
        }
        if (Set.of("all", "event-tooltips").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.dialog.DialogEventTooltipTest.run(context); }
            if (System.getProperty("hoi.testSuite", "all").equals("event-tooltips")) return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("event-frames")) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.dialog.DialogEventFrameTest.run(context); }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("all")) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.dialog.DialogEventFrameTest.run(context); }
        }
        if (System.getProperty("hoi.testSuite", "all").equals("scoreboard")) {
            try (var world = context.worldBuilder().create()) { ClientScoreboardChecks.run(context); }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("leader-event")) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.dialog.DialogLeaderEventTest.run(context); }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("leader-event-regression")) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.dialog.DialogLeaderEventTest.regression(context); }
            return;
        }
        if(Set.of("all","tooltip-width").contains(System.getProperty("hoi.testSuite","all"))){
            try(var world=context.worldBuilder().create()){dev.hoi.client.ui.tooltip.TooltipWidthTest.run(context);}
            if(System.getProperty("hoi.testSuite","all").equals("tooltip-width"))return;
        }
        if(Set.of("all","tooltip-spacing","review-tooltips").contains(System.getProperty("hoi.testSuite","all"))){
            try(var world=context.worldBuilder().create()){dev.hoi.client.ui.tooltip.TooltipSpacingTest.geometry(context);dev.hoi.client.map.commander.CommanderTooltipSpacingTest.run(context,fixtureMenu());dev.hoi.client.screen.ScreenTooltipSpacingTest.run(context);}
            if(System.getProperty("hoi.testSuite","all").equals("tooltip-spacing"))return;
        }
        if(Set.of("all","trait-experience","review-tooltips").contains(System.getProperty("hoi.testSuite","all"))){
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.ScreenTooltipSpacingTest.experience(context);}
            if(!System.getProperty("hoi.testSuite","all").equals("all"))return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("commander-roster")){
            try(var world=context.worldBuilder().create()){dev.hoi.client.ui.tooltip.TooltipCursorTest.run(context);dev.hoi.client.screen.commander.CommanderRosterTest.run(context);dev.hoi.client.screen.diplomacy.DiplomacyActionsTest.run(context);}
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("commander-traits")){
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.commander.CommanderTraitTreeTest.run(context);dev.hoi.client.map.commander.CommanderHudTest.runTraitOverlay(context,fixtureMenu());}
            return;
        }
        if(Set.of("all","cursor-tooltips").contains(System.getProperty("hoi.testSuite","all"))){
            try(var world=context.worldBuilder().create()){dev.hoi.client.ui.tooltip.TooltipCursorTest.run(context);dev.hoi.client.ui.tooltip.TooltipDelayTest.run(context);dev.hoi.client.map.commander.CommanderCursorTooltipTest.run(context,fixtureMenu());dev.hoi.client.screen.commander.CommanderTraitTreeTest.run(context);}
            if(System.getProperty("hoi.testSuite","all").equals("cursor-tooltips"))return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("diplomacy-actions")){
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.diplomacy.DiplomacyActionsTest.run(context);dev.hoi.client.screen.diplomacy.DiplomacyCountryListTest.run(context);}
            return;
        }
        if(Set.of("all","army-tooltips").contains(System.getProperty("hoi.testSuite","all"))){
            try(var world=context.worldBuilder().create()){dev.hoi.client.map.commander.CommanderArmyTooltipTest.run(context,fixtureMenu());dev.hoi.client.screen.army.ArmyDivisionDialogsTest.run(context,fixtureMenu());}
            if(System.getProperty("hoi.testSuite","all").equals("army-tooltips"))return;
        }
        if(Set.of("all","commander-contract").contains(System.getProperty("hoi.testSuite","all"))){
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.commander.CommanderContractTest.run(context);dev.hoi.client.map.commander.CommanderLeaderControlsTest.runHeadquartersDeployment(context,fixtureMenu());}
            if(System.getProperty("hoi.testSuite","all").equals("commander-contract"))return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("all")){
            try(var world=context.worldBuilder().create()){dev.hoi.client.map.commander.CommanderLeaderControlsTest.run(context,fixtureMenu());}
        }
        if(Set.of("all","officer-buttons").contains(System.getProperty("hoi.testSuite","all"))){
            try(var world=context.worldBuilder().create()){
                dev.hoi.client.screen.ScreenOfficerButtonsTest.run(context);
                if(System.getProperty("hoi.testSuite","all").equals("officer-buttons")){
                    dev.hoi.client.screen.commander.CommanderRosterTest.run(context);dev.hoi.client.screen.commander.CommanderAdmiralSourceTest.run(context);
                    dev.hoi.client.screen.commander.CommanderOfficerContractTest.run(context);dev.hoi.client.screen.commander.CommanderContractTest.run(context);
                    dev.hoi.client.screen.ScreenOfficerSourceTest.run(context);dev.hoi.client.screen.ScreenOfficerSpiritTest.run(context);return;
                }
            }
        }
        if(System.getProperty("hoi.testSuite","all").equals("commander-layout")){
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.commander.CommanderRosterTest.run(context);dev.hoi.client.screen.commander.CommanderTraitTreeTest.run(context);dev.hoi.client.screen.commander.CommanderAdmiralSourceTest.run(context);dev.hoi.client.map.commander.CommanderLeaderControlsTest.run(context,fixtureMenu());dev.hoi.client.screen.diplomacy.DiplomacyActionsTest.run(context);dev.hoi.client.map.commander.CommanderHudTest.runTraitOverlay(context,fixtureMenu());}
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("commander-controls")){
            try(var world=context.worldBuilder().create()){dev.hoi.client.map.commander.CommanderHudTest.runArmyLayout(context,fixtureMenu());}
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("confirmations")){
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.commander.CommanderConfirmationTest.run(context);}
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("army-groups")){
            try(var world=context.worldBuilder().create()){dev.hoi.client.map.commander.CommanderHudTest.runArmyGroups(context,fixtureMenu());}
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("headquarters-layout")){
            try(var world=context.worldBuilder().create()){dev.hoi.client.map.commander.CommanderHudTest.runHeadquartersLayout(context,fixtureMenu());}
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("navy-layout")){
            try(var world=context.worldBuilder().create()){dev.hoi.client.map.commander.CommanderNavyLayoutTest.run(context,fixtureMenu());}
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("nuclear-blast")){
            try(var world=context.worldBuilder().create()){dev.hoi.client.map.scene.SceneNuclearBlastTest.run(context,world.getServer()::runCommand);}
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("combat-log")){
            try(var world=context.worldBuilder().create()){dev.hoi.client.map.commander.CommanderCombatLogTest.run(context,fixtureMenu());}
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("battle")){
            try(var world=context.worldBuilder().create()){dev.hoi.client.map.commander.CommanderBattleTest.run(context,fixtureMenu());}
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("air-region")){
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.map.MapAirDetailChecks.run(context);}
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("army-layout")){
            try(var world=context.worldBuilder().create()){dev.hoi.client.map.commander.CommanderPresentationTest.run(context,fixtureMenu());dev.hoi.client.screen.commander.CommanderRosterTest.run(context);dev.hoi.client.map.commander.CommanderHudTest.runArmyLayout(context,fixtureMenu());}
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("army-abilities")){
            try(var world=context.worldBuilder().create()){dev.hoi.client.map.commander.CommanderAbilityCellsTest.run(context,fixtureMenu());}
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("map-orders")){
            try(var world=context.worldBuilder().create()){dev.hoi.client.map.commander.CommanderRightClickTest.run(context,world.getServer()::runCommand);dev.hoi.client.map.commander.CommanderOrderContextTest.run(context,fixtureMenu(),world.getServer()::runCommand);}
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("air-range")){
            try(var world=context.worldBuilder().create()){dev.hoi.client.map.commander.CommanderAirRangeRenderTest.run(context,world.getServer()::runCommand);}
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("mission-overlays")){
            try(var world=context.worldBuilder().create()){
                var server=world.getServer();server.runCommand("gamerule minecraft:send_command_feedback false");server.runCommand("time set noon");server.runCommand("weather clear");server.runCommand("gamemode spectator @a");
                dev.hoi.client.map.commander.CommanderMissionOverlayRenderTest.run(context,server::runCommand);
            }
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("movement-controls")){
            try(var world=context.worldBuilder().create()){
                dev.hoi.client.map.commander.CommanderHudTest.run(context,fixtureMenu());
                var server=world.getServer();server.runCommand("gamerule minecraft:send_command_feedback false");server.runCommand("time set noon");server.runCommand("weather clear");server.runCommand("gamemode spectator @a");
                dev.hoi.client.map.commander.CommanderMissionOverlayRenderTest.run(context,server::runCommand);
            }
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("direct-movement")){
            try(var world=context.worldBuilder().create()){dev.hoi.client.map.commander.CommanderHudTest.runMovementInput(context,fixtureMenu(),world.getServer()::runCommand);}
            return;
        }
        if(System.getProperty("hoi.testSuite","all").equals("all")){
            try(var world=context.worldBuilder().create()){
                dev.hoi.client.map.commander.CommanderRightClickTest.run(context,world.getServer()::runCommand);
                dev.hoi.client.map.commander.CommanderOrderContextTest.run(context,fixtureMenu(),world.getServer()::runCommand);
                dev.hoi.client.map.commander.CommanderAirRangeRenderTest.run(context,world.getServer()::runCommand);
            }
        }
        if(Set.of("all","captivity").contains(System.getProperty("hoi.testSuite","all"))){
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.commander.CommanderCaptivityTest.run(context,fixtureMenu());}
            catch(java.io.IOException error){throw new RuntimeException(error);}
        }
        if(Set.of("all","headquarters","captivity").contains(System.getProperty("hoi.testSuite","all"))){
            try(var world=context.worldBuilder().create()){dev.hoi.client.screen.army.ArmyHeadquartersTest.run(context,fixtureMenu());}
            catch(java.io.IOException error){throw new RuntimeException(error);}
            if(Set.of("headquarters","captivity").contains(System.getProperty("hoi.testSuite","all")))return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("diplomacy-flags")) {
            context.runOnClient(client -> client.options.guiScale().set(2));
            try (var world = context.worldBuilder().create()) { DiplomacyCountryScreenChecks.run(context, fixtureMenu().hud()); }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("diplomacy-lease")) {
            try (var world = context.worldBuilder().create()) {
                dev.hoi.client.screen.diplomacy.DiplomacyActionsTest.run(context);
                dev.hoi.client.screen.diplomacy.DiplomacyLeaseTest.run(context); dev.hoi.client.screen.diplomacy.DiplomacyLeaseTest.runSource(context); dev.hoi.client.screen.diplomacy.DiplomacyLeaseRequestTest.run(context);
            }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("diplomacy-volunteers")) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.diplomacy.DiplomacyVolunteersTest.run(context); }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("diplomacy")) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.diplomacy.DiplomacyWorldTensionChecks.run(context); dev.hoi.client.screen.diplomacy.DiplomacyActionsTest.run(context); dev.hoi.client.screen.diplomacy.DiplomacyCountryListTest.run(context); dev.hoi.client.screen.diplomacy.DiplomacyLeaseTest.run(context); dev.hoi.client.screen.diplomacy.DiplomacyLeaseTest.runSource(context); dev.hoi.client.screen.diplomacy.DiplomacyLeaseRequestTest.run(context); dev.hoi.client.screen.diplomacy.DiplomacyVolunteersTest.run(context); dev.hoi.client.screen.peace.PeaceScreenTest.run(context); }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("peace")) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.peace.PeaceScreenTest.run(context); }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("decision-targets")) {
            try (var world = context.worldBuilder().create()) {
                dev.hoi.client.screen.decision.DecisionScreenTargetTest.run(context, fixtureMenu().hud());
            }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("decision-alignment")) {
            try (var world = context.worldBuilder().create()) {
                dev.hoi.client.screen.decision.DecisionRowAlignmentTest.run(context, fixtureMenu().hud());
                dev.hoi.client.screen.decision.DecisionPicturedCategoryTest.run(context, fixtureMenu().hud());
            }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("decision-windows")) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.decision.DecisionPanelWindowsTest.run(context, fixtureMenu().hud()); }
            return;
        }
        if (Set.of("all", "text-pictures").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.decision.DecisionTextPicturesTest.run(context, fixtureMenu().hud()); }
            if (System.getProperty("hoi.testSuite", "all").equals("text-pictures")) return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("decisions")) {
            try (var world = context.worldBuilder().create()) {
                dev.hoi.client.screen.decision.DecisionMarqueeTest.run(context, fixtureMenu().hud());
                dev.hoi.client.screen.decision.DecisionScreenChecks.run(context, fixtureMenu().hud());
            }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("disconnect")) {
            try (var world = context.worldBuilder().create()) {
                DialogScreenChecks.disconnectThread(context);
                dev.hoi.client.network.NetworkDisconnectTest.run(context, fixtureMenu());
            }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("missions")) {
            try (var world = context.worldBuilder().create()) {
                dev.hoi.client.map.commander.CommanderHudTest.run(context,fixtureMenu());
            }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("doctrine-notifications")) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.doctrine.DoctrineNotificationTest.run(context); }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("doctrine-icons")) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.doctrine.DoctrineScreenSourceTest.runIconReview(context); }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("doctrine")) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.doctrine.DoctrineScreenSourceTest.run(context); }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("tactics")) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.commander.CommanderPreferredTacticsTest.run(context); }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("officers")) {
            try (var world = context.worldBuilder().create()) {
                dev.hoi.client.screen.ScreenOfficerSourceTest.run(context);
                dev.hoi.client.screen.commander.CommanderPreferredTacticsTest.run(context);
                dev.hoi.client.screen.commander.CommanderSourceTest.run(context);
                dev.hoi.client.map.commander.CommanderHudTest.run(context,fixtureMenu());
            }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("country-names")) { dev.hoi.client.map.MapCountryNameVisibilityTest.run(context); dev.hoi.client.map.MapCountryNamePlacementTest.run(context); dev.hoi.client.map.MapRegionNameOutlineTest.run(context); return; }
        if (System.getProperty("hoi.testSuite", "all").equals("region-names")) { dev.hoi.client.map.MapRegionNameOutlineTest.run(context); return; }
        if (System.getProperty("hoi.testSuite", "all").equals("map-sky")) { dev.hoi.client.map.MapSkyTest.run(context,fixtureMenu()); dev.hoi.client.map.MapSunTest.run(context,fixtureMenu()); dev.hoi.client.map.scene.SceneNightTest.run(context,fixtureMenu()); return; }
        if (System.getProperty("hoi.testSuite", "all").equals("map-water")) { dev.hoi.client.map.MapWaterTest.run(context); dev.hoi.client.map.MapWaterTextureTest.run(context, fixtureMenu()); return; }
        if (System.getProperty("hoi.testSuite", "all").equals("map-blast")) { dev.hoi.client.map.MapBlastTest.run(context,fixtureMenu()); return; }
        if (System.getProperty("hoi.testSuite", "all").equals("map-fog")) { dev.hoi.client.map.MapFogTest.run(context,fixtureMenu()); return; }
        if (System.getProperty("hoi.testSuite", "all").equals("chunk-fade")) { dev.hoi.client.map.scene.SceneChunkFadeTest.run(context); return; }
        if (System.getProperty("hoi.testSuite", "all").equals("construction")) {
            try (var world = context.worldBuilder().create()) {
                world.getServer().runCommand("gamemode spectator @a");
                world.getServer().runCommand("tp @a 0.5 100 0.5");
                world.getServer().runCommand("time set day");
                context.waitTicks(5);
                IndustryConstructionTest.run(context,fixtureMenu().hud());
            }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("naval-production")) {
            try(var world=context.worldBuilder().create()) {
                world.getServer().runCommand("gamemode spectator @a");
                world.getServer().runCommand("tp @a 0.5 150 0.5");
                world.getServer().runCommand("time set day");
                context.waitTicks(5);
                dev.hoi.client.screen.industry.IndustryNavalDeploymentTest.run(context);
            }
            return;
        }
        if (Set.of("all", "raids").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.raid.RaidScreenTest.run(context); }
            if (System.getProperty("hoi.testSuite", "all").equals("raids")) return;
        }
        if (Set.of("all", "map-modes").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.map.MapModeHudTest.run(context, fixtureMenu()); }
            if (System.getProperty("hoi.testSuite", "all").equals("map-modes")) return;
        }
        if (Set.of("all", "map-stripes").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.map.scene.SceneStripeRenderTest.run(context, world); }
            if (System.getProperty("hoi.testSuite", "all").equals("map-stripes")) return;
        }
        if (Set.of("all", "map-radar").contains(System.getProperty("hoi.testSuite", "all"))) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.map.air.AirRadarHoverTest.run(context, world.getServer()::runCommand); }
            if (System.getProperty("hoi.testSuite", "all").equals("map-radar")) return;
        }
        if (Set.of("all", "supply-hub").contains(System.getProperty("hoi.testSuite", "all"))) {
            dev.hoi.client.map.supply.SupplyHubHoverTest.run(context);
            if (System.getProperty("hoi.testSuite", "all").equals("supply-hub")) return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("agency")) {
            try (var world = context.worldBuilder().create()) {
                agency(context);
                dev.hoi.client.screen.agency.AgencyScreenSourceTest.run(context);
                dev.hoi.client.screen.agency.AgencyCapitalMapTest.run(context);
                dev.hoi.client.screen.agency.AgencyOperationTest.run(context);
            }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("agency-operations")) {
            try (var world = context.worldBuilder().create()) {
                dev.hoi.client.screen.agency.AgencyOperationTest.run(context);
            }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("agency-map")) {
            try (var world = context.worldBuilder().create()) {
                dev.hoi.client.map.agency.AgencyPresentationTest.run(context, fixtureMenu(), world.getServer()::runCommand);
                dev.hoi.client.screen.research.ResearchSlotTooltipTest.run(context, fixtureResearch());
            }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("economic-captivity")) {
            try (var world = context.worldBuilder().create()) {
                dev.hoi.client.screen.decision.DecisionScreenSourceTest.run(context);
                dev.hoi.client.screen.commander.CommanderCaptivityTest.run(context, fixtureMenu());
            } catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").startsWith("politics-choice")) {
            try (var world = context.worldBuilder().create()) {
                dev.hoi.client.screen.politics.PoliticsChoiceTest.run(context);
            }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("original-texts")) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.ScreenOriginalTextsTest.run(context); }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("politics-parties")) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.politics.PoliticsPartyRowsTest.run(context); }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("politics")) {
            try (var world = context.worldBuilder().create()) { DiplomacyCountryScreenChecks.authoritativePoliticsTooltips(context); dev.hoi.client.screen.diplomacy.DiplomacyArtTest.politics(context); dev.hoi.client.screen.ScreenAlertGlowTest.run(context); dev.hoi.client.screen.ScreenOfficerSpiritTest.run(context); }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("power-balance")) {
            try (var world = context.worldBuilder().create()) { powerBalance(context, fixtureMenu()); }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("occupation")) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.occupation.OccupationScreenTest.run(context); dev.hoi.client.screen.ScreenPoliticsTooltipsTest.run(context,fixtureMenu()); dev.hoi.client.map.MapOccupationHudTest.run(context); }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("officer-review")) {
            try (var world = context.worldBuilder().create()) {
                dev.hoi.client.screen.ScreenOfficerSourceTest.run(context);
                dev.hoi.client.screen.commander.CommanderPreferredTacticsTest.run(context);
                dev.hoi.client.screen.doctrine.DoctrineScreenSourceTest.run(context);
                dev.hoi.client.map.commander.CommanderHudTest.run(context, fixtureMenu());
                dev.hoi.client.map.MapOccupationHudTest.run(context);
                dev.hoi.client.audio.AudioPlaylistGainTest.run(context);
            }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("audio")) {
            try (var world = context.worldBuilder().create()) {
                world.getServer().runCommand("gamemode spectator @a");
                dev.hoi.client.audio.AudioMusicRoutingChecks.run(context, world.getServer()::runCommand);
                dev.hoi.client.audio.AudioPlaylistGainTest.run(context);
                dev.hoi.client.screen.ScreenKoreanMusicTest.run(context);
            }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("industry")) {
            try (var world = context.worldBuilder().create()) {
                IndustryScreenChecks.run(context, fixtureMenu().hud());
                DialogCompletionChecks.run(context);
                IndustryRegimentChecks.run(context);
            }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("completion-design-team")) {
            context.waitFor(client -> client.gui.overlay() == null);
            dev.hoi.client.screen.dialog.DialogCompletionDesignTeamTest.run(context);
            context.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("designers")) {
            context.waitFor(client -> client.gui.overlay() == null);
            IndustryScreenChecks.designers(context);
            dev.hoi.client.screen.industry.IndustryDesignerButtonsTest.run(context);
            context.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("unit-hud")) {
            try (var world = context.worldBuilder().create()) {
                dev.hoi.client.map.commander.CommanderUnitHudChecks.run(context);
            }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("map-detail")) {
            try (var world = context.worldBuilder().create()) { dev.hoi.client.screen.map.MapDetailChecks.run(context); }
            return;
        }
        if (System.getProperty("hoi.testSuite", "all").equals("maps")) {
            SceneSurfaceRenderChecks.run(context);
            return;
        }
        boolean menus = System.getProperty("hoi.testSuite", "all").equals("menus");
        AudioChecks.run(context);
        if (!menus) {
            dev.hoi.client.map.MapCountryNameVisibilityTest.run(context);
            dev.hoi.client.map.MapCountryNamePlacementTest.run(context);
            dev.hoi.client.map.MapRegionNameOutlineTest.run(context);
            dev.hoi.client.map.scene.SceneChunkFadeTest.run(context);
            dev.hoi.client.map.MapSkyTest.run(context,fixtureMenu());
            dev.hoi.client.map.MapSunTest.run(context,fixtureMenu());
            dev.hoi.client.map.MapWaterTest.run(context);
            dev.hoi.client.map.MapBlastTest.run(context,fixtureMenu());
            dev.hoi.client.map.MapFogTest.run(context,fixtureMenu());
            dev.hoi.client.map.scene.SceneNightTest.run(context,fixtureMenu());
            SceneSurfaceRenderChecks.run(context);
        }
        context.getInput().resizeWindow(2560, 1440);
        context.runOnClient(client -> client.options.guiScale().set(2));
        try (var world = context.worldBuilder().adjustSettings(settings -> settings.setGameMode(
                net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode.CREATIVE)).create()) {
            context.setScreen(() -> null); context.waitTicks(3);
            ClientScoreboardChecks.run(context);
            var menu = fixtureMenu();
            if (!menus) {
                dev.hoi.client.audio.AudioMusicRoutingChecks.run(context, world.getServer()::runCommand);
                dev.hoi.client.audio.AudioPlaylistGainTest.run(context);
            }
            dev.hoi.client.audio.AudioUnitVoicesChecks.run(context);
            if (!menus) dev.hoi.client.map.commander.CommanderUnitHudChecks.run(context);
            context.runOnClient(client -> {
                var indicators = HudMenuBar.indicators(menu.hud());
                check(indicators == HudMenuBar.indicators(menu.hud()), "Unchanged HUD must reuse formatted indicators");
                HudMenuBar.clear();
                check(indicators != HudMenuBar.indicators(menu.hud()), "Resource reload must invalidate HUD presentation caches");
            });
            context.runOnClient(client -> ClientCampaignHud.accept(HudPayloads.State.of("KOR",menu.hud())));
            context.setScreen(() -> null); context.waitTicks(3); context.takeScreenshot("hoi-persistent-country-hud");
            context.runOnClient(client -> {
                var shiftF=new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_F,0,com.mojang.blaze3d.platform.InputConstants.MOD_SHIFT);
                check(!dev.hoi.client.input.InputMenuShortcut.handle(client,client.getWindow().handle(),com.mojang.blaze3d.platform.InputConstants.PRESS,shiftF), "Shift F is not a menu shortcut");
                check(client.gui.screen() == null, "Shift F does not open politics");
            });
            context.getInput().holdKey(o -> o.keySwapOffhand); context.waitTicks(3);
            context.runOnClient(client -> check(client.gui.screen() instanceof dev.hoi.client.screen.map.MapCursor, "F opens the map cursor"));
            context.waitTicks(8);
            context.runOnClient(client -> check(client.gui.screen() instanceof dev.hoi.client.screen.map.MapCursor, "Held F does not toggle repeatedly"));
            var hudPoint = context.computeOnClient(client -> {
                double scale=client.getWindow().getGuiScale();
                return new double[]{(dev.hoi.client.ui.hud.HudMenuBar.flagWidth(client.gui.screen().width)+72)*scale,7*scale};
            });
            context.getInput().setCursorPos(hudPoint[0],hudPoint[1]);context.waitTicks(4);
            context.takeScreenshot("hoi-map-cursor-stability-tooltip");
            context.getInput().releaseKey(o -> o.keySwapOffhand);
            context.getInput().holdKey(o -> o.keySwapOffhand); context.waitTicks(2);
            context.getInput().releaseKey(o -> o.keySwapOffhand);
            context.runOnClient(client -> check(client.gui.screen() == null, "F closes the map cursor"));
            context.setScreen(() -> new ScreenMenu(menu)); context.waitTicks(2);
            context.setScreen(() -> null); context.waitTicks(2);
            context.runOnClient(client -> {
                check(ClientCampaignHud.visible(), "Closing politics keeps the country HUD");
                ClientCampaignHud.accept(HudPayloads.State.HIDDEN);
                check(!ClientCampaignHud.visible(), "Stop/unassignment immediately hides the country HUD");
                ClientCampaignHud.accept(HudPayloads.State.of("KOR", menu.hud()));
            });
            ResearchArtChecks.run(context);
            ResearchTextChecks.run(context);
            convoyGauge(context,menu);
            fuelGauge(context,menu);
            hudHover(context,menu);
            world.getServer().runCommand("gamemode spectator @a");
            world.getServer().runCommand("tp @a 0.5 150 0.5");
            world.getServer().runCommand("time set day");
            context.waitTicks(3);
            if (!menus) {
                IndustryScreenChecks.run(context,menu.hud());
                DialogCompletionChecks.run(context);
                dev.hoi.client.screen.doctrine.DoctrineNotificationTest.run(context);
                dev.hoi.client.screen.industry.IndustryDesignerButtonsTest.run(context);
                IndustryConstructionTest.run(context,menu.hud());
                dev.hoi.client.screen.occupation.OccupationScreenTest.run(context); dev.hoi.client.screen.ScreenPoliticsTooltipsTest.run(context,fixtureMenu()); dev.hoi.client.screen.ScreenAlertGlowTest.run(context); dev.hoi.client.screen.ScreenOfficerSpiritTest.run(context); dev.hoi.client.map.MapOccupationHudTest.run(context);
                DiplomacyCountryScreenChecks.run(context,menu.hud());
                dev.hoi.client.screen.diplomacy.DiplomacyActionsTest.run(context); dev.hoi.client.screen.diplomacy.DiplomacyCountryListTest.run(context); dev.hoi.client.screen.diplomacy.DiplomacyLeaseTest.run(context); dev.hoi.client.screen.diplomacy.DiplomacyLeaseTest.runSource(context); dev.hoi.client.screen.diplomacy.DiplomacyLeaseRequestTest.run(context); dev.hoi.client.screen.diplomacy.DiplomacyVolunteersTest.run(context);
                dev.hoi.client.screen.peace.PeaceScreenTest.run(context);
                dev.hoi.client.screen.ScreenAuthoritativeFieldsTest.run(context,menu);
                dev.hoi.client.screen.decision.DecisionScreenChecks.run(context,menu.hud());
                dev.hoi.client.screen.focus.FocusScreenChecks.run(context);
                dev.hoi.client.screen.diplomacy.DiplomacyWorldTensionChecks.run(context);
            }
            DialogScreenChecks.run(context);
            if (!menus) {
                dev.hoi.client.screen.dialog.DialogLeaderEventTest.run(context);
                IndustryRegimentChecks.run(context);
                dev.hoi.client.screen.ScreenOfficerSourceTest.run(context);
                    dev.hoi.client.screen.commander.CommanderPreferredTacticsTest.run(context);
                    dev.hoi.client.screen.commander.CommanderConfirmationTest.run(context);
                    dev.hoi.client.screen.commander.CommanderSourceTest.run(context);
                dev.hoi.client.screen.doctrine.DoctrineScreenSourceTest.run(context);
                world.getServer().runCommand("gamemode creative @a");context.waitTicks(3);
                dev.hoi.client.map.commander.CommanderHudTest.run(context,menu);
                dev.hoi.client.map.commander.CommanderNavyLayoutTest.run(context,menu);
            }
            world.getServer().runCommand("gamemode spectator @a");context.waitTicks(3);
            context.getInput().resizeWindow(2560, 1440); context.waitTicks(3);
            context.setScreen(() -> new ScreenMenu(menu)); context.waitTicks(5);
            context.runOnClient(client -> check(((ScreenMenu)client.gui.screen()).panelWidth() == UiPanelLayout.width(MenuTab.POLITICS,client.gui.screen().width), "Country panel follows the original 726-pixel container"));
            context.takeScreenshot("hoi-menu-country");
            check(HudMenuBar.indicators(menu.hud()).stream().limit(13).map(HudMenuBar.HudIndicator::icon).toList().equals(List.of(
                    "political_power", "stability", "war_support", "manpower", "factories", "fuel", "supplies", "convoys", "command_power",
                    "army_experience", "navy_experience", "air_experience", "party_support")), "National indicators follow the requested order");
            check(HudMenuBar.indicators(menu.hud()).stream().anyMatch(i -> i.icon().equals("nuclear") && i.label().equals("핵폭탄")), "Nuclear bombs appear from campaign start without research");
            var armed = new CountryHud(150.0, 119.0, 209.0, 1707.0, 704.314, .36, true, 0L, fixtureNational());
            check(HudMenuBar.indicators(armed).stream().anyMatch(i -> i.icon().equals("nuclear") && i.value().equals("0")), "Completed nuclear research shows zero inventory");
            check(HudMenuBar.maximumScroll(1280, armed) == 0, "All national and financial indicators fit the 2560x1440 GUI 2 viewport");
            check(HudMenuBar.statsRight(1024) <= dev.hoi.client.ui.hud.HudTimeControls.left(1024) && HudMenuBar.maximumScroll(1024, armed) > 0, "Narrower viewports scroll the indicators instead of covering the time controls");
            context.runOnClient(client -> {
                for (var item : HudMenuBar.indicators(armed)) {
                    if (item.icon().equals("political_power") || item.icon().equals("command_power")) {
                        check(item.value().equals(item.icon().equals("political_power") ? "1350" : "150"),
                                "Power indicators truncate fractions without rounding");
                        check(UiNativeFont.VCR02_14.font().width(item.value()) <= item.width() - 18,
                                "Power indicator fits without ellipsis: " + item.icon());
                    }
                }
                var convoys = new HudMenuBar.HudIndicator("convoys", "수송", 10000L, HudMenuBar.HudFormat.NUMBER);
                check(convoys.value().equals("10K") && UiNativeFont.VCR02_14.font().width(convoys.value()) <= convoys.width() - 18,
                        "Ten thousand convoys fit without ellipsis");
                for (double power : new double[]{-2000, 999.99, 1000, 1350, 1999.99, 2000}) {
                    var item = new HudMenuBar.HudIndicator("political_power", "정치력", power, HudMenuBar.HudFormat.POLITICAL_POWER);
                    check(item.value().length() <= 5 && UiNativeFont.VCR02_14.font().width(item.value()) <= item.width() - 18,
                            "Political power fits five characters throughout the server range");
                }
                for (long manpower : new long[]{999_999L, 999_999_999L, 999_999_999_999L}) {
                    var item = new HudMenuBar.HudIndicator("manpower", "인력", manpower, HudMenuBar.HudFormat.NUMBER);
                    check(item.value().matches("999\\.99[KMB]") && UiNativeFont.VCR02_14.font().width(item.value()) <= item.width() - 18,
                            "Manpower keeps the original two decimals inside its GUI 2 cell: " + item.value());
                }
            });
            context.runOnClient(client -> check(HudMenuBar.scroll(427, armed, 0, 0, -100) == HudMenuBar.maximumScroll(427, armed), "Compact HUD can reach the final indicators"));
            band(context, armed);
            context.setScreen(() -> new ScreenMenu(new MenuView(menu.country(), menu.countryName(), menu.date(), menu.speed(), menu.pages(), armed)));
            context.waitTicks(2); context.takeScreenshot("hoi-hud-nuclear-researched-zero");
            var stocked = new CountryHud(150.0, 119.0, 209.0, 1707.0, 704.314, .36, true, 12L, fixtureNational());
            band(context, stocked);
            context.setScreen(() -> new ScreenMenu(new MenuView(menu.country(), menu.countryName(), menu.date(), menu.speed(), menu.pages(), stocked)));
            context.waitTicks(2); context.takeScreenshot("hoi-hud-nuclear-stockpile");
            var texts = java.util.Map.of("TOPBAR_DECISIONVIEW", "결정", "TOPBAR_DECISIONVIEW_DESC", "결정을 내리고 국가에 일어나는 사건에 대응합니다.\n",
                    "TOPBAR_DECISIONS_TIMEOUT_DESC", "§Y사건 혹은 결정의 시간제한§! ($AMOUNT|R$)\n$LIST$\n", "TOPBAR_DECISIONS_CAN_TAKE_DESC", "§Y내릴 수 있는 결정§! ($AMOUNT|G$)\n$LIST$\n",
                    "TOPBAR_TIMEOUT_ITEM_LOC", "$NAME$ ($DAYS|R0$일 남음)", "TOPBAR_DECISIONS_DESC", "§G우클릭§!하여 현재 내릴 수 있는 모든 결정의 알림을 끕니다");
            var alerts = new CountryHud.DecisionAlerts(List.of(new CountryHud.DecisionAlerts.Item("hoi-test-alert-a", "감염자 자택격리", 0), new CountryHud.DecisionAlerts.Item("hoi-test-alert-b", "민주당과 협치", 0)),
                    List.of(new CountryHud.DecisionAlerts.Item("hoi-test-mission", "공적들의 움직임", 20)), texts);
            var alerted = stocked.withDecisionAlerts(2, alerts).withUnlockedEquipment(10);
            var previousHud = new dev.hoi.protocol.hud.HudPayloads.State[1];
            context.setScreen(() -> new ScreenMenu(new MenuView(menu.country(), menu.countryName(), menu.date(), menu.speed(), menu.pages(), alerted)));
            context.runOnClient(client -> {
                previousHud[0] = ClientCampaignHud.visible() ? dev.hoi.protocol.hud.HudPayloads.State.of(ClientCampaignHud.country(), ClientCampaignHud.hud()) : dev.hoi.protocol.hud.HudPayloads.State.HIDDEN;
                ClientCampaignHud.accept(dev.hoi.protocol.hud.HudPayloads.State.of(menu.country(), alerted));
            });
            context.waitTicks(2); context.takeScreenshot("hoi-hud-decision-alerts");
            context.runOnClient(client -> {
                ClientCampaignHud.accept(dev.hoi.protocol.hud.HudPayloads.State.of(menu.country(), alerted));
                HudMenuBar.clear();
                check(HudMenuBar.decisionTooltip(alerted, menu.country()).equals("§Y결정§!\n\n§Y사건 혹은 결정의 시간제한§! (§R1§!)\n공적들의 움직임 (§R20§!일 남음)\n§Y내릴 수 있는 결정§! (§G2§!)\n감염자 자택격리\n민주당과 협치\n" + dev.hoi.protocol.ProtocolTooltip.DELAYED + "\n결정을 내리고 국가에 일어나는 사건에 대응합니다.\n\n§G우클릭§!하여 현재 내릴 수 있는 모든 결정의 알림을 끕니다"),
                        "Decisions tooltip shows the name and the lists first and delays the description and the click hint");
                check(HudMenuBar.decisionTooltip(alerted.withDecisionAlerts(0, new CountryHud.DecisionAlerts(List.of(), List.of(), texts)), menu.country()).equals("§Y결정§!" + dev.hoi.protocol.ProtocolTooltip.DELAYED + "\n결정을 내리고 국가에 일어나는 사건에 대응합니다.\n\n§G우클릭§!하여 현재 내릴 수 있는 모든 결정의 알림을 끕니다"),
                        "Without any listed decision the name stands alone before the delayed description");
                for (String asset : List.of("decisions_over", "decisions_down", "decisions_selected_over", "decisions_selected_down", "officer_corps_over", "officer_corps_selected_down", "glow/decisions/frame_1", "glow/production/frame_1"))
                    check(client.getResourceManager().getResource(net.minecraft.resources.Identifier.parse("hoi:textures/gui/menu/" + asset + ".png")).isPresent(), "Original top bar button state " + asset);
                check(!HudMenuBar.added(MenuTab.PRODUCTION, alerted), "The first unlocked-equipment count is the seen baseline");
                check(HudMenuBar.added(MenuTab.PRODUCTION, alerted.withUnlockedEquipment(12)), "Newly unlocked equipment lights the production glow");
                check(!HudMenuBar.added(MenuTab.DECISIONS, alerted), "A timing-out mission does not light the decisions glow");
                var decisions = client.gui.screen().children().stream().filter(c -> c instanceof HudMenuBar.HudTabButton b && b.getMessage().getString().equals(MenuTab.DECISIONS.label() + " 메뉴")).map(c -> (HudMenuBar.HudTabButton)c).findFirst().orElseThrow();
                decisions.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(decisions.getX() + decisions.getWidth() / 2.0, decisions.getY() + decisions.getHeight() / 2.0,
                        new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT, 0)), false);
                check(!HudMenuBar.decisionTooltip(alerted, menu.country()).contains("내릴 수 있는 결정"), "Right-click turns off the alerts of every decision that can currently be taken");
                check(client.gui.screen() instanceof ScreenMenu, "Right-clicking the decisions button does not open the panel");
                ClientCampaignHud.accept(previousHud[0]);
            });
            check(HudMenuBar.defconFrame(null) == -1, "Unknown tension must not imply DEFCON 5");
            check(HudMenuBar.defconFrame(0.0) == 0 && HudMenuBar.defconFrame(1.0) == 9,
                    "DEFCON endpoints use the first and final original frames");
            for (int step = 1; step < 10; step++) {
                double boundary = step / 10.0;
                check(HudMenuBar.defconFrame(boundary) == step
                        && HudMenuBar.defconFrame(Math.nextDown(boundary)) == step - 1,
                        "DEFCON changes exactly at " + step * 10 + "%");
            }
            for (Double tension : new Double[]{0.0, .4, .6, 1.0, null}) {
                var hud = new CountryHud(150.0, 119.0, 209.0, 1707.0, 704.314, tension, false, 0L, fixtureNational());
                band(context, hud);
                context.setScreen(() -> new ScreenMenu(new MenuView(menu.country(), menu.countryName(), menu.date(), menu.speed(), menu.pages(), hud)));
                context.waitTicks(2); context.takeScreenshot("hoi-defcon-frame-" + HudMenuBar.defconFrame(tension));
            }
            band(context, menu.hud());
            context.setScreen(() -> new ScreenMenu(menu)); context.waitTicks(2);
            context.takeScreenshot("hoi-menu-politics-gui2");
            context.runOnClient(c -> check(c.gui.screen().children().stream().noneMatch(child -> child instanceof Button b && b.getMessage().getString().equals("권력의 균형")), "Inactive power balance remains hidden"));
            powerBalance(context, menu);
            context.runOnClient(c -> ((ScreenMenu)c.gui.screen()).update(menu));
            context.waitTicks(2);
            context.runOnClient(c -> check(c.gui.screen().children().stream().noneMatch(child -> child instanceof Button b && b.getMessage().getString().equals("권력의 균형")), "Revoked power balance closes its controls"));
            DiplomacyCountryScreenChecks.adviserFrames(context);
            DiplomacyCountryScreenChecks.authoritativePoliticsTooltips(context);
            dev.hoi.client.screen.diplomacy.DiplomacyArtTest.politics(context);
            DiplomacyCountryScreenChecks.politicsHover(context, menu);
            context.getInput().resizeWindow(2560, 1440); context.waitTicks(3);
            click(context, "정부수반 · 이낙연"); context.waitTicks(2);
            context.runOnClient(client -> check(client.gui.screen() instanceof ScreenMenu screen && screen.allowsMovement(), "A politics slot asks the server for its choices and never opens a window of its own"));
            context.runOnClient(client -> {
                java.util.function.ToIntFunction<String> column = name -> client.gui.screen().children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.AbstractWidget w && w.getMessage().getString().startsWith(name + " · "))
                        .map(c -> ((net.minecraft.client.gui.components.AbstractWidget)c).getX()).findFirst().orElseThrow(() -> new AssertionError("Missing politics slot " + name));
                check(column.applyAsInt("전차") == column.applyAsInt("무역법") && column.applyAsInt("군수품") == column.applyAsInt("복지법"),
                        "Industrial organizations fill the second to fifth politics columns");
            });
            click(context, "전차 · ");
            context.runOnClient(client -> check(client.gui.screen().children().stream().filter(c -> c instanceof Button b
                    && b.getMessage().getString().equals("세부 사항")).count() == manufacturers(menu, "armor"), "Armor manufacturer filter"));
            context.waitTicks(2); context.takeScreenshot("hoi-politics-manufacturers-armor");
            click(context, "군수품");
            context.runOnClient(client -> check(client.gui.screen().children().stream().filter(c -> c instanceof Button b
                    && b.getMessage().getString().equals("세부 사항")).count() == Math.min(5, manufacturers(menu, "materiel")), "Shared artillery manufacturers also appear in materiel"));
            context.waitTicks(2); context.takeScreenshot("hoi-politics-manufacturers-materiel");
            context.runOnClient(client -> client.gui.screen().keyPressed(ESCAPE));
            for (var tab : List.of(MenuTab.OFFICER_CORPS, MenuTab.POLITICS)) {
                click(context, tab.label() + " 메뉴");
                context.runOnClient(client -> {
                    var screen = (ScreenMenu)client.gui.screen();
                    check(screen.selectedTab() == tab, "Menu tab " + tab);
                    check(screen.panelWidth() == UiPanelLayout.width(tab,screen.width), "Original container width for " + tab);
                });
            }
            click(context, MenuTab.OFFICER_CORPS.label() + " 메뉴");
            context.waitTicks(2); context.takeScreenshot("hoi-menu-officers-gui2");
            for (var tab : List.of(MenuTab.POLITICS, MenuTab.OFFICER_CORPS)) {
                click(context, tab.label() + " 메뉴");
                context.runOnClient(client -> {
                    var screen = (ScreenMenu)client.gui.screen(); checkToolbar(screen);
                    var controls = screen.children().stream().filter(c -> c instanceof UiMenuButton).map(c -> (UiMenuButton)c).toList();
                    check(controls.stream().allMatch(b -> b.getX() >= 0 && b.getRight() <= screen.panelWidth()
                            && b.getBottom() <= screen.height), "Menu controls remain inside the sidebar");
                    for (var a : controls) for (var b : controls) if (a != b)
                        check(a.getRight() <= b.getX() || b.getRight() <= a.getX() || a.getBottom() <= b.getY() || b.getBottom() <= a.getY(),
                                "Menu controls do not overlap");
                });
            }
            movement(context);
            if (!menus) {
                agency(context);
                dev.hoi.client.screen.agency.AgencyScreenSourceTest.run(context);
                dev.hoi.client.screen.agency.AgencyCapitalMapTest.run(context);
                dev.hoi.client.screen.agency.AgencyOperationTest.run(context);
                dev.hoi.client.map.agency.AgencyPresentationTest.run(context, fixtureMenu(), world.getServer()::runCommand);
            }
            var requests = new ArrayList<ResearchPayloads.Request>();
            var view = fixtureResearch();
            dev.hoi.client.screen.research.ResearchSlotTooltipTest.run(context, view);
            context.getInput().resizeWindow(2560, 1440); context.waitTicks(3);
            context.setScreen(() -> fixtureMainMenu(menu, MenuTab.OFFICER_CORPS, view, requests));
            click(context, "연구 메뉴"); context.waitTicks(3);
            context.takeScreenshot("hoi-research-slots-gui2");
            context.getInput().setCursorPos(2550, 1430);
            dev.hoi.client.ui.UiGlowTest.cycle(context, "hoi-research-empty-slot-glow", "research/ui/empty_slot_glow", 1, context.computeOnClient(client -> client.gui.screen().children().stream()
                    .filter(c -> c instanceof ResearchSlotButton b && b.index() != 1).map(c -> (Button)c).map(b -> new int[]{b.getX() * 2, b.getY() * 2, b.getWidth() * 2, b.getHeight() * 2}).toList()));
            context.runOnClient(client -> {
                checkToolbar(client.gui.screen());
                var slots = client.gui.screen().children().stream().filter(c -> c instanceof ResearchSlotButton).map(c -> (ResearchSlotButton)c).toList();
                check(slots.size() == 5, "Only the five slots supplied by the server are displayed");
                int screenWidth = client.gui.screen().width;
                var frame = dev.hoi.client.ui.UiMenuStyle.frame(dev.hoi.client.ui.UiMenuStyle.window(MenuTab.RESEARCH), screenWidth, UiPanelLayout.width(MenuTab.RESEARCH, screenWidth));
                check(Math.abs(slots.getFirst().getY() - frame.iy(255)) <= 1, "Research slots start at the original countrytechtreeview slot position below the banner");
                check(slots.getLast().getBottom() <= client.gui.screen().height - 8, "Slots fit below persistent menu");
                check(client.gui.screen().children().stream().noneMatch(c -> c instanceof Button b
                        && List.of("<", ">", "1 / 1").contains(b.getMessage().getString())), "No page count or page navigation buttons");
            });
            clickSlot(context, 0); context.waitTicks(2);
            context.runOnClient(client -> {
                var screen = (ResearchScreen)client.gui.screen();
                checkToolbar(screen);
                check(!screen.allowsMovement(), "Full tree blocks world movement");
                screen.clearFocus(); screen.keyPressed(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT, 0, 0)); screen.keyPressed(ENTER);
            });
            context.waitTicks(2); context.takeScreenshot("hoi-research-detail");
            context.runOnClient(client -> checkToolbar(client.gui.screen()));
            click(context, "연구");
            context.runOnClient(client -> {
                check(requests.size() == 1, "Exactly one request");
                var request = requests.getFirst();
                check(request.action() == ResearchPayloads.Action.START && request.slot() == 0
                        && request.session().equals(view.session()) && request.revision() == view.revision(), "Authenticated research request");
                check(client.gui.screen().children().stream().anyMatch(c -> c instanceof ResearchSlotButton), "Research start returns to the overview");
                check(client.gui.screen().children().stream().noneMatch(c -> c instanceof Button b
                        && b.getMessage().getString().equals("연구")), "Closed detail cannot send a duplicate request");
            });
            clickSlot(context, 0);
            context.waitTicks(2); context.takeScreenshot("hoi-research-tree");
            click(context, "기갑"); context.waitTicks(2); context.takeScreenshot("hoi-research-armor");
            click(context, "해군 지원 장비"); context.waitTicks(2);
            context.runOnClient(client -> client.gui.screen().keyPressed(ESCAPE));
            context.waitTicks(2);
            context.runOnClient(client -> {
                checkToolbar(client.gui.screen());
                checkCompactSlots(client.gui.screen(), 5);
            });
            context.setScreen(() -> fixtureMainMenu(menu, MenuTab.POLITICS, view, requests));
            click(context, "연구 메뉴");
            clickSlot(context, 1);
            click(context, "연구");
            context.runOnClient(client -> check(requests.getLast().action() == ResearchPayloads.Action.CANCEL
                    && requests.getLast().slot() == 1, "Cancel uses the actual active slot"));
            click(context, "장교단 메뉴");
            context.runOnClient(client -> {
                check(client.gui.screen() instanceof ScreenMenu screen && screen.selectedTab() == MenuTab.OFFICER_CORPS,
                        "Shared navigation works from research detail");
                check(requests.getLast().action() == ResearchPayloads.Action.CLOSE, "Leaving research closes its private session");
            });
            click(context, "연구 메뉴");
            context.runOnClient(client -> checkToolbar(client.gui.screen()));
            dev.hoi.client.network.NetworkMenuTransitionChecks.run(context, menu);
            dev.hoi.client.network.NetworkDisconnectTest.run(context, menu);
            var six = new ResearchView(view.session(), view.revision(), view.country(), view.countryName(), view.day(), view.date(), view.speed(),
                    java.util.stream.IntStream.range(0, 6).mapToObj(i -> new ResearchView.Slot(i, "", 0)).toList(), List.of(), view.message());
            context.getInput().resizeWindow(2560, 1440); context.waitTicks(2);
            context.setScreen(() -> new ResearchScreen(six, requests::add)); context.waitTicks(2);
            context.runOnClient(client -> {
                checkToolbar(client.gui.screen());
                checkCompactSlots(client.gui.screen(), 6);
            });
            context.takeScreenshot("hoi-research-six-slot-capacity");
            var source = view.technologies().getFirst();
            var active = new ResearchView.Tech(source.id(), source.category(), source.name(), source.year(), source.tier(),
                    source.baseDays(), 30, source.dailyRate(), source.prerequisites(), source.effects(), source.unlocks(), ResearchView.Status.ACTIVE);
            var centered = new ResearchView(view.session(), view.revision() + 1, view.country(), view.countryName(), view.day(), view.date(), view.speed(),
                    java.util.stream.IntStream.range(0, 5).mapToObj(i -> new ResearchView.Slot(i, i == 0 ? active.id() : "", 12)).toList(), List.of(active), "", view.hud());
            context.setScreen(() -> new ResearchScreen(centered, requests::add)); context.waitTicks(2);
            context.takeScreenshot("hoi-research-centered-image");
            context.runOnClient(client -> check(active.remainingDays(centered.slots().getFirst().savedDays()) == 58,
                    "Hidden saved-day text does not change remaining-time calculation"));
            fullTfrCatalog(context);
            context.setScreen(() -> null);
        }
    }
    private static void checkCompactSlots(net.minecraft.client.gui.screens.Screen screen, int total) {
        var slots = screen.children().stream().filter(c -> c instanceof ResearchSlotButton).map(c -> (ResearchSlotButton)c).toList();
        check(!slots.isEmpty() && slots.getLast().getBottom() <= screen.height - 8, "Visible compact slots fit the sidebar");
        for (int i = 0; i < total; i++) screen.mouseScrolled(12, screen.height - 20, 0, -1);
        check(screen.children().stream().anyMatch(c -> c instanceof ResearchSlotButton slot
                && slot.index() == total - 1 && slot.getBottom() <= screen.height - 8),
                "Every supplied slot remains reachable by scrolling");
        for (int i = 0; i < total; i++) screen.mouseScrolled(12, screen.height - 20, 0, 1);
    }
    private static void fullTfrCatalog(ClientGameTestContext context) {
        context.runOnClient(client -> client.options.guiScale().set(2));
        ResearchView view;
        try(var in=ResearchScreenTest.class.getResourceAsStream("/tfr-research-view.json")) {
            view=new ResearchPayloads.Response(new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8)).view();
        } catch(java.io.IOException e) {throw new java.io.UncheckedIOException(e);}
        var requests=new ArrayList<ResearchPayloads.Request>();
        context.getInput().resizeWindow(2560,1440);context.waitTicks(3);
        context.setScreen(()->new ResearchScreen(view,requests::add));context.waitTicks(2);var benefits=context.takeScreenshot("hoi-tfr-benefits-slots");
        dev.hoi.client.ui.UiTextLines.fits(context,benefits,"hoi-tfr-benefits-slots-later",40,306,490,334);
        var ids = view.technologies().stream().map(ResearchView.Tech::id).collect(java.util.stream.Collectors.toSet());
        var next = view.technologies().stream().filter(t -> t.category().equals("INFANTRY") && t.status() == ResearchView.Status.AVAILABLE && t.year() <= 2012 && t.source() != null && t.source().anyOf().stream().anyMatch(id -> ids.contains(id) && view.technology(id).category().equals("INFANTRY") && view.technology(id).year() < t.year())).min(java.util.Comparator.comparingInt(ResearchView.Tech::year)).orElseThrow(() -> new AssertionError("The TFR infantry tree has a technology with prerequisites"));
        var researching = new ResearchView(view.session(), view.revision() + 1, view.country(), view.countryName(), view.day(), view.date(), view.speed(), view.slots(),
                view.technologies().stream().map(t -> t.id().equals(next.id()) ? new ResearchView.Tech(t.id(), t.category(), t.name(), t.year(), t.tier(), t.baseDays(), 10, t.dailyRate(), t.prerequisites(), t.effects(), t.unlocks(), ResearchView.Status.ACTIVE, t.source(), t.tooltipOnlyEffects(), t.upgrades(), t.units()) : t).toList(),
                view.message(), view.hud(), view.benefits(), view.designTeams(), view.designTeamText());
        var ignored = new ArrayList<ResearchPayloads.Request>();
        context.setScreen(()->new ResearchScreen(researching,ignored::add)); context.waitTicks(3);
        clickSlot(context, 0); context.waitTicks(2); closeTop(context); context.waitTicks(2);
        click(context, "보병"); context.getInput().setCursorPos(2550, 1430); context.waitTicks(3);
        long frameBefore = context.computeOnClient(c -> (long) ResearchTreeLines.frame(net.minecraft.util.Util.getMillis()));
        var first = context.takeScreenshot("hoi-research-researching-frame-0-gui2");
        context.waitFor(c -> Math.abs(Math.floorMod(ResearchTreeLines.frame(net.minecraft.util.Util.getMillis()) - frameBefore, 12) - 6) <= 1);
        var second = context.takeScreenshot("hoi-research-researching-frame-1-gui2");
        java.awt.image.BufferedImage before, after;
        try { before = javax.imageio.ImageIO.read(first.toFile()); after = javax.imageio.ImageIO.read(second.toFile()); } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        int chevrons = 0, moved = 0;
        for (int y = 0; y < before.getHeight(); y++) for (int x = 0; x < before.getWidth(); x++) {
            int rgb = before.getRGB(x, y), r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
            if (Math.abs(r - 110) <= 6 && Math.abs(g - 133) <= 6 && Math.abs(b - 94) <= 6) { chevrons++; if (after.getRGB(x, y) != rgb) moved++; }
        }
        check(chevrons > 0, "The connector into the researching technology uses the original chevron strip");
        check(moved > 0, "The researching chevrons move between frames");
        var fill = java.util.Set.of(0x464C17, 0x75720E, 0x646613);
        int band = 0;
        for (int x = 0; x < before.getWidth(); x++) for (int y = 0, run = 0; y < before.getHeight(); y++) {
            run = fill.contains(before.getRGB(x, y) & 0xFFFFFF) ? run + 1 : 0;
            band = Math.max(band, run);
        }
        check(band >= 9 && band <= 11, "Lines into available technologies use the original yellow line frame at the source thickness: " + band);
        context.runOnClient(c -> {
            check(ResearchTreeLines.frame(0) == 0 && ResearchTreeLines.frame(83) == 1 && ResearchTreeLines.frame(83 * 12) == 0, "The researching connector cycles twelve frames at twelve per second");
            var art = new ArrayList<String>();
            for (int frame = 0; frame < 12; frame++) for (String direction : List.of("right", "left", "up", "down")) art.add("research/line/" + direction + "/frame_" + frame);
            for (int frame = 0; frame <= 3; frame++) for (String axis : List.of("horizontal", "vertical")) art.add("research/line/" + axis + "/frame_" + frame);
            for (String kind : List.of("all", "down", "up", "left", "right", "top_left", "top_right", "bottom_left", "bottom_right")) {
                for (int frame = 0; frame <= 3; frame++) art.add("research/line/center/" + kind + "/frame_" + frame);
                for (int frame = 0; frame < 12; frame++) art.add("research/line/center/" + kind + "/researching/frame_" + frame);
            }
            for (var path : art) check(c.getResourceManager().getResource(net.minecraft.resources.Identifier.parse("hoi:textures/gui/" + path + ".png")).isPresent(), "Original research line art " + path);
        });
        requests.clear();
        context.setScreen(()->new ResearchScreen(view,requests::add));context.waitTicks(2);
        context.runOnClient(c -> check(c.gui.screen().children().stream().noneMatch(w -> w instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().startsWith("제한된 혜택")),"Limited benefits is a passive indicator"));
        clickSlot(context, 0);context.waitTicks(2);
        closeTop(context);context.waitTicks(2);
        for(var tab:List.of("보병","지상 & 항공 지원","기갑","포","해군","해군 지원 장비","공군","산업","공학")) {
            click(context,tab);context.waitTicks(2);context.takeScreenshot("hoi-tfr-tree-"+List.of("보병","지상 & 항공 지원","기갑","포","해군","해군 지원 장비","공군","산업","공학").indexOf(tab));
        }
        for (var tab : List.of("보병", "포", "해군", "공군", "기갑", "공학", "산업")) {
            click(context, tab); context.waitTicks(2);
            context.takeScreenshot("hoi-research-labels-" + tab);
            context.runOnClient(client -> {
                var screen = (ResearchScreen)client.gui.screen();
                var tabs=screen.children().stream().filter(w -> w instanceof ResearchTabButton).map(w -> (ResearchTabButton)w).toList();
                check(screen.treeTop()==tabs.getFirst().getBottom(),"Research tree starts immediately below the tabs");
                check(screen.children().stream().noneMatch(w -> w instanceof net.minecraft.client.gui.components.EditBox),"Technology search is removed");
                check(tabs.size()==9 && tabs.getFirst().getX()==10 && tabs.getLast().getRight()<screen.width/2,"Nine research tabs stay compact and left aligned");
                var tabLabels = List.of("보병", "지상 & 항공 지원", "기갑", "포", "해군", "해군 지원 장비", "공군", "공학", "산업");
                for (int i = 0; i < tabs.size(); i++) {
                    var researchTab = tabs.get(i);
                    check(researchTab.getMessage().getString().equals(tabLabels.get(i)), "Research tab follows the source order: " + i);
                    check(researchTab.getX() == Math.round((19 + 89 * i) / 2f), "Research tab retains its source x position: " + i);
                    check(researchTab.getY() == HudMenuBar.height(screen.width) + 4, "Research tab retains its source y position: " + i);
                    check(researchTab.getWidth() == 43, "Research tab retains its source width: " + i);
                }
                for (var category : List.of("INFANTRY", "SUPPORT", "ARMOR", "ARTILLERY", "NAVY", "NAVAL_SUPPORT", "AIR", "ENGINEERING", "INDUSTRY")) {
                    var tree = ResearchPresentation.apply(ResearchLayout.create(view.technologies(), category, ""), client.getResourceManager(), screen.width - 20);
                    checkResearchLabels(tree, category);
                }
                check(screen.children().stream().filter(w -> w instanceof Button).map(w -> ((Button)w).getMessage().getString())
                        .noneMatch(text -> text.equals("처음 위치") || text.equals("슬롯 목록")), "Removed tree controls stay absent");
            });
        }
        context.takeScreenshot("hoi-industry-rearranged");
        context.runOnClient(client -> {
            var screen = (ResearchScreen)client.gui.screen(); screen.clearFocus();
            for (int i=0;i<60;i++) screen.keyPressed(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT,0,0));
            screen.keyPressed(ENTER);
        });
        context.waitTicks(2); context.takeScreenshot("hoi-industry-rearranged-detail"); closeTop(context);
        click(context,"공학"); context.waitTicks(2);
        context.runOnClient(client->{var screen=(ResearchScreen)client.gui.screen();screen.clearFocus();screen.keyPressed(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT,0,0));screen.keyPressed(ENTER);});
        context.waitTicks(2);context.takeScreenshot("hoi-tfr-source-detail");click(context,"연구");
        check(requests.size()==1,"Starting from an occupied slot sends exactly one request without cancellation");
        var start=requests.getFirst();
        check(start.action()==ResearchPayloads.Action.START&&start.slot()==0&&start.session().equals(view.session())&&start.revision()==view.revision(),"Keep the selected occupied slot in the authenticated START request; the server chooses its free destination");
        check(!view.slots().getFirst().technology().isEmpty()&&view.slots().get(1).technology().isEmpty()&&view.technology(start.technology()).status()==ResearchView.Status.AVAILABLE,"The client leaves existing assignments unchanged and requests an available technology");
        ResearchView issued;
        try { issued = new com.google.gson.Gson().fromJson(Files.readString(Path.of(System.getenv("HOI_COMMANDER_PREVIEW"), "kor-research-design-team-before.json")), ResearchView.class); }
        catch(java.io.IOException error) { throw new java.io.UncheckedIOException(error); }
        context.setScreen(() -> new ResearchScreen(issued, request -> {}));
        for (String id : List.of("advanced_ship_hull_light", "artillery2", "concentrated_industry", "tech_engineers4")) {
            context.runOnClient(client -> {
                var screen = (ResearchScreen)client.gui.screen(); screen.showDetail("hoi:tfr/technology/" + id);
                var tech = issued.technology("hoi:tfr/technology/" + id);
                check(id.startsWith("advanced") || !tech.upgrades().isEmpty() || !tech.modifiers().isEmpty(), "The detail window is checked with the sections the server sends: " + id);
                check(screen.children().stream().filter(w -> w instanceof Button).map(w -> ((Button)w).getMessage().getString())
                        .noneMatch(text -> text.startsWith("슬롯 ") && text.contains("▸")), "Detail slot cycling button is absent");
                var text = screen.detailLines(tech).stream().map(Component::getString).collect(java.util.stream.Collectors.joining("\n"));
                check(!text.contains("해금 장비·시설") && !text.contains("아래 선행 연구") && !text.contains("hoi:"), "Internal IDs and general prerequisites stay hidden");
                check(text.contains("상호 배타적임") == !tech.source().excludes().isEmpty(), "Only mutually exclusive choices receive the choice explanation");
                if (id.equals("advanced_ship_hull_light")) {
                    var cards = ResearchDetails.cards(tech);
                    check(cards.size() == 2 && cards.get(1).stats().getFirst().equals(List.of("£naval_speed_modifier_texticon  속도:", "§G+35.0%§!")), "Source hull and engine cards retain their separate stats");
                    for (var card : cards) check(client.getResourceManager().getResource(net.minecraft.resources.Identifier.parse("hoi:textures/gui/" + card.texture() + ".png")).isPresent(), "Source detail image exists");
                }
            });
            context.waitTicks(2); context.takeScreenshot("hoi-detail-cards-" + id);
            if (id.equals("advanced_ship_hull_light")) {
                context.runOnClient(client -> { var screen = (ResearchScreen)client.gui.screen(); screen.mouseScrolled(screen.width/3.0,screen.height/2.0,0,-7); });
                context.waitTicks(2); context.takeScreenshot("hoi-detail-engine-effects");
            }
        }
        context.setScreen(() -> new IndustryScreen(MenuTab.PRODUCTION,"loading",null,r -> {}));
        context.waitTicks(2); context.takeScreenshot("hoi-loading-blank-flag");
        context.runOnClient(client -> check(HudMenuBar.flagTexture("").isEmpty() && HudMenuBar.flagTexture("KOR").equals("country/kor/flag"), "Loading flag stays blank until the country is known"));
    }
    private static void checkResearchLabels(ResearchLayout tree, String category) {
        boolean small = category.equals("ENGINEERING") || category.equals("INDUSTRY");
        int lineHeight = small ? 9 : 13;
        var labels = ResearchTreeLabels.create(tree, dev.hoi.client.ui.UiNativeFont.VCR02_24.font()::width, (small ? dev.hoi.client.ui.UiNativeFont.HOI_22TECH : dev.hoi.client.ui.UiNativeFont.HOI_33).font()::width, lineHeight);
        check(labels.size() == ResearchSourceLayout.yearLabels(tree).size() + ResearchSourceLayout.headings(tree).size(), "Every year and equipment heading remains visible");
        for (var heading : ResearchSourceLayout.headings(tree)) {
            var label = labels.stream().filter(l -> !l.year() && l.text().equals(heading.text())).findFirst().orElseThrow();
            check(label.y() <= heading.y(), "Equipment heading stays above its research row: " + label.text());
            check(heading.y() - label.y() <= lineHeight * 3, "Equipment heading stays near its research row: " + heading + " -> " + label);
        }
        if (ResearchLayout.category(tree.nodes().getFirst().tech()).equals("SUPPORT")) {
            var label = labels.stream().filter(l -> l.text().equals("다목적 / 공격 헬리콥터")).findFirst().orElseThrow();
            var card = tree.nodes().stream().filter(n -> n.tech().source().id().equals("utility_helicopter_1")).findFirst().orElseThrow();
            check(Math.abs(label.x() + label.width() / 2.0 - card.x() - card.width() / 2.0) <= .5,
                    "Helicopter heading is centered on the UH-60M card");
        }
        if (ResearchLayout.category(tree.nodes().getFirst().tech()).equals("NAVY")) {
            var targets = java.util.Map.of("초계함", "early_ship_hull_light", "구축함", "early_ship_hull_cruiser", "방어력", "basic_cruiser_armor_scheme",
                    "미사일 순양함", "early_ship_hull_heavy", "항공모함", "early_ship_hull_carrier", "잠수함", "early_ship_hull_submarine");
            for (var target : targets.entrySet()) {
                var label = labels.stream().filter(l -> l.text().equals(target.getKey())).findFirst().orElseThrow();
                var card = tree.nodes().stream().filter(n -> n.tech().source().id().equals(target.getValue())).findFirst().orElseThrow();
                check(label.y() + label.height() + 2 <= card.y(), "Naval heading is above its own equipment card: " + label.text());
            }
        }
        for (var label : labels) {
            check(label.x() >= 0 && label.y() >= 0 && label.y() + label.height() <= tree.height(), "Caption remains in scrollable tree: " + label.text());
            for (var card : tree.nodes()) check(!(label.x() - 2 < card.x() + card.width() && label.x() + label.width() + 2 > card.x()
                    && label.y() - 2 < card.y() + card.height() && label.y() + label.height() + 2 > card.y()), "Caption overlaps card: " + label.text());
            for (var other : labels) if (label != other) check(!(label.x() - 2 < other.x() + other.width() && label.x() + label.width() + 2 > other.x()
                    && label.y() - 2 < other.y() + other.height() && label.y() + label.height() + 2 > other.y()), "Captions overlap: " + label.text());
        }
    }
    private static void loadPack(ClientGameTestContext context) {
        var pack = Path.of(System.getProperty("hoi.testResourcePack"));
        check(Files.isRegularFile(pack), "Build HOI-resourcepack first, or pass -PhoiResourcePack=<resources.zip>");
        var reload = new AtomicReference<CompletableFuture<Void>>();
        context.runOnClient(client -> {
            var selected = new ArrayList<>(client.getResourcePackRepository().getSelectedIds());
            selected.removeIf(id -> id.startsWith("file/hoi-test"));
            try {
                Files.createDirectories(client.getResourcePackDirectory());
                var parts = new ArrayList<Path>();
                var manifest = pack.resolveSibling("resource-packs.json");
                if (Files.isRegularFile(manifest)) {
                    var data = com.google.gson.JsonParser.parseString(Files.readString(manifest)).getAsJsonObject();
                    for (var row : data.getAsJsonArray("packs"))
                        parts.add(pack.resolveSibling(row.getAsJsonObject().get("file").getAsString()));
                } else parts.add(pack);
                for (int i = 0; i < parts.size(); i++) {
                    String name = "hoi-test-" + i + ".zip";
                    Files.copy(parts.get(i), client.getResourcePackDirectory().resolve(name), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    selected.add("file/" + name);
                }
                com.google.gson.JsonObject fixture;
                try (var input = ResearchScreenTest.class.getResourceAsStream("/atlas-client-scene.json")) {
                    fixture = com.google.gson.JsonParser.parseString(new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                }
                var target = client.getResourcePackDirectory().resolve("hoi-test-carriers.zip");
                try (var output = new java.util.zip.ZipOutputStream(Files.newOutputStream(target))) {
                    output.putNextEntry(new java.util.zip.ZipEntry("pack.mcmeta"));
                    output.write("{\"pack\":{\"description\":\"HOI test carriers\",\"min_format\":[97,1],\"max_format\":[97,1]}}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    output.closeEntry();
                    for (var entry : fixture.getAsJsonObject("blockstates").entrySet()) {
                        output.putNextEntry(new java.util.zip.ZipEntry(entry.getKey()));
                        output.write(entry.getValue().toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)); output.closeEntry();
                    }
                    for (var entry : fixture.getAsJsonObject("generatedAssets").entrySet()) {
                        output.putNextEntry(new java.util.zip.ZipEntry(entry.getKey()));
                        output.write(java.util.Base64.getDecoder().decode(entry.getValue().getAsString())); output.closeEntry();
                    }
                }
                selected.add("file/hoi-test-carriers.zip");
            } catch (java.io.IOException error) { throw new java.io.UncheckedIOException(error); }
            var repository = client.getResourcePackRepository(); repository.reload();
            repository.setSelected(selected); reload.set(client.reloadResourcePacks());
        });
        context.waitFor(client -> reload.get().isDone());
        reload.get().join();
        context.runOnClient(client -> check(client.getResourceManager().getResource(
                Identifier.fromNamespaceAndPath("hoi", "textures/gui/panel/research_banner.png")).isPresent(), "External art loaded"));
        context.runOnClient(client -> {
            for (var item : HudMenuBar.indicators(CountryHud.UNKNOWN))
                check(client.getResourceManager().getResource(Identifier.fromNamespaceAndPath("hoi", "textures/gui/hud/" + item.icon() + ".png")).isPresent(),
                        "External HUD icon loaded: " + item.icon());
            for (int frame = 0; frame < 10; frame++)
                check(client.getResourceManager().getResource(Identifier.fromNamespaceAndPath("hoi", "textures/gui/hud/defcon/" + frame + ".png")).isPresent(),
                        "Original DEFCON frame loaded: " + frame);
            check(client.getResourceManager().getResource(Identifier.fromNamespaceAndPath("hoi", "textures/gui/hud/defcon/background.png")).isPresent(),
                    "Original DEFCON panel loaded");
        });
    }
    private static void agency(ClientGameTestContext context) {
        dev.hoi.client.screen.agency.AgencyScreenCreationTest.run(context);
        dev.hoi.client.screen.agency.AgencyScreenChecks.run(context);
        context.setScreen(() -> null);
    }
    private static void movement(ClientGameTestContext context) {
        click(context, "국가 정보 메뉴");
        context.runOnClient(client -> {
            client.player.setPos(client.player.getX(), client.player.getY() + 8, client.player.getZ());
            client.player.setOnGround(false);
            client.player.getAbilities().flying = true; client.player.onUpdateAbilities();
        });
        context.waitTicks(5);
        context.runOnClient(client -> check(client.player.getAbilities().flying, "Fixture is flying before ascent checks"));
        final double[] position = new double[3];
        context.runOnClient(client -> { position[0] = client.player.getX(); position[1] = client.player.getY(); position[2] = client.player.getZ(); });
        context.getInput().holdKey(o -> o.keyUp); context.waitTicks(15); context.getInput().releaseKey(o -> o.keyUp);
        context.runOnClient(client -> check(Math.hypot(client.player.getX() - position[0], client.player.getZ() - position[2]) > .2, "W moves while sidebar open"));
        context.runOnClient(client -> position[1] = client.player.getY());
        context.getInput().holdKey(o -> o.keyJump); context.waitTicks(12); context.getInput().releaseKey(o -> o.keyJump);
        context.runOnClient(client -> { check(client.player.getY() > position[1] + .2, "Space ascends while sidebar open"); position[1] = client.player.getY(); });
        context.getInput().holdKey(o -> o.keyShift); context.waitTicks(12); context.getInput().releaseKey(o -> o.keyShift);
        context.runOnClient(client -> check(client.player.getY() < position[1] - .2, "Shift descends while sidebar open"));
        context.getInput().holdKey(o -> o.keyUp); context.waitTicks(2);
        click(context, "국가 중점");
        context.runOnClient(client -> check(!client.options.keyUp.isDown() && client.gui.screen() instanceof dev.hoi.client.screen.focus.FocusScreen, "Full focus tree releases sidebar movement"));
        context.getInput().releaseKey(o -> o.keyUp); context.setScreen(() -> null); context.waitTicks(2);
        context.runOnClient(client -> check(!client.options.keyUp.isDown() && !client.options.keyJump.isDown() && !client.options.keyShift.isDown(), "No stuck movement on close"));
    }
    private static void closeTop(ClientGameTestContext context) {
        context.runOnClient(client -> client.gui.screen().children().stream().filter(c -> c instanceof Button b && b.active && b.getMessage().getString().equals("×")).map(c -> (Button)c).reduce((first, last) -> last).orElseThrow(() -> new AssertionError("Missing close button")).onPress(ENTER));
    }
    private static void clickSlot(ClientGameTestContext context, int index) {
        context.runOnClient(client -> client.gui.screen().children().stream().filter(c -> c instanceof dev.hoi.client.screen.research.ResearchSlotButton b && b.active && b.index() == index)
                .map(c -> (Button)c).findFirst().orElseThrow(() -> new AssertionError("Missing research slot " + (index + 1))).onPress(ENTER));
    }
    private static void click(ClientGameTestContext context, String label) {
        context.runOnClient(client -> {
            var button = client.gui.screen().children().stream().filter(c -> c instanceof Button b && b.active
                    && b.getMessage().getString().equals(label)).map(c -> (Button)c).findFirst().orElseThrow(() -> new AssertionError("Missing button: " + label));
            button.onPress(ENTER);
        });
    }
    private static void checkToolbar(net.minecraft.client.gui.screens.Screen screen) {
        var tabs = screen.children().stream().filter(c -> c instanceof HudMenuBar.HudTabButton).map(c -> (HudMenuBar.HudTabButton)c).toList();
        float scale = HudMenuBar.scale(screen.width);
        check(tabs.size() == MenuTab.ORDER.size() && tabs.stream().allMatch(b -> b.active && b.visible
                && b.getY() == Math.round((b.getMessage().getString().equals(MenuTab.POLITICS.label() + " 메뉴") ? 6 : 35) * scale / 2)
                && b.getBottom() < HudMenuBar.height(screen.width)), "Common navigation stays usable below the resource strip");
        check(tabs.getLast().getRight() < HudMenuBar.dockWidth(screen.width)
                && HudMenuBar.dockWidth(screen.width) <= screen.width, "Compact original-art toolbar fits the viewport");
        check(HudMenuBar.tensionX(screen.width) == (int)Math.floor(screen.width - 73 * scale / 2)
                && HudMenuBar.tensionX(screen.width) > HudMenuBar.dockWidth(screen.width), "Original tension plate stays at the far right");
        check(tabs.getLast().getRight() <= dev.hoi.client.ui.hud.HudTimeControls.left(screen.width), "The time controls never cover a menu tab");
        String flag = HudMenuBar.flagTooltip("대한민국");
        check(flag.startsWith("대한민국" + dev.hoi.protocol.ProtocolTooltip.DELAYED + "\n") && flag.contains("정치") && flag.contains("외교") && !flag.contains("단축키") && !flag.contains("TOPBAR_"), "The flag tooltip uses TOPBAR_FLAG_DESC without the shortcut line: " + flag);
    }
    private static ScreenMenu fixtureMainMenu(MenuView menu, MenuTab selected, ResearchView research, List<ResearchPayloads.Request> requests) {
        return new ScreenMenu(menu, selected, () -> net.minecraft.client.Minecraft.getInstance().gui.setScreen(
                new ResearchScreen(research, requests::add, tab -> net.minecraft.client.Minecraft.getInstance().gui.setScreen(
                        fixtureMainMenu(menu, tab, research, requests)))));
    }
    private static long manufacturers(MenuView menu, String group) { return menu.manufacturers().stream().filter(m -> m.groups().contains(group)).count(); }
    private static MenuView fixtureMenu() {
        return DiplomacyCountryScreenChecks.menu(new CountryHud(150.0, 119.0, 209.0, 1707.0, 704.314, .36, false, null, fixtureNational(), Map.of("world_tension", new dev.hoi.protocol.hud.HudDetail(List.of(), dev.hoi.client.ui.hud.HudMenuTooltipTest.TENSION_WITHOUT_SOURCE))));
    }
    private static void convoyGauge(ClientGameTestContext context, MenuView menu) {
        context.getInput().resizeWindow(2560,1440);
        context.runOnClient(client -> client.options.guiScale().set(2));
        context.getInput().setCursorPos(2400,1300);
        for (Double ratio : new Double[]{1.0,.5,.0,null}) {
            var n=fixtureNational();
            var national=new CountryHud.NationalIndicators(n.politicalPower(),n.stability(),n.warSupport(),n.factories(),n.energyRatio(),n.fuel(),n.supplies(),n.supplyEfficiency(),n.convoys(),ratio,n.commandPower(),n.rulingPartySupport(),n.manpower(),n.fuelRatio());
            var hud=new CountryHud(150.0,119.0,209.0,1707.0,704.314,.36,false,0L,national);
            band(context, hud);
            context.setScreen(() -> new ScreenMenu(new MenuView(menu.country(),menu.countryName(),menu.date(),menu.speed(),menu.pages(),hud)));
            context.waitTicks(3);
            try {
                gauge(javax.imageio.ImageIO.read(context.takeScreenshot("hoi-convoy-efficiency-"+(ratio==null?"unknown":(int)(ratio*100))+"-gui2").toFile()),hud,"convoys",ratio);
            } catch(java.io.IOException failure) { throw new AssertionError(failure); }
        }
        band(context, menu.hud());
        context.waitTicks(3);
    }
    private static void fuelGauge(ClientGameTestContext context, MenuView menu) {
        context.getInput().resizeWindow(2560,1440);
        context.runOnClient(client -> client.options.guiScale().set(2));
        context.getInput().setCursorPos(2400,1300);
        for (double ratio : new double[]{1,.5,0}) {
            var n=fixtureNational();
            var national=new CountryHud.NationalIndicators(n.politicalPower(),n.stability(),n.warSupport(),n.factories(),n.energyRatio(),n.fuel(),n.supplies(),n.supplyEfficiency(),n.convoys(),n.transportEfficiency(),n.commandPower(),n.rulingPartySupport(),n.manpower(),ratio,ratio>.5?100.0:-100.0,5.0);
            var hud=new CountryHud(150.0,119.0,209.0,1707.0,704.314,.36,false,0L,national);
            band(context, hud);
            context.setScreen(() -> new ScreenMenu(new MenuView(menu.country(),menu.countryName(),menu.date(),menu.speed(),menu.pages(),hud)));
            context.getInput().setCursorPos(2400,1300);context.waitTicks(3);
            check(HudMenuBar.indicators(hud).stream().filter(i->i.icon().equals("fuel")).findFirst().orElseThrow().value().equals(ratio>=1?"가득 참":"5 일"),"Full fuel overrides day estimates with the TFR full label");
            try {
                var image=javax.imageio.ImageIO.read(context.takeScreenshot("hoi-fuel-stock-"+(int)(ratio*100)+"-gui2").toFile());
                var items=HudMenuBar.indicators(hud);
                int left=HudMenuBar.statsLeft(1280)+items.stream().takeWhile(i->!i.icon().equals("fuel")).mapToInt(HudMenuBar.HudIndicator::width).sum()+15;
                int width=items.stream().filter(i->i.icon().equals("fuel")).findFirst().orElseThrow().width()-18;
                gauge(image,hud,"fuel",ratio);
                int tint=ratio>.5?0x009F03:0xFF3232,colored=0;
                for(int y=2;y<20;y++)for(int x=left*2;x<(left+width)*2;x++)if((image.getRGB(x,y)&0xFFFFFF)==tint)colored++;
                check(colored>0,"Fuel day text uses the exact original TFR colour");
            } catch(java.io.IOException failure) { throw new AssertionError(failure); }
        }
        band(context, menu.hud());
        context.waitTicks(3);
    }
    private static void gauge(java.awt.image.BufferedImage image,CountryHud hud,String icon,Double ratio) {
        var items=HudMenuBar.indicators(hud);
        int left=2*(HudMenuBar.statsLeft(1280)+items.stream().takeWhile(i->!i.icon().equals(icon)).mapToInt(HudMenuBar.HudIndicator::width).sum()+15);
        int width=2*(items.stream().filter(i->i.icon().equals(icon)).findFirst().orElseThrow().width()-18),top=2*HudMenuBar.STATS_TOP+16,green=0,red=0;
        for(int x=left;x<left+width;x++) {
            var color=new java.awt.Color(image.getRGB(x,top+4));
            if(color.getGreen()>color.getRed())green++;
            if(color.getRed()>color.getGreen())red++;
        }
        if(ratio==null) {check(red==0,"The "+icon+" cell shows no empty gauge before the server sent its ratio");return;}
        int filled=Math.round(width*(float)(double)ratio);
        check(green==filled&&red==width-filled,"The "+icon+" gauge fills the original green row over the red one at "+ratio+": "+green+"+"+red+" of "+width);
        if(filled==width) {
            var end=new java.awt.Color(image.getRGB(left+width-1,top+4));
            check(Math.abs(end.getRed()-0x5A)<=3&&Math.abs(end.getGreen()-0x80)<=3&&Math.abs(end.getBlue()-0x5A)<=3,"The filled end carries the original bright column: "+end);
        }
        for(int x:new int[]{left,left+width-1})for(int y:new int[]{top,top+7}) {
            var corner=new java.awt.Color(image.getRGB(x,y));
            check(Math.max(corner.getRed(),Math.max(corner.getGreen(),corner.getBlue()))<40,"The cell shows through the gauge corner at "+x+","+y+": "+corner);
        }
    }
    private static void band(ClientGameTestContext context, CountryHud hud) {
        context.runOnClient(client -> ClientCampaignHud.accept(HudPayloads.State.of("KOR", hud)));
    }
    private static void checkHudBody(net.minecraft.client.gui.Font font, String key, List<net.minecraft.util.FormattedCharSequence> body, String shown) {
        check(body.stream().allMatch(line -> font.width(line) + 2 * dev.hoi.client.ui.tooltip.Tooltips.PADDING <= dev.hoi.client.ui.tooltip.Tooltips.MAX_WIDTH), "HUD tooltip keeps the common maximum width: " + key);
        long expected = shown.strip().lines().filter(dev.hoi.client.ui.tooltip.TooltipText::blank).count();
        check(body.stream().filter(line -> line == net.minecraft.util.FormattedCharSequence.EMPTY).count() == expected, "Original HUD paragraph breaks survive rendering: " + key);
        var last = new StringBuilder();
        body.getLast().accept((index, style, character) -> { last.appendCodePoint(character); return true; });
        check(shown.replaceAll("§.|£\\w+(?:\\|\\d+\\.?)?|\\s", "").endsWith(last.toString().replaceAll("[\\s\\uE000-\\uF8FF]", "")), "HUD tooltip ends with the expected paragraph: " + key + " / " + last);
    }
    private static void hudHover(ClientGameTestContext context, MenuView menu) {
        context.runOnClient(client->{
            var rows=List.of(new dev.hoi.protocol.hud.HudDetail.Row("증감", "+0.125", dev.hoi.protocol.hud.HudDetail.Tone.GOOD),new dev.hoi.protocol.hud.HudDetail.Row("---", "", dev.hoi.protocol.hud.HudDetail.Tone.NORMAL),new dev.hoi.protocol.hud.HudDetail.Row("영점", "0.00", dev.hoi.protocol.hud.HudDetail.Tone.NORMAL),new dev.hoi.protocol.hud.HudDetail.Row("---", "", dev.hoi.protocol.hud.HudDetail.Tone.NORMAL));
            var source=new dev.hoi.protocol.hud.HudDetail(List.of(),"§a+0.125\n§a---\n0.00");
            for(var detail:List.of(new dev.hoi.protocol.hud.HudDetail(rows),source)) {
                var hud=new CountryHud(0.0,0.0,0.0,null,null,null,false,0L,null,Map.of("political_power",detail));
                var indicator=new HudMenuBar.HudIndicator("political_power","정치력",0.0,HudMenuBar.HudFormat.NUMBER);
                var body=dev.hoi.client.ui.hud.HudTooltip.body(UiNativeFont.TOOLTIP.font(),1280,hud,indicator);
                var text=new StringBuilder();
                for(var line:body)line.accept((index,style,character)->{
                    text.appendCodePoint(character);
                    if(detail==source)check(style.getColor()!=null&&style.getColor().getValue()==dev.hoi.client.ui.tooltip.Tooltips.GOOD,"Source color survives the separator paragraph");
                    return true;
                });
                check(text.toString().contains("+0.125")&&text.toString().contains("0.00")&&!text.toString().contains("---"),"HUD retains issued precision, sign and zero rows");
                check(body.stream().anyMatch(line->line==net.minecraft.util.FormattedCharSequence.EMPTY),"HUD separator becomes a blank line");
                check(body.getFirst()!=net.minecraft.util.FormattedCharSequence.EMPTY&&body.getLast()!=net.minecraft.util.FormattedCharSequence.EMPTY,"HUD trims outer blank lines");
            }
        });
        var issued=new MenuView(menu.country(),menu.countryName(),menu.date(),menu.speed(),menu.pages(),dev.hoi.client.screen.industry.IndustryScreenChecks.tankFixture("tank-empty-fixture.json").hud());
        band(context, issued.hud());
        context.getInput().resizeWindow(2560,1440);
        context.runOnClient(client->client.options.guiScale().set(2));
        context.setScreen(()->new ScreenMenu(issued));context.waitTicks(3);
        context.runOnClient(client->{
            var indicator=HudMenuBar.indicators(issued.hud()).stream().filter(i->i.icon().equals("fuel")).findFirst().orElseThrow();
            var body=dev.hoi.client.ui.hud.HudTooltip.body(UiNativeFont.TOOLTIP.font(),1280,issued.hud(),indicator);
            var rows=new ArrayList<String>();
            for(var line:body) {
                var text=new StringBuilder();
                line.accept((index,style,character)->{text.appendCodePoint(character);return true;});
                rows.add(text.toString());
            }
            check(rows.getFirst().startsWith("현재 연료:"),"Fuel starts with content after trimming the outer blank line");
            check(rows.stream().filter(String::isEmpty).count()==7,"Fuel preserves all seven internal paragraph breaks");
        });
        try (var stream = ResearchScreenTest.class.getResourceAsStream("/hud-source-fixture.json")) {
            if (stream == null) throw new AssertionError("Missing source HUD fixture");
            var original = new com.google.gson.Gson().fromJson(new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8), CountryHud.class);
            context.runOnClient(client -> {
                var debt = dev.hoi.client.ui.tooltip.TooltipKeywordIcons.decorateLines(net.minecraft.network.chat.Component.literal("GDP 대비 부채: +4.52%"), false);
                check(debt.getString().equals("GDP 대비 부채: +4.52%"), "Original debt row never inherits a keyword icon");
                check(dev.hoi.client.ui.tooltip.TooltipKeywordIcons.decorateLines(net.minecraft.network.chat.Component.literal("GDP 대비 부채: +4.52%")).getString().equals("GDP 대비 부채: +4.52%"), "A non-stat debt row receives no inferred icon in other tooltips either");
                var inflation = dev.hoi.client.ui.tooltip.TooltipKeywordIcons.decorateLines(net.minecraft.network.chat.Component.literal("£inflation 인플레이션: -0.95%"), false);
                check(!inflation.getString().contains("£") && inflation.getString().codePoints().anyMatch(c -> c >= 0xe000 && c <= 0xf8ff), "Original inflation token renders its actual icon");
                String refinery = dev.hoi.client.ui.tooltip.TooltipKeywordIcons.decorateLines(net.minecraft.network.chat.Component.literal("합성 정제소의 자원 생산량 변동치: +2£resources_strip|1."), false).getString();
                check(!refinery.contains("£") && !refinery.endsWith(".") && refinery.codePoints().anyMatch(c -> c >= 0xe000 && c <= 0xf8ff), "A framed texticon consumes the period after its frame number like the original: " + refinery);
                String particle = dev.hoi.client.ui.tooltip.TooltipKeywordIcons.decorateLines(net.minecraft.network.chat.Component.literal("£resources_strip|1(으)로부터, £resources_strip|2, 끝."), false).getString();
                check(particle.contains("(으)로부터, ") && particle.endsWith(", 끝.") && !particle.contains("£"), "Other characters after a framed texticon stay visible: " + particle);
            });
            var sourceMenu = new MenuView(menu.country(),menu.countryName(),menu.date(),menu.speed(),menu.pages(),original);
            band(context, original);
            context.setScreen(() -> new ScreenMenu(sourceMenu)); context.waitTicks(3);
            for (String key : List.of("political_power","stability","war_support","manpower","factories","fuel","supplies","convoys","command_power","army_experience","navy_experience","air_experience","party_support","nuclear","gdp","debt")) {
                context.runOnClient(client -> {
                    var indicator = HudMenuBar.indicators(original).stream().filter(i -> i.icon().equals(key)).findFirst().orElseThrow();
                    var body = dev.hoi.client.ui.hud.HudTooltip.body(UiNativeFont.TOOLTIP.font(),1280,original,indicator);
                    checkHudBody(UiNativeFont.TOOLTIP.font(), key, body, dev.hoi.client.ui.tooltip.TooltipDelay.summary(original.details().get(key).sourceText()));
                });
                int point=HudMenuBar.statsLeft(1280)+HudMenuBar.indicators(original).stream().takeWhile(i->!i.icon().equals(key)).mapToInt(HudMenuBar.HudIndicator::width).sum()+20;
                if (List.of("gdp", "debt").contains(key)) point += Math.max(0, HudMenuBar.statsRight(1280) - HudMenuBar.statsLeft(1280) - HudMenuBar.indicators(original).stream().mapToInt(HudMenuBar.HudIndicator::width).sum() - 3);
                context.getInput().setCursorPos(point*2,12); context.waitTicks(3);
                context.takeScreenshot("hoi-source-"+key+"-tooltip-first-gui2");
                context.waitTicks(25);
                context.runOnClient(client -> {
                    var indicator = HudMenuBar.indicators(original).stream().filter(i -> i.icon().equals(key)).findFirst().orElseThrow();
                    var body = dev.hoi.client.ui.hud.HudTooltip.body(UiNativeFont.TOOLTIP.font(),1280,original,indicator);
                    checkHudBody(UiNativeFont.TOOLTIP.font(), key, body, dev.hoi.client.ui.tooltip.TooltipDelay.full(original.details().get(key).sourceText()));
                    var text = new StringBuilder();
                    boolean[] white = {false}, gold = {false}, icon = {false};
                    for (var line : body) line.accept((index,style,character) -> {
                        text.appendCodePoint(character);
                        int color = style.getColor() == null ? 0 : style.getColor().getValue();
                        white[0] |= color == 0xFFFFFF; gold[0] |= color == dev.hoi.client.ui.tooltip.Tooltips.GOLD;
                        icon[0] |= character >= 0xe000 && character <= 0xf8ff;
                        return true;
                    });
                    check(!text.toString().contains("§")&&!text.toString().contains("£")&&!text.toString().contains("---"),"Source formatting is rendered, never printed: " + key);
                    check(white[0] && (gold[0] || key.equals("party_support")),"Source descriptions stay white with gold highlights: " + key);
                    if (original.details().get(key).sourceText().contains("£pol_idea")) check(icon[0],"Yellow political icon is rendered: " + key);
                });
                context.takeScreenshot("hoi-source-"+key+"-tooltip-gui2");
            }
            dev.hoi.client.ui.hud.HudTooltipTest.run(context, sourceMenu);
            band(context, issued.hud());
            context.setScreen(() -> new ScreenMenu(issued)); context.waitTicks(3);
        } catch (java.io.IOException failure) { throw new AssertionError(failure); }
        int fuel=HudMenuBar.statsLeft(1280)+HudMenuBar.indicators(issued.hud()).stream().takeWhile(i->!i.icon().equals("fuel")).mapToInt(HudMenuBar.HudIndicator::width).sum()+20;
        context.getInput().setCursorPos(fuel*2,12);context.waitTicks(5);
        context.takeScreenshot("hoi-fuel-tooltip-hover-gui2");
        context.runOnClient(client->{
            var indicator=HudMenuBar.indicators(issued.hud()).stream().filter(i->i.icon().equals("supplies")).findFirst().orElseThrow();
            var body=dev.hoi.client.ui.hud.HudTooltip.body(UiNativeFont.TOOLTIP.font(),1280,issued.hud(),indicator);
            check(body.stream().filter(line->line==net.minecraft.util.FormattedCharSequence.EMPTY).count()==4,"Logistics renders all four paragraph breaks");
            body.getLast().accept((index,style,character)->{
                check(style.getColor()!=null&&style.getColor().getValue()==0xFFFFFF,"Logistics description is white like the source tooltip");
                return true;
            });
        });
        int supply=HudMenuBar.statsLeft(1280)+HudMenuBar.indicators(issued.hud()).stream().takeWhile(i->!i.icon().equals("supplies")).mapToInt(HudMenuBar.HudIndicator::width).sum()+20;
        context.getInput().setCursorPos(supply*2,12);context.waitTicks(5);
        context.takeScreenshot("hoi-supply-tooltip-spacing-gui2");
        context.getInput().setCursorPos((HudMenuBar.tensionX(1280)+15)*2,20);context.waitTicks(5);
        context.takeScreenshot("hoi-tension-tooltip-hover-gui2");
        context.getInput().setCursorPos(2200,1100);context.waitTicks(5);
        context.takeScreenshot("hoi-hud-tooltip-pointer-outside-gui2");
        band(context, menu.hud());
    }
    private static CountryHud.NationalIndicators fixtureNational() {
        return new CountryHud.NationalIndicators(1350.75, .62, .48, 45L, .85, 894_920.0, 580.0, .72, 10000L, .95, 150.75, .36, 280_900L, .27);
    }
    private static final List<String> ARMOR = List.of("2세대 주력전차", "기초 경전차 차체", "3세대 주력전차", "개선된 경전차 차체", "4세대 주력전차", "미래식 보호장갑", "5세대 주력전차", "구버전 기갑 설계",
            "기초 엔진", "개선된 엔진", "날개안정분리철갑탄", "발전된 엔진", "전자전 체계", "현대식 엔진", "기초 보호장갑", "수륙양용 장치");
    private static ResearchView fixtureResearch() {
        var technologies = new ArrayList<ResearchView.Tech>();
        technologies.add(new ResearchView.Tech("hoi:infantry/modern_small_arms_1", "INFANTRY", "냉전 이후 보병장비", 2000, 1, 100, 0, 1,
                List.of(), List.of("일반 보병 / 대인 공격: +5%"), List.of("K1 기관단총"), ResearchView.Status.AVAILABLE));
        technologies.add(new ResearchView.Tech("hoi:test/active", "INFANTRY", "분대자동화기", 2006, 2, 160, 63, 1.25,
                List.of("hoi:infantry/modern_small_arms_1"), List.of(), List.of(), ResearchView.Status.ACTIVE));
        for (int i = 0; i < 16; i++) technologies.add(new ResearchView.Tech("hoi:test/armor_" + i, "ARMOR", ARMOR.get(i),
                new int[]{1980,2018,2020,2022,2024,2028,2032}[i % 7], 1, 180, 0, 1,
                List.of(), List.of(), List.of(), ResearchView.Status.LOCKED));
        return new ResearchView("ui-test", 17, "KOR", "대한민국", 72, "2020년 1월 1일 00시", "PAUSED",
                java.util.stream.IntStream.range(0, 5).mapToObj(i -> new ResearchView.Slot(i, i == 1 ? "hoi:test/active" : "", i == 0 ? 12 : 0)).toList(), technologies, "",
                new CountryHud(150.0, 119.0, 209.0, 1707.0, 704.314, .36, true, 0L, fixtureNational()));
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    static void powerBalance(ClientGameTestContext context, MenuView menu) {
        context.getInput().resizeWindow(2560, 1440); context.waitTicks(3);
        var balance = new MenuView.Balance("KOR_bop_lee_victory_balance", "§P이재명§!의 자아", "§s이재명의 신념성§!", "§P이재명의 실용성§!", "bop/kor_bop_lee_leftwing", "bop/kor_bop_lee_rightwing", .33,
                List.of(new MenuView.Entry("§s이재명의 신념성§! 절대적", "-100% ~ -90%", "", -1), new MenuView.Entry("§s이재명의 신념성§! 강세", "-90% ~ -60%", "", -.9), new MenuView.Entry("§s이재명의 신념성§! 우세", "-60% ~ -30%", "", -.6),
                        new MenuView.Entry("§s이재명의 신념성§! 약우세", "-30% ~ -10%", "", -.3), new MenuView.Entry("균형적", "-10% ~ 10%", "", -.1), new MenuView.Entry("§P이재명의 실용성§! 약우세", "10% ~ 30%", "", .1),
                        new MenuView.Entry("§P이재명의 실용성§! 우세", "30% ~ 60%", "", .3), new MenuView.Entry("§P이재명의 실용성§! 강세", "60% ~ 90%", "", .6), new MenuView.Entry("§P이재명의 실용성§! 절대적", "90% ~ 100%", "", .9)),
                "KOR_lee_victory_bop_category");
        var balanceRequests = new ArrayList<dev.hoi.protocol.decision.DecisionPayloads.Request>();
        dev.hoi.client.screen.decision.DecisionBalanceWindow.requestObserver = balanceRequests::add;
        context.setScreen(() -> new ScreenMenu(new MenuView(menu.country(), menu.countryName(), menu.date(), menu.speed(), menu.pages(), menu.hud(), menu.manufacturers(), balance)));
        click(context, "권력의 균형"); context.waitTicks(2);
        check(balanceRequests.size() == 1 && balanceRequests.getFirst().action() == dev.hoi.protocol.decision.DecisionPayloads.Action.OPEN
                && balanceRequests.getFirst().id().equals("politics:KOR_lee_victory_bop_category"), "The politics tab asks once for its balance category and its windows");
        var balanceRows = new ArrayList<dev.hoi.protocol.decision.DecisionPayloads.Row>();
        String[][] decisions = {{"§P실용§! 민생 현안 우선","40"},{"§P실용§! 개혁 속도 조절","0"},{"§P실용§! 재계와 실무 협의","0"},{"§s신념§! 기본사회 원칙 재확인","40"},{"§s신념§! 기득권과 정면충돌","0"},{"§s신념§! 개혁 재원 선투입","0"}};
        for (int i = 0; i < decisions.length; i++) balanceRows.add(new dev.hoi.protocol.decision.DecisionPayloads.Row("KOR_bop_decision_" + i, "KOR_lee_victory_bop_category", "", "",
                decisions[i][0], "", "GFX_decision_unknown", Double.parseDouble(decisions[i][1]), 0, "", true, "", "", "", null));
        var balanceView = new dev.hoi.protocol.decision.DecisionPayloads.View(menu.country(), java.util.UUID.randomUUID().toString(), 1, "", 0, balanceRows.size(), menu.hud(), balanceRows, List.of(), 1);
        context.runOnClient(c -> check(((ScreenMenu)c.gui.screen()).decisionResponse(dev.hoi.protocol.decision.DecisionPayloads.Response.of(balanceRequests.getFirst().token(), balanceView)), "The balance window accepts its category response"));
        context.runOnClient(c -> check(!((ScreenMenu)c.gui.screen()).decisionResponse(dev.hoi.protocol.decision.DecisionPayloads.Response.of(java.util.UUID.randomUUID().toString(), balanceView)), "Responses for other tokens stay with their own screen"));
        context.waitTicks(2); context.takeScreenshot("hoi-politics-power-balance-gui2");
        context.runOnClient(c -> {
            var screen = (ScreenMenu)c.gui.screen(); var at = screen.balanceFrame(); var window = screen.balanceWindow();
            check(window.rows().size() == decisions.length, "Every category decision is listed");
            check(window.tooltip(at.x(13 + 200), at.y(215 + 20)).contains("민생 현안 우선"), "Decision rows show their tooltip");
            check(window.tooltip(at.x(95 + 180), at.y(125 + 8)).contains("의 자아"), "The bar keeps the BOP_TOOLTIP text");
            screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(at.x(13 + 485), at.y(215 + 20), new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
            check(balanceRequests.getLast().action() == dev.hoi.protocol.decision.DecisionPayloads.Action.TAKE && balanceRequests.getLast().id().equals("KOR_bop_decision_0"), "The select button takes the decision");
            screen.mouseScrolled(at.x(200), at.y(400), 0, -1);
        });
        context.waitTicks(1); context.takeScreenshot("hoi-politics-power-balance-scrolled-gui2");
        dev.hoi.client.screen.decision.DecisionBalanceWindow.requestObserver = null;
    }
}
