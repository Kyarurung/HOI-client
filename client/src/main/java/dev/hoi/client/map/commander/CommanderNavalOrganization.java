package dev.hoi.client.map.commander;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.screen.commander.CommanderConfirmation;
import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.protocol.commander.CommanderHudPayloads.Card;
import dev.hoi.protocol.commander.CommanderHudPayloads.Member;
import dev.hoi.protocol.commander.CommanderHudPayloads.Mode;
import java.util.*;

final class CommanderNavalOrganization {
    private CommanderNavalOrganization() {}
    static void tool(String tool, List<Member> forces) {
        var ships = ships(forces);
        switch (tool) {
            case "CREATE" -> {
                if (ships.isEmpty()) CommanderShipTransferWindow.open(forces.getFirst());
                else send("NAVAL_TB/CREATE", "", forces, ships);
            }
            case "SELECT_HALF" -> half(forces.getFirst());
            case "RESERVE" -> reserve(forces, ships);
            case "DELETE" -> delete(forces);
            default -> send("NAVAL_TB/" + tool, "", forces, List.of());
        }
    }
    static String reserveTooltip(String tooltip, List<Member> forces) {
        return ships(forces).isEmpty() ? tooltip : tooltip.replace(text("SET_TASK_FORCES_AS_RESERVE_FLEET"), text("SET_SHIPS_AS_RESERVE_FLEET"));
    }
    static String createFleetTooltip() {
        return text((CommanderPanels.navalForces().isEmpty() ? "CANNOT_" : "") + "CREATE_FLEET_FROM_SELECTED_TASK_FORCES");
    }
    static void createFleet() {
        var forces = CommanderPanels.navalForces();
        if (!forces.isEmpty()) send("FLEET/CREATE", "", forces, List.of());
    }
    static void disband(Card fleet) {
        CommanderConfirmation.ask(text("CONFIRM_DISBAND_FLEET_TITLE"), text("CONFIRM_DISBAND_FLEET_DESC").replace("$NAME|H$", name(fleet.name())),
                () -> send("FLEET/DISBAND", fleet.id(), List.of(), List.of()));
    }
    static void move(Card fleet) {
        var forces = CommanderPanels.navalForces();
        if (forces.isEmpty() || fleet.panel() == null) return;
        var ships = ships(forces);
        if (fleet.role() == Mode.NAVY_HQ) {
            if (CommanderAvailability.allow("NAVAL_TB/RESERVE")) reserve(forces, ships);
        } else if (!ships.isEmpty() || !ids(fleet.panel().members()).containsAll(ids(forces)))
            reassign("REASSIGN_ALL_TASKFORCES", "$FLEETS|H$", emptied(fleet.id(), forces, ships), fleet.name(), () -> send("FLEET/MOVE", fleet.id(), forces, ships));
    }
    static void join(Member target) {
        var forces = CommanderPanels.navalForces().stream().filter(force -> !force.id().equals(target.id())).toList();
        if (forces.isEmpty()) return;
        var ships = ships(forces);
        var emptied = whole(forces, ships) ? forces.stream().map(Member::name).toList() : List.<String>of();
        reassign("REASSIGN_ALL_SHIPS", "$TASKFORCES|H$", emptied, target.name(), () -> send("NAVAL_TB/JOIN", target.id(), forces, ships));
    }
    static CommanderPanels.Hit badge(float x, float y, float w, float h, String tip, Runnable select, Runnable order, String icon) {
        return new CommanderPanels.Hit(x, y, w, h, tip, select, (button, twice) -> {
            if (button == InputConstants.MOUSE_BUTTON_RIGHT) order.run();
            else if (button == InputConstants.MOUSE_BUTTON_LEFT) {
                AudioUiSounds.play("ui.fleet.select");
                select.run();
            }
        }, "", icon);
    }
    private static void half(Member force) {
        if (!force.id().equals(CommanderPanels.expandedForce())) CommanderPanels.selectForces(List.of(force.id()));
        CommanderShipRows.track(force.id(), CommanderPanels.shipCount(force));
        CommanderShipRows.half();
    }
    private static void reserve(List<Member> forces, List<String> ships) {
        reassign("REASSIGN_ALL_TASKFORCES", "$FLEETS|H$", emptied("", forces, ships), text("TASK_FORCE_IS_RESERVE_FLEET"), () -> send("NAVAL_TB/RESERVE", "", forces, ships));
    }
    private static void delete(List<Member> forces) {
        boolean one = forces.size() == 1;
        String name = one ? forces.getFirst().name() : text("CONFIRM_DIALOG_MULTI_TASK_FORCES").replace("$NUM|Y$", "§Y" + forces.size() + "§!");
        CommanderConfirmation.ask(text(one ? "CONFIRMDELETE_TASK_FORCE" : "CONFIRMDELETE_TASK_FORCES"),
                text("CONFIRMDELETETEXT_NAVYDESC") + "\n\n" + text("CONFIRMDELETETEXT_NAVY").replace("$NAME$", name),
                () -> send("NAVAL_TB/DELETE", "", forces, List.of()));
    }
    private static void reassign(String key, String placeholder, List<String> emptied, String target, Runnable order) {
        if (emptied.isEmpty()) {
            order.run();
            return;
        }
        String names = emptied.stream().map(CommanderNavalOrganization::name).collect(java.util.stream.Collectors.joining(", "));
        CommanderConfirmation.ask(text(key + "_HEADER"), text(key + "_TEXT").replace(placeholder, names).replace("$PARENT|H$", name(target)), order);
    }
    private static List<String> emptied(String target, List<Member> forces, List<String> ships) {
        var view = CommanderHud.view();
        if (view == null || !whole(forces, ships)) return List.of();
        var moved = ids(forces);
        return view.cards().stream().filter(card -> card.role() == Mode.NAVY_FLEET && !card.id().equals(target) && card.panel() != null && card.panel().total() > 0
                && card.panel().members().stream().filter(member -> moved.contains(member.id())).count() == card.panel().total()).map(Card::name).toList();
    }
    private static boolean whole(List<Member> forces, List<String> ships) {
        return ships.isEmpty() || ships.size() == CommanderPanels.shipCount(forces.getFirst());
    }
    private static List<String> ships(List<Member> forces) {
        return forces.size() == 1 && forces.getFirst().id().equals(CommanderShipRows.force()) ? CommanderShipRows.selection() : List.of();
    }
    private static Set<String> ids(List<Member> forces) {
        return forces.stream().map(Member::id).collect(java.util.stream.Collectors.toSet());
    }
    static boolean send(String action, String target, List<Member> forces, List<String> ships) {
        var values = new ArrayList<String>();
        if (!target.isEmpty()) values.add("to/" + target);
        forces.forEach(force -> values.add(force.id()));
        ships.forEach(ship -> values.add("ship/" + ship));
        return CommanderOrders.send(action, values, List.of());
    }
    private static String name(String value) { return "§H" + value + "§!"; }
    private static String text(String key) { return UiCommandLabels.text(key, ""); }
}
