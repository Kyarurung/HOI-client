package dev.hoi.client.screen.diplomacy;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.map.commander.CommanderAirVolunteersTest;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.protocol.diplomacy.DiplomacyVolunteerPayloads;
import dev.hoi.protocol.diplomacy.DiplomacyVolunteerView;
import dev.hoi.protocol.hud.HudPayloads;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import static com.mojang.blaze3d.platform.InputConstants.*;
import static dev.hoi.protocol.diplomacy.DiplomacyVolunteerPayloads.Operation.*;
import static dev.hoi.protocol.diplomacy.DiplomacyVolunteerPayloads.Status.UPDATED;

public final class DiplomacyVolunteersTest {
    private DiplomacyVolunteersTest() {}
    public static void run(ClientGameTestContext context) {
        try { runWithFixtures(context); }
        catch (IOException failure) { throw new UncheckedIOException("Cannot load authoritative volunteer fixtures", failure); }
        DiplomacyVolunteerRecallTest.run(context);
        CommanderAirVolunteersTest.run(context, DiplomacySourceViews.hud());
    }
    private static void runWithFixtures(ClientGameTestContext context) throws IOException {
        String directory = System.getenv("HOI_VOLUNTEER_PREVIEW");
        if (directory == null || directory.isBlank()) throw new AssertionError("Authoritative volunteer fixtures are required");
        var initial = armies(read(directory, "unselected"));
        var selected = read(directory, "selected");
        var multipleSelected = read(directory, "multiple-selected");
        var air = read(directory, "air-selected");
        var granted = read(directory, "air-granted");
        var loose = read(directory, "unassigned-selected");
        for (int[] size : List.of(new int[]{2560, 1440}, new int[]{1280, 720})) {
            context.getInput().resizeWindow(size[0], size[1]);
            context.runOnClient(client -> client.options.guiScale().set(2));
            int stage = 0;
            for (var view : List.of(initial, selected, multipleSelected, air, granted, loose)) {
                var requests = new ArrayList<DiplomacyVolunteerPayloads.Request>();
                context.runOnClient(client -> ClientCampaignHud.accept(HudPayloads.State.of(view.viewer(), DiplomacySourceViews.hud())));
                context.setScreen(() -> new DiplomacyVolunteers(null, view, requests::add));
                context.getInput().setCursorPos(5, size[1] / 2);
                context.waitTicks(3);
                context.runOnClient(client -> {
                    var screen = (DiplomacyVolunteers)client.gui.screen();
                    check(screen.view().equals(view) && requests.isEmpty(), "Rendering changed authoritative volunteer state");
                    check(screen.canSubmit() == view.submitEnabled(), "Submit permission differs from source quote");
                    check(!screen.allowsMovement(), "Volunteer dialog leaked movement input");
                    var lines = screen.description();
                    check(DiplomacyConfirmation.lineTops(UiNativeFont.HOI_18MBS.font(), lines, 101)[lines.size()] <= 101, "The description must fit above the buttons without shrinking: " + lines.size());
                    for (var child : screen.children()) if (child instanceof AbstractWidget widget)
                        check(widget.getX() >= 0 && widget.getY() >= 0 && widget.getX() + widget.getWidth() <= screen.width
                                && widget.getY() + widget.getHeight() <= screen.height, "Volunteer control escaped viewport");
                    for (String path : List.of("hoi:ui/diplomacy_labels.json", "hoi:textures/gui/diplomacy/volunteers/background.png",
                            "hoi:textures/gui/diplomacy/volunteers/row/frame_0.png", "hoi:textures/gui/diplomacy/volunteers/row/frame_1.png"))
                        check(client.getResourceManager().getResource(Identifier.parse(path)).isPresent(), "Missing source asset: " + path);
                });
                context.takeScreenshot("hoi-diplomacy-volunteers-" + List.of("unselected", "selected", "multiple-selected", "air-selected", "air-granted", "unassigned-selected").get(stage++) + "-" + size[0] + "x" + size[1] + "-gui2");
            }
        }
        context.getInput().resizeWindow(2560, 1440);
        context.runOnClient(client -> check("파병할 수 있는 부대가 없습니다.".equals(DiplomacyConfirmation.labels(client).get("NO_VALID_VOLUNTEERS")), "The original text of an empty list is missing"));
        context.setScreen(() -> new DiplomacyVolunteers(null, empty(initial), request -> {}));
        context.getInput().setCursorPos(5, 720);
        context.waitTicks(3);
        context.takeScreenshot("hoi-diplomacy-volunteers-empty-gui2");
        requests(context, initial, selected, air);
        firstRow(context, initial, loose);
        airBox(context, initial, air, granted);
        cancelRefresh(context, initial);
        context.runOnClient(client -> ClientCampaignHud.accept(HudPayloads.State.HIDDEN));
        context.setScreen(() -> null);
    }
    private static DiplomacyVolunteerView read(String directory, String stage) throws IOException {
        return new DiplomacyVolunteerPayloads.Response(UUID.randomUUID().toString(), DiplomacyVolunteerPayloads.Status.OPEN,
                Files.readString(Path.of(directory, stage + ".json")), "").view();
    }
    private static DiplomacyVolunteerView empty(DiplomacyVolunteerView view) {
        return new DiplomacyVolunteerView(view.session(), view.revision(), view.viewer(), view.target(), view.title(), view.sourceDescription(),
                view.transferText(), List.of(), List.of(), view.summaryText(), view.capText(), view.threatText(),
                view.airEnabled(), view.airSelected(), view.airReason(), view.submitEnabled(), view.submitReason());
    }
    private static DiplomacyVolunteerView armies(DiplomacyVolunteerView view) {
        var rows = new ArrayList<>(view.armies());
        check(rows.size() > 5 && rows.getFirst().color() == null && rows.stream().skip(1).allMatch(row -> row.color() != null), "Every issued army must have its color after the divisions without an army");
        rows.set(1, army(rows.get(1), null, null, "infantry", 1, "mechanized_infantry", 6, "tank", 13));
        rows.set(2, army(rows.get(2), 1, new String[]{"안병석", "kor_ahn_byung_seok_char", "4"}, "mechanized_infantry", 4));
        rows.set(3, army(rows.get(3), null, new String[]{"이두희", "kor_lee_doo_hee_char", "3"}, "airborne", 3, "infantry", 28, "marine", 5,
                "mechanized_infantry", 30, "motorized_infantry", 8, "self_propelled_artillery", 12, "special_forces", 1, "tank", 17));
        rows.set(4, army(rows.get(4), 2, new String[]{"전동진", "kor_jeon_dong_jin_char", "4"}, "marine", 2, "motorized_infantry", 2));
        return new DiplomacyVolunteerView(view.session(), view.revision(), view.viewer(), view.target(), view.title(), view.sourceDescription(),
                view.transferText(), rows, view.selectedArmyKeys(), view.summaryText(), view.capText(), view.threatText(),
                view.airEnabled(), view.airSelected(), view.airReason(), view.submitEnabled(), view.submitReason());
    }
    private static DiplomacyVolunteerView.ArmyRow army(DiplomacyVolunteerView.ArmyRow issued, Integer insignia, String[] commander, Object... types) {
        var units = new ArrayList<DiplomacyVolunteerView.UnitCount>();
        int divisions = 0;
        for (int index = 0; index < types.length; index += 2) {
            units.add(new DiplomacyVolunteerView.UnitCount("unit_hud/" + types[index], types[index + 1].toString()));
            divisions += (Integer)types[index + 1];
        }
        return new DiplomacyVolunteerView.ArmyRow(issued.key(), issued.name(), issued.icon(), Integer.toString(divisions),
                commander == null ? issued.commanderName() : commander[0], commander == null ? issued.commanderPortrait() : "commander/tfrkp/" + commander[1] + "/army",
                commander == null ? issued.commanderSkillText() : commander[2], issued.commanderTooltip(), units, issued.allowed(), issued.reason(), insignia, issued.color());
    }
    private static void cancelRefresh(ClientGameTestContext context, DiplomacyVolunteerView initial) {
        var requests = new ArrayList<DiplomacyVolunteerPayloads.Request>();
        var parent = context.computeOnClient(client -> new DiplomacyCountryScreen(initial.target()));
        context.runOnClient(client -> ClientCampaignHud.accept(HudPayloads.State.of(initial.viewer(), DiplomacySourceViews.hud())));
        context.setScreen(() -> new DiplomacyVolunteers(parent, initial, requests::add));
        context.waitTicks(2);
        context.runOnClient(client -> {
            var screen = (DiplomacyVolunteers)client.gui.screen();
            String previous = parent.token();
            screen.onClose();
            check(client.gui.screen() == parent && !parent.token().equals(previous), "Cancel restored the consumed country session without requesting refresh");
            String refreshed = parent.token();
            screen.onClose();
            check(requests.size() == 1 && requests.getFirst().operation() == CANCEL && parent.token().equals(refreshed), "Repeated cancellation reopened or refreshed twice");
        });
    }
    private static DiplomacyVolunteerView issued(DiplomacyVolunteerView source, String session, long revision) {
        return new DiplomacyVolunteerView(session, revision, source.viewer(), source.target(), source.title(),
                source.sourceDescription(), source.transferText(), source.armies(), source.selectedArmyKeys(),
                source.summaryText(), source.capText(), source.threatText(), source.airEnabled(), source.airSelected(),
                source.airReason(), source.submitEnabled(), source.submitReason());
    }
    private static void requests(ClientGameTestContext context, DiplomacyVolunteerView original,
                                 DiplomacyVolunteerView selectedSource, DiplomacyVolunteerView airSource) {
        check(original.selectedArmyKeys().isEmpty(), "Unselected source fixture already contains an army");
        check(!selectedSource.selectedArmyKeys().isEmpty(), "Selected source fixture has no actual army");
        String key = selectedSource.selectedArmyKeys().getFirst();
        var row = original.armies().stream().filter(army -> army.key().equals(key) && army.allowed()).findFirst()
                .orElseThrow(() -> new AssertionError("Selected fixture must identify an issued eligible army"));
        String session = UUID.randomUUID().toString();
        var initial = issued(original, session, 1);
        var selected = issued(selectedSource, session, 2);
        var requests = new ArrayList<DiplomacyVolunteerPayloads.Request>();
        var parent = context.computeOnClient(client -> new Screen(Component.literal(original.title())) {});
        context.runOnClient(client -> ClientCampaignHud.accept(HudPayloads.State.of(initial.viewer(), DiplomacySourceViews.hud())));
        context.setScreen(() -> new DiplomacyVolunteers(parent, initial, requests::add));
        context.waitTicks(3);
        context.runOnClient(client -> {
            var screen = (DiplomacyVolunteers)client.gui.screen();
            var button = button(screen, row.name());
            click(screen, button, MOUSE_BUTTON_RIGHT);
            screen.setFocused(null);
            screen.keyPressed(new KeyEvent(KEY_RETURN, 0, 0));
            check(requests.isEmpty(), "Right click or Enter without a selection changed volunteer state");
            click(screen, button, MOUSE_BUTTON_LEFT);
            screen.select(key); screen.toggleAir(); screen.submit(); screen.onClose();
            check(requests.size() == 1 && requests.getFirst().operation() == SELECT && requests.getFirst().key().equals(key)
                    && requests.getFirst().selected() && requests.getFirst().revision() == 1, "Selection changed or duplicated while pending");
            check(screen.view().selectedArmyKeys().isEmpty() && !screen.canSubmit(), "Local click invented an authoritative selection");
            String token = requests.getFirst().token();
            screen.update(DiplomacyVolunteerPayloads.Response.of(UUID.randomUUID().toString(), UPDATED, selected));
            screen.update(DiplomacyVolunteerPayloads.Response.of(token, UPDATED, issued(selectedSource, UUID.randomUUID().toString(), 20)));
            check(screen.pending() && screen.view().revision() == 1, "Wrong token or session replaced the quote");
            screen.update(DiplomacyVolunteerPayloads.Response.of(token, UPDATED, selected));
            check(!screen.pending() && screen.view().selectedArmyKeys().equals(selected.selectedArmyKeys()), "Matching quote did not apply selection");
            screen.update(initial);
            check(screen.view().revision() == 2, "Older revision replaced the quote");
            screen.select(key);
            check(requests.size() == 2 && !requests.getLast().selected(), "Selected army did not issue deselection");
            screen.update(DiplomacyVolunteerPayloads.Response.of(requests.getLast().token(), UPDATED, issued(original, session, 3)));
            check(screen.view().selectedArmyKeys().isEmpty(), "Server deselection was not applied");
            screen.toggleAir();
            check(requests.getLast().operation() == AIR && requests.getLast().selected(), "Enabled air choice did not request a quote");
            screen.update(DiplomacyVolunteerPayloads.Response.of(requests.getLast().token(), UPDATED, issued(airSource, session, 4)));
            check(screen.view().airSelected(), "Air choice differs from server quote");
            screen.select(key);
            screen.update(DiplomacyVolunteerPayloads.Response.of(requests.getLast().token(), UPDATED, issued(selectedSource, session, 5)));
            int beforeSubmit = requests.size();
            screen.keyPressed(new KeyEvent(KEY_RETURN, 0, 0)); screen.submit();
            if (selectedSource.submitEnabled()) check(requests.size() == beforeSubmit + 1 && requests.getLast().operation() == SUBMIT
                    && requests.getLast().revision() == 5, "Submission did not retain its exact latest quote");
            else {
                check(requests.size() == beforeSubmit, "Disabled volunteer deployment reached transport");
                screen.select(key);
            }
            for (int tick = 0; tick < 210; tick++) screen.tick();
            check(requests.stream().filter(value -> value.operation() == SUBMIT).count() == (selectedSource.submitEnabled() ? 1 : 0), "Timeout replayed a deployment");
            check(requests.stream().filter(value -> value.operation() == OPEN).count() == 1, "Timeout replayed its read-only refresh");
            check(!screen.canSubmit() && !screen.pending(), "Unanswered refresh enabled stale submission");
            screen.keyPressed(new KeyEvent(KEY_ESCAPE, 0, 0));
            screen.onClose();
            check(requests.stream().filter(value -> value.operation() == CANCEL).count() == 1 && client.gui.screen() == parent,
                    "Escape did not return once to its parent");
            screen.update(issued(selectedSource, session, 50));
            check(client.gui.screen() == parent, "Late response reopened a closed volunteer screen");
        });
        context.setScreen(() -> new DiplomacyVolunteers(parent, initial, requests::add));
        context.waitTicks(2);
        double[] point = context.computeOnClient(client -> {
            var screen = (DiplomacyVolunteers)client.gui.screen();
            var button = button(screen, row.name());
            double pixels = client.getWindow().getGuiScale();
            return new double[]{(button.getX() + button.getWidth() * 83.0 / 489) * pixels, (button.getY() + button.getHeight() / 2.0) * pixels};
        });
        context.getInput().setCursorPos(point[0], point[1]); context.waitTicks(10);
        context.takeScreenshot("hoi-diplomacy-volunteers-commander-tooltip-gui2");
        context.getInput().setCursorPos(2500, 1380); context.waitTicks(2);
        context.runOnClient(client -> {
            var screen = (DiplomacyVolunteers)client.gui.screen();
            var button = button(screen, row.name());
            int count = requests.size();
            double scale = button.getWidth() / 489.0;
            int index = initial.armies().indexOf(row);
            double titleX = button.getX() + 20 * scale;
            double titleY = button.getY() - (104 + index * 38) * scale;
            int oldX = button.getX(), oldY = button.getY();
            var titleStart = event(titleX, titleY, MOUSE_BUTTON_RIGHT);
            var titleEnd = event(titleX + 20, titleY + 10, MOUSE_BUTTON_RIGHT);
            screen.mouseClicked(titleStart, false); screen.mouseDragged(titleEnd, 20, 10); screen.mouseReleased(titleEnd);
            check(button(screen, row.name()).getX() == oldX && button(screen, row.name()).getY() == oldY, "Right-button drag moved the volunteer window");
            titleStart = event(titleX, titleY, MOUSE_BUTTON_LEFT);
            titleEnd = event(titleX + 20, titleY + 10, MOUSE_BUTTON_LEFT);
            screen.mouseClicked(titleStart, false); screen.mouseDragged(titleEnd, 20, 10); screen.mouseReleased(titleEnd);
            button = button(screen, row.name());
            check(button.getX() == oldX + 20 && button.getY() == oldY + 10, "Source moveable title did not drag the volunteer window");
            if (initial.armies().size() > 5) {
                double trackX = button.getX() + 501 * scale;
                double trackTop = button.getY() + (20 - index * 38) * scale;
                double trackBottom = button.getY() + (184 - index * 38) * scale;
                var scrollStart = event(trackX, trackTop, MOUSE_BUTTON_LEFT);
                var scrollEnd = event(trackX, trackBottom, MOUSE_BUTTON_LEFT);
                screen.mouseClicked(scrollStart, false); screen.mouseDragged(scrollEnd, 0, trackBottom - trackTop); screen.mouseReleased(scrollEnd);
                check(screen.scrollPosition() > 0, "Volunteer scrollbar drag did not move the list");
                screen.mouseScrolled(button.getX() + 2, button.getY() + 2, 0, 100);
                check(screen.scrollPosition() == 0, "Volunteer scroll wheel did not return to its first army");
                screen.mouseScrolled(button.getX() + 2, button.getY() + 2, 0, -100);
                check(screen.scrollPosition() > 0, "Volunteer army list did not scroll");
                check(screen.children().stream().anyMatch(child -> child instanceof Button entry && entry.getMessage().getString().equals(initial.armies().getLast().name())), "Last army is unreachable");
            }
            check(requests.size() == count, "Tooltip or scroll sent a mutation");
            ClientCampaignHud.accept(HudPayloads.State.HIDDEN);
            screen.submit(); screen.toggleAir(); screen.tick(); screen.update(issued(selectedSource, session, 30));
            check(requests.size() == count && client.gui.screen() == null, "Revoked campaign context retained private controls");
        });
    }
    private static void firstRow(ClientGameTestContext context, DiplomacyVolunteerView off, DiplomacyVolunteerView on) {
        check(on.selectedArmyKeys().equals(List.of(on.armies().getFirst().key())), "The fixture must choose only the divisions without an army");
        var requests = new ArrayList<DiplomacyVolunteerPayloads.Request>();
        for (var view : List.of(off, on)) {
            context.runOnClient(client -> ClientCampaignHud.accept(HudPayloads.State.of(view.viewer(), DiplomacySourceViews.hud())));
            context.setScreen(() -> new DiplomacyVolunteers(null, view, requests::add));
            context.waitTicks(2);
            requests.clear();
            context.runOnClient(client -> {
                var screen = (DiplomacyVolunteers)client.gui.screen();
                var row = view.armies().getFirst();
                click(screen, button(screen, row.name()), MOUSE_BUTTON_RIGHT);
                check(requests.isEmpty(), "Right click chose the divisions without an army");
                click(screen, button(screen, row.name()), MOUSE_BUTTON_LEFT);
                check(requests.size() == 1 && requests.getFirst().operation() == SELECT && requests.getFirst().key().equals(row.key())
                        && requests.getFirst().selected() == (view == off), "The divisions without an army must be chosen and left out like an army");
            });
        }
    }
    private static void airBox(ClientGameTestContext context, DiplomacyVolunteerView off, DiplomacyVolunteerView on, DiplomacyVolunteerView granted) {
        check(off.airEnabled() && !off.airSelected() && on.airEnabled() && on.airSelected() && on.selectedArmyKeys().isEmpty() && on.submitEnabled(), "Planes alone must be an offer");
        check(!granted.airEnabled() && granted.airSelected() && !granted.submitEnabled(), "A given permission must lock the box");
        var requests = new ArrayList<DiplomacyVolunteerPayloads.Request>();
        for (var view : List.of(off, on, granted)) {
            context.runOnClient(client -> ClientCampaignHud.accept(HudPayloads.State.of(view.viewer(), DiplomacySourceViews.hud())));
            context.setScreen(() -> new DiplomacyVolunteers(null, view, requests::add));
            context.waitTicks(2);
            int[] box = context.computeOnClient(client -> {
                var button = button((DiplomacyVolunteers)client.gui.screen(), DiplomacyConfirmation.labels(client).get("AIR_VOLUNTEERS"));
                return new int[]{button.getX(), button.getY(), button.getWidth(), button.getHeight(), (int)client.getWindow().getGuiScale()};
            });
            context.getInput().setCursorPos((box[0] + box[2] * (view == granted ? 3 : .5)) * box[4], (box[1] + box[3] / 2.0) * box[4]);
            context.waitTicks(4);
            context.takeScreenshot("hoi-diplomacy-volunteers-air-tooltip-" + (view == off ? "off" : view == on ? "on" : "granted") + "-gui2");
            context.getInput().setCursorPos(2500, 1380);
            context.waitTicks(2);
            requests.clear();
            context.runOnClient(client -> {
                var screen = (DiplomacyVolunteers)client.gui.screen();
                var button = button(screen, DiplomacyConfirmation.labels(client).get("AIR_VOLUNTEERS"));
                click(screen, button, MOUSE_BUTTON_RIGHT);
                check(requests.isEmpty(), "Right click changed the air choice");
                click(screen, button, MOUSE_BUTTON_LEFT);
                check(requests.size() == (view == granted ? 0 : 1), "The air box must answer only while the permission can be asked for");
                check(view == granted || requests.getFirst().operation() == AIR && requests.getFirst().selected() == (view == off), "The air box asked for the wrong state");
                click(screen, button, MOUSE_BUTTON_LEFT);
                check(requests.size() == (view == granted ? 0 : 1), "A pending air choice was sent twice");
            });
        }
    }
    private static Button button(DiplomacyVolunteers screen, String label) {
        return screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(button -> button.getMessage().getString().equals(label)).findFirst().orElseThrow(() -> new AssertionError("Missing volunteer button: " + label));
    }
    private static void click(DiplomacyVolunteers screen, Button button, int mouseButton) {
        var event = event(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0, mouseButton);
        screen.mouseClicked(event, false); screen.mouseReleased(event);
    }
    private static MouseButtonEvent event(double x, double y, int button) { return new MouseButtonEvent(x, y, new MouseButtonInfo(button, 0)); }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
