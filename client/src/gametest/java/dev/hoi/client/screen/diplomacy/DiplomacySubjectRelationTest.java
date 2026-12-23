package dev.hoi.client.screen.diplomacy;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ui.country.CountryFlagStack;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.protocol.agency.AgencyIntelDomain;
import dev.hoi.protocol.country.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import java.util.*;

public final class DiplomacySubjectRelationTest {
    private static final String KOREA = "§e대한민국§f 측은 §e일본국§f의 §e식민지§f임";
    private static final String CHINA = "§e중화민국§f 측은 §e일본국§f의 §e종속적 군사점령지§f임";
    private DiplomacySubjectRelationTest() {}
    static void run(ClientGameTestContext context) {
        var overlord = new CountryView.Relation("괴뢰국", "diplomacy/relations/puppet_initiator",
                List.of(new CountryView.Choice("KOR", "대한민국"), new CountryView.Choice("CHI", "중화민국")), "", List.of(KOREA, CHINA));
        var lowered = new CountryView.Action("lower_autonomy", "종속국 자치도 감소", "종속국의 자치도 수준을 낮춤\n\n§c- 자치도 수준은 §e30일§c 간격으로 변경할 수 있습니다(§e12일 남음§c)§r", false);
        show(context, 2560, 1440, "JAP", "일본국", overlord, lowered, new ArrayList<>());
        hover(context, 0, 2, KOREA, "hoi-diplomacy-subject-first-flag-gui2");
        hover(context, 1, 2, CHINA, "hoi-diplomacy-subject-second-flag-gui2");
        action(context, "종속국 자치도 감소", "hoi-diplomacy-lower-autonomy-reason-gui2");
        String outside = "§e대한민국§f 측은 외세의 §e식민지§f임";
        String own = KOREA + "\n§e대한민국§f 측은 아직 §e자치령§f단계가 될 수 없음\n§c해당 단계로 상승하려면 £autonomy_texticon §e1500§c 더 필요함§f";
        var subject = new CountryView.Relation("괴뢰국", "diplomacy/relations/puppet_receiver", List.of(new CountryView.Choice("JAP", "일본국")), outside, List.of(own));
        var raised = new CountryView.Action("raise_autonomy", "우리의 자치도 증가", "우리의 자치도 수준을 높임\n\n§a+ §e대한민국§a 측은 §e자치령§a단계가 될 수 있음§r", true,
                List.of(), false, false, "", "§e대한민국§r 측은 §e자치령§r단계가 될 것임");
        var requests = new ArrayList<CountryPayloads.Action>();
        show(context, 1920, 1080, "KOR", "대한민국", subject, raised, requests);
        hover(context, -1, 1, outside, "hoi-diplomacy-subject-row-1080-gui2");
        hover(context, 0, 1, own, "hoi-diplomacy-subject-overlord-flag-1080-gui2");
        action(context, "우리의 자치도 증가", "hoi-diplomacy-raise-autonomy-1080-gui2");
        context.runOnClient(c -> {
            var button = button((DiplomacyCountryScreen)c.gui.screen(), "우리의 자치도 증가");
            c.gui.screen().mouseClicked(new MouseButtonEvent(button.getX() + 20, button.getY() + button.getHeight() / 2.0, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
        });
        context.getInput().setCursorPos(4, 1076);
        context.waitTicks(3);
        context.takeScreenshot("hoi-diplomacy-raise-autonomy-confirm-1080-gui2");
        context.runOnClient(c -> {
            var screen = (DiplomacyCountryScreen)c.gui.screen();
            if (!requests.isEmpty()) throw new AssertionError("Opening the autonomy confirmation sent a request");
            var confirm = button(screen, "확인");
            screen.mouseClicked(new MouseButtonEvent(confirm.getX() + confirm.getWidth() / 2.0, confirm.getY() + confirm.getHeight() / 2.0, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
            if (requests.size() != 1 || !requests.getFirst().id().equals("raise_autonomy")) throw new AssertionError("Autonomy action request: " + requests);
        });
    }
    private static void show(ClientGameTestContext context, int width, int height, String target, String name, CountryView.Relation relation, CountryView.Action action, List<CountryPayloads.Action> requests) {
        context.getInput().resizeWindow(width, height);
        context.runOnClient(c -> c.options.guiScale().set(2));
        var reports = Arrays.stream(AgencyIntelDomain.values()).map(domain -> new CountryView.Report(domain, 0, List.of())).toList();
        var view = new CountryView(target.equals("JAP") ? "KOR" : "JAP", CountryHud.UNKNOWN, target, name, false, List.of(new CountryView.Choice(target, name)), List.of(), List.of(), reports,
                new CountryView.Actions(UUID.randomUUID().toString(), 4, "", List.of(new CountryView.Action("improve", "관계 개선", "", true), action)), List.of(relation));
        context.setScreen(() -> new DiplomacyCountryScreen(view, requests::add));
        context.waitTicks(3);
    }
    private static void hover(ClientGameTestContext context, int flag, int flags, String expected, String name) {
        var point = context.computeOnClient(c -> {
            var screen = (DiplomacyCountryScreen)c.gui.screen();
            int pane = screen.panelWidth(), width = DiplomacyHeader.scaled(47, pane), strip = DiplomacyHeader.scaled(160, pane), left = 9 + DiplomacyHeader.scaled(40, pane);
            int y = DiplomacyHeader.body(HudMenuBar.height(screen.width), pane) + DiplomacyHeader.scaled(25, pane);
            int x = flag < 0 ? 15 : CountryFlagStack.left(flag, flags, left, strip, width) + CountryFlagStack.visibleWidth(flag, flags, left, strip, width) / 2;
            if (!screen.relationTooltipAt(x, y).equals(expected)) throw new AssertionError("Subject relation tooltip " + flag + ": " + screen.relationTooltipAt(x, y));
            return new int[]{x * 2, y * 2};
        });
        context.getInput().setCursorPos(point[0], point[1]);
        context.waitTicks(12);
        context.takeScreenshot(name);
    }
    private static void action(ClientGameTestContext context, String label, String name) {
        var point = context.computeOnClient(c -> {
            var button = button((DiplomacyCountryScreen)c.gui.screen(), label);
            return new int[]{(button.getX() + 30) * 2, (button.getY() + button.getHeight() / 2) * 2};
        });
        context.getInput().setCursorPos(point[0], point[1]);
        context.waitTicks(12);
        context.takeScreenshot(name);
    }
    private static Button button(DiplomacyCountryScreen screen, String label) {
        return screen.children().stream().filter(child -> child instanceof Button button && button.getMessage().getString().equals(label)).map(child -> (Button)child).findFirst()
                .orElseThrow(() -> new AssertionError("Missing diplomacy button " + label));
    }
}
