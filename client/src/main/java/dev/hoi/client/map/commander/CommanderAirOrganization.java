package dev.hoi.client.map.commander;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.map.commander.CommanderPanels.Hit;
import dev.hoi.client.screen.commander.CommanderConfirmation;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.protocol.ProtocolTooltip;
import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public final class CommanderAirOrganization {
    private static String creation = "";
    public static final List<String> POLICIES = List.of("OBSOLETE_ONLY", "ANY", "ONLY_NEW", "ONLY_SAME");
    private CommanderAirOrganization() {}
    static void tools(GuiGraphicsExtractor g, List<Hit> out, List<Member> wings, int left) {
        long groups = wings.stream().map(wing -> wing.data() == null || wing.data().air() == null ? "" : wing.data().air().airGroup()).filter(group -> !group.isEmpty()).distinct().count();
        tool(g, out, "DISBAND", "nv_btn_delete", "AIRWING_DISBAND", "", true, 9, () -> disband(wings));
        tool(g, out, "GROUP_CREATE", "add_to_air_group", "CREATE_AIR_GROUP", "AIRWING_NEED_ONE_SELECTED", true, left, () -> order("GROUP_CREATE", wings));
        tool(g, out, "SPLIT", "nv_btn_split_in_half", "AIRWING_SPLIT", "AIRWING_SPLIT_BLOCKED", true, left + 30, () -> order("SPLIT", wings));
        tool(g, out, "MERGE", "consolidate", "AIRWING_MERGE", "AIRWING_MERGE_BLOCKED", wings.size() > 1, left + 60, () -> order("MERGE", wings));
        tool(g, out, "GROUP_MERGE", "nv_btn_merge", "AIRWING_MERGE_GROUPS", "AIRWING_MERGE_GROUPS_BLOCKED", groups > 1, left + 90, () -> order("GROUP_MERGE", wings));
        tool(g, out, "GROUP_REMOVE", "uv_btn_unassign", "REMOVE_FROM_AIR_GROUP", "AIRWING_NEED_ONE_GROUPED_SELECTED", groups > 0, 567, () -> order("GROUP_REMOVE", wings));
        policy(g, out, wings);
    }
    static void create(GuiGraphicsExtractor g, List<Hit> out, AirBase base, boolean volunteers, int x, int y) {
        boolean open = base != null && !volunteers && CommanderAvailability.allow("AIR_TB/CREATE");
        String tip = text("ADD_NEW_AIRWING");
        CommanderPanels.nativeButton(g, out, "air_base_create_new_btn", x, y, 31, 31, open ? tip : CommanderAvailability.explain(tip, text(volunteers ? "ADD_NEW_AIRWING_VOLUNTEER_BASE" : "AIRWING_NEW_BLOCKED")),
                () -> {
                    if (!open) return;
                    creation = base.id();
                    CommanderHud.open(new Open(Mode.AIR_CREATE, creation));
                }, !open);
        if (open) UiAssets.drawExact(g, "commander/commands/air_base_create_new_glow/frame_0", x, y + 1, 30.4f, 30.4f);
    }
    public static boolean create(List<String> rows) {
        var values = new ArrayList<>(List.of("base/" + creation));
        values.addAll(rows);
        return CommanderOrders.send("AIR_TB/CREATE", values, List.of());
    }
    static void ace(GuiGraphicsExtractor g, List<Hit> out, Member wing, int x, int y) {
        var tips = wing.data().tooltips();
        String pilot = tips.getOrDefault("ace", "");
        boolean none = pilot.isEmpty() && tips.containsKey("ace_blocked");
        String art = pilot.isEmpty() ? "commander/commands/ace_none/frame_0" : CommanderAcePortraits.picture(ClientCampaignHud.country(), tips.getOrDefault("ace_pilot", "")), tip = pilot.isEmpty() ? text(none ? "ACE_PILOT_CANT_ASSIGN_NO_ACES" : "ACE_PILOT_ASSIGN_ACE") : pilot + text("ACE_PILOT_UNASSIGN_HOTKEY");
        if (none) UiAssets.drawGrayscale(g, art, x, y, 42, 46);
        else UiAssets.draw(g, art, x, y, 42, 46);
        out.add(new Hit(x, y, 42, 46, tip, () -> {}, (button, twice) -> {
            if (button == InputConstants.MOUSE_BUTTON_LEFT && !none) {
                AudioUiSounds.play("ui.click");
                CommanderHud.open(new Open(Mode.AIR_ACES, wing.id()));
            } else if (button == InputConstants.MOUSE_BUTTON_RIGHT && !pilot.isEmpty()) {
                AudioUiSounds.play("ui.click");
                CommanderOrders.send("AIR_TB/ACE_REMOVE", List.of("air/" + wing.id()), List.of());
            }
        }, "", "ace_none"));
    }
    static void order(String action, List<Member> wings) {
        if (!wings.isEmpty() && CommanderAvailability.allow("AIR_TB/" + action)) CommanderOrders.send("AIR_TB/" + action, wings.stream().map(Member::id).toList(), List.of());
    }
    static void disbandWing(String id, String name) {
        CommanderConfirmation.ask(text("AIR_DELETE_WING"), text("AIR_DELETE_WING_DESC").replace("$NAME|H$", "§H" + name + "§!"),
                () -> CommanderOrders.send("AIR_TB/DISBAND_WING", List.of("air/" + id), List.of()));
    }
    static String policyTooltip(int policy, boolean mixed, List<Member> wings) {
        String name = POLICIES.get(policy), title = text("AIR_REINFORCE_" + name + "_SHORT");
        if (mixed) title = text("AIR_REINFORCE_" + (policy == 0 ? "OBSOLETE" : name) + "_MIXED").replace("$AIR_REINFORCE_" + name + "_SHORT$", title);
        return ProtocolTooltip.delayed(title + "\n" + rule(policy, wings) + "\n" + text("AIR_REINFORCE_SELECTION"), "\n\n", text("AIR_REINFORCE_DESC"));
    }
    static void rowPolicy(GuiGraphicsExtractor g, List<Hit> out, Member wing, int x, int y, Runnable select) {
        int policy = policy(wing);
        if (policy < 0) return;
        strip(g, policy, x, y, 22, 22);
        out.add(new Hit(x, y, 22, 22, ProtocolTooltip.delayed(rule(policy, List.of(wing)), "\n\n", text("AIR_REINFORCE_DESC")), select, null, "ui.aircraft.select", "wing_prio_strip"));
    }
    static void strip(GuiGraphicsExtractor g, int frame, int x, int y, int w, int h) { strip(g, frame, x, y, w, h, true); }
    public static void strip(GuiGraphicsExtractor g, int frame, int x, int y, int w, int h, boolean offered) {
        String art = "commander/commands/wing_prio_strip/atlas";
        g.blit(offered ? Identifier.parse("hoi:textures/gui/" + art + ".png") : UiAssets.grayscale(art), x, y, x + w, y + h, frame / 8f, (frame + 1) / 8f, 0, 1);
    }
    private static void policy(GuiGraphicsExtractor g, List<Hit> out, List<Member> wings) {
        var policies = wings.stream().map(CommanderAirOrganization::policy).filter(policy -> policy >= 0).toList();
        if (policies.isEmpty()) return;
        int shown = CommanderPanels.mostCommon(policies);
        boolean mixed = policies.stream().distinct().count() > 1;
        UiAssets.draw(g, "commander/commands/nv_btn_base_partial_toggle/frame_" + (mixed ? 1 : 0), 358, 66, 31, 31);
        strip(g, shown + (mixed ? 4 : 0), 359, 68, 29, 30);
        out.add(new Hit(358, 66, 31, 31, policyTooltip(shown, mixed, wings), () -> CommanderPanels.toggleMenu("AIR_POLICY"), null, "ui.click", "naval_tool_AIR_POLICY"));
    }
    private static void tool(GuiGraphicsExtractor g, List<Hit> out, String action, String icon, String key, String blocked, boolean possible, int x, Runnable order) {
        String reason = possible ? CommanderAvailability.reason("AIR_TB/" + action) : text(blocked), tip = text(key);
        if (!reason.isEmpty()) tip = CommanderAvailability.explain(tip, blocked.isEmpty() || reason.startsWith("HOI") ? reason : text(blocked));
        CommanderPanels.nativeButton(g, out, icon, x, 68, 31, 31, tip, reason.isEmpty() ? order : () -> {}, !reason.isEmpty());
    }
    private static void disband(List<Member> wings) {
        if (wings.size() == 1) CommanderConfirmation.ask(text("AIR_DELETE_WING"), text("AIR_DELETE_WING_DESC").replace("$NAME|H$", "§H" + wings.getFirst().name() + "§!"), () -> order("DISBAND", wings));
        else CommanderConfirmation.ask(text("AIR_DELETE_WINGS"), text("AIR_DELETE_WINGS_DESC").replace("$COUNT|H$", "§H" + wings.size() + "§!"), () -> order("DISBAND", wings));
    }
    private static int policy(Member wing) { return wing.data() == null || wing.data().air() == null ? -1 : POLICIES.indexOf(wing.data().air().reinforcementPolicy()); }
    private static String rule(int policy, List<Member> wings) { return text((policy % 2 == 1 && wings.stream().allMatch(CommanderAirBases::rockets) ? "ROCKET" : "AIR") + "_REINFORCE_" + POLICIES.get(policy)); }
    private static String text(String key) { return UiCommandLabels.text(key, ""); }
}
