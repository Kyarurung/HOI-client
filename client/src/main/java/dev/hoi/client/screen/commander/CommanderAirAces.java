package dev.hoi.client.screen.commander;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.map.commander.CommanderAcePortraits;
import dev.hoi.client.ui.*;
import dev.hoi.protocol.dialog.*;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

public final class CommanderAirAces extends CommanderAirDialog {
    private static final Sheet SHEET = new Sheet(500, 510, -200, -100, 455, 13, List.of(new Pane(10, 60, 460, 437, 470, 105)));
    private static final List<List<String>> GROUPS = List.of(List.of("fighter"), List.of("cas", "naval_bomber", "tactical_bomber"), List.of("strategic_bomber", "interceptor"));
    public CommanderAirAces(DialogView view, Screen parent) { this(view, parent, null); }
    public CommanderAirAces(DialogView view, Screen parent, Consumer<DialogPayloads.Action> sender) { super(view, parent, sender, SHEET); }
    public static boolean matches(DialogView view) { return view.image().equals("air/aces"); }
    private boolean offered(DialogView.Tile pilot) { return view().choices().stream().anyMatch(choice -> choice.id().equals(pilot.section())); }
    private static List<Integer> groups(DialogView.Ace ace) {
        return java.util.stream.IntStream.range(0, GROUPS.size()).filter(group -> GROUPS.get(group).stream().anyMatch(ace.types()::contains)).boxed().toList();
    }
    @Override int rows(int pane) { return view().tiles().size(); }
    @Override void fill() {
        for (int i = 0; i < view().tiles().size(); i++) {
            var pilot = view().tiles().get(i);
            var row = add(0, pilot.section(), pilot.name(), 16, rowY(0, i), 450, 101, () -> submit(pilot.section()));
            row.active = !pending && offered(pilot);
        }
    }
    @Override String paint(GuiGraphicsExtractor g, int mx, int my) {
        frame.tile(g, ART + "tiled_window_w_close/frame_0", 0, 0, 500, 510, 64, UiMenuStyle.TILE);
        text(g, UiNativeFont.HOI_18MBS, view().title(), 16, 25, 330, 0);
        String tip = "";
        clip(g, 0);
        for (int i = 0; i < view().tiles().size(); i++) {
            var pilot = view().tiles().get(i);
            var ace = pilot.ace();
            double y = rowY(0, i);
            frame.art(g, ART + "aces_view_bg/frame_" + (ace.current() ? 1 : 0), 16, y);
            frame.art(g, CommanderAcePortraits.picture(ClientCampaignHud.country(), pilot.section().substring(6)), 27, y + 40);
            if (!ace.alive()) frame.art(g, ART + "ace_kia/frame_0", 27, y + 40);
            text(g, UiNativeFont.HOI_18MBS, pilot.name(), 22, y + 15, 330, -1);
            var effects = ace.effects().split("\n");
            for (int line = 0; line < effects.length; line++) text(g, UiNativeFont.HOI_16MBS, effects[line], 80, y + 38.5 + 18 * line, 170, -1);
            int[] size = UiAssets.imageSize(pilot.icon());
            if (size[0] > 0) frame.art(g, pilot.icon(), 340 - size[0] / 2.0, y + 53 - size[1] / 2.0);
            text(g, UiNativeFont.HOI_16MBS, pilot.value(), 246, y + 75.5, 210, 0);
            var groups = groups(ace);
            for (int n = 0; n < groups.size(); n++) frame.art(g, ART + "wing_types_own/frame_" + groups.get(n), 423 - 30 * n, y + 3);
            if (!over(0, mx, my) || !at(mx, my, 16, y, 450, 101)) continue;
            tip = at(mx, my, 27, y + 40, 42, 46) ? pilot.detail()
                    : at(mx, my, 453 - 30 * groups.size(), y + 3, 30 * groups.size() + 4, 24) ? types(ace)
                    : UiCommandLabels.text(!ace.alive() ? "ACE_PILOT_CANT_ASSIGN_KIA" : offered(pilot) ? "ACE_PILOT_ASSIGN_ACE" : "ACE_PILOT_CANT_ASSIGN_UNFAMILIAR", "");
        }
        g.disableScissor();
        return tip;
    }
    private static String types(DialogView.Ace ace) {
        return UiCommandLabels.text("ACE_PILOT_ELIGIBLE_TYPES", "") + ace.types().stream().map(type -> "§H" + UiCommandLabels.text("EQUIPMENT_" + type.toUpperCase(Locale.ROOT), "") + "§!").collect(Collectors.joining(", "));
    }
}
