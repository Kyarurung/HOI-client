package dev.hoi.client.screen.diplomacy;

import dev.hoi.client.screen.focus.FocusNamePlateTest;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.protocol.country.CountryView;
import dev.hoi.protocol.menu.MenuView;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

public final class DiplomacyFocusNameTest {
    private DiplomacyFocusNameTest() {}
    public static void run(ClientGameTestContext context, FocusNamePlateTest test) {
        var source = DiplomacySourceViews.load("kor-diplomacy-JAP");
        for (var focus : List.of(new MenuView.Entry("레이와 2년", "진행 중", "", .3), new MenuView.Entry("알려지지 않은 중점", "", "", -1))) {
            String label = "hoi-focus-name-diplomacy-" + (focus.progress() < 0 ? "unknown" : "progress");
            var shots = new ArrayList<Path>();
            for (String name : List.of(focus.name(), "")) {
                var view = new CountryView(source.viewer(), source.hud(), source.target(), source.name(), source.shared(), source.countries(), source.diplomacy(),
                        List.of(new MenuView.Entry(name, focus.value(), "", focus.progress())), source.reports(), source.actions(), source.relations(), source.opinion(), source.art(), source.player(), source.list());
                context.setScreen(() -> new DiplomacyCountryScreen(view));
                context.getInput().setCursorPos(2550, 1430); context.waitTicks(3); shots.add(context.takeScreenshot(label + (name.isEmpty() ? "-blank" : "-named")));
            }
            int[] box = context.computeOnClient(client -> DiplomacyHeader.focusBox(((DiplomacyCountryScreen)client.gui.screen()).panelWidth(), HudMenuBar.height(client.gui.screen().width)));
            test.measure(context, label, shots.get(0), shots.get(1), (box[0] + 4) * 2, (box[0] + box[2] - 4) * 2, box[1] * 2, box[3] * 2, "diplomacy/focus", 0);
        }
    }
}
