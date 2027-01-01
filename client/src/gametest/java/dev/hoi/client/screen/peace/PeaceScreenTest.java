package dev.hoi.client.screen.peace;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.commander.CommanderConfirmation;
import dev.hoi.client.screen.dialog.DialogPeacePopup;
import dev.hoi.client.screen.diplomacy.DiplomacySourceViews;
import dev.hoi.protocol.ProtocolTooltip;
import dev.hoi.protocol.dialog.DialogView;
import dev.hoi.protocol.hud.*;
import dev.hoi.protocol.peace.PeacePayloads;
import dev.hoi.protocol.peace.PeaceView;
import dev.hoi.protocol.peace.PeaceView.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.resources.Identifier;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import javax.imageio.ImageIO;

public final class PeaceScreenTest {
    private static final List<String> SOUNDS = Collections.synchronizedList(new ArrayList<>());
    private static final int LEFT = InputConstants.MOUSE_BUTTON_LEFT, RIGHT = InputConstants.MOUSE_BUTTON_RIGHT;
    private PeaceScreenTest() {}
    public static PeaceScreen screen(String response) {
        PeaceScreen.accept(new PeacePayloads.Response(response).view());
        return new PeaceScreen();
    }
    private static PeaceView fixture(String directory, String name) { return fixture(directory, name, Map.of()); }
    private static PeaceView fixture(String directory, String name, Map<String, String> tags) {
        try {
            String text = Files.readString(Path.of(directory, name + ".json"));
            for (var tag : tags.entrySet()) text = text.replace('"' + tag.getKey() + '"', '"' + tag.getValue() + '"');
            return new PeacePayloads.Response(text).view();
        } catch (IOException error) { throw new AssertionError("Peace conference fixture unavailable: " + name, error); }
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static String label(PeaceView view, String key, Object... pairs) { return PeaceLabels.fill(view.labels(), key, pairs); }
    private static void move(ClientGameTestContext context, double x, double y) { context.getInput().setCursorPos(x, y); context.waitTicks(2); }
    private static void click(ClientGameTestContext context, double x, double y, int button) {
        move(context, x, y);
        SOUNDS.clear();
        context.getInput().pressMouse(button);
        context.waitTicks(2);
    }
    private static boolean played(String sound) { synchronized (SOUNDS) { return SOUNDS.contains(sound); } }
    private static boolean silent() { synchronized (SOUNDS) { return SOUNDS.stream().noneMatch(sound -> sound.startsWith("ui.")); } }
    private static String tip(ClientGameTestContext context, double x, double y) {
        move(context, x, y);
        return context.computeOnClient(client -> client.gui.screen() instanceof PeaceScreen screen ? screen.tooltip(x / 2, y / 2) : "");
    }
    private static boolean showing(ClientGameTestContext context, Class<?> type) { return context.computeOnClient(client -> type.isInstance(client.gui.screen())); }
    private static int picks(ClientGameTestContext context) { return context.computeOnClient(client -> PeaceScreen.selection().picks().size()); }
    private static void shot(ClientGameTestContext context, String name) {
        context.waitTicks(2);
        context.takeScreenshot(name + "-gui2");
    }
    private static void show(ClientGameTestContext context, String country, PeaceView view) {
        context.runOnClient(client -> {
            ClientCampaignHud.accept(HudPayloads.State.of(country, DiplomacySourceViews.hud()));
            PeaceScreen.accept(view);
        });
        context.setScreen(PeaceScreen::new);
        context.waitTicks(3);
        check(showing(context, PeaceScreen.class), "The conference screen stays open for the assigned country " + country);
    }
    private static BufferedImage photo(ClientGameTestContext context, String name) {
        move(context, 1280, 1200);
        try { return ImageIO.read(context.takeScreenshot(name + "-gui2").toFile()); }
        catch (IOException error) { throw new AssertionError("Unreadable photo: " + name, error); }
    }
    private static int[] opening(ClientGameTestContext context) {
        var frame = context.computeOnClient(client -> {
            try (var input = client.getResourceManager().open(Identifier.fromNamespaceAndPath("hoi", "textures/gui/tension/flag_frame.png"))) { return ImageIO.read(input); }
            catch (IOException error) { throw new AssertionError("Unreadable flag frame", error); }
        });
        int x = frame.getWidth() / 2, y = frame.getHeight() / 2, left = x, right = x, top = y, bottom = y;
        while (frame.getRGB(left - 1, y) >>> 24 < 128) left--;
        while (frame.getRGB(right + 1, y) >>> 24 < 128) right++;
        while (frame.getRGB(x, top - 1) >>> 24 < 128) top--;
        while (frame.getRGB(x, bottom + 1) >>> 24 < 128) bottom++;
        return new int[]{right - left + 1, bottom - top + 1};
    }
    private static int[] flag(BufferedImage[] photos, int left, int top, int width, int height) {
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, x1 = -1, y1 = -1;
        for (int y = top; y < top + height; y++) for (int x = left; x < left + width; x++) {
            int first = photos[0].getRGB(x, y), second = photos[1].getRGB(x, y), difference = 0;
            for (int shift = 0; shift < 24; shift += 8) difference = Math.max(difference, Math.abs((first >> shift & 255) - (second >> shift & 255)));
            if (difference < 48) continue;
            x0 = Math.min(x0, x);
            y0 = Math.min(y0, y);
            x1 = Math.max(x1, x + 1);
            y1 = Math.max(y1, y + 1);
        }
        check(x1 > x0, "A flag is drawn at " + left + ", " + top);
        return new int[]{x0, y0, x1, y1};
    }
    private static void centred(int[] flag, int top, int height) {
        check(Math.abs((flag[1] + flag[3]) / 2.0 - top - height / 2.0) <= 1, "The flag sits in the middle of its row at " + top + ": " + Arrays.toString(flag));
    }
    private static void flags(ClientGameTestContext context, String directory) {
        var lists = new BufferedImage[2];
        var contests = new BufferedImage[2];
        for (int i = 0; i < 2; i++) {
            var tags = i == 0 ? Map.<String, String>of() : Map.of("KOR", "GER", "JAP", "TUR", "PRC", "EST",
                    "대한민국", "독일 연방공화국", "일본국", "터키 공화국", "중화인민공화국", "에스토니아 공화국");
            String country = tags.getOrDefault("KOR", "KOR");
            context.runOnClient(client -> PeaceScreen.reset());
            context.waitTicks(2);
            show(context, country, fixture(directory, "peace-take", tags));
            click(context, 287, 423, LEFT);
            click(context, 160, 480, LEFT);
            click(context, 2300, 341, LEFT);
            lists[i] = photo(context, "hoi-peace-flags-lists-" + country);
            show(context, country, fixture(directory, "peace-contest", tags));
            contests[i] = photo(context, "hoi-peace-flags-contest-" + country);
        }
        var opening = opening(context);
        var giver = flag(lists, 12, 383, 66, 54);
        for (var framed : List.of(giver, flag(lists, 2236, 213, 52, 84), flag(lists, 2236, 414, 52, 84)))
            check(Math.abs(framed[2] - framed[0] - opening[0]) <= 1 && Math.abs(framed[3] - framed[1] - opening[1]) <= 1,
                    "The flag fills the opening " + Arrays.toString(opening) + " of its frame: " + Arrays.toString(framed));
        centred(giver, 383, 54);
        centred(flag(lists, 28, 468, 30, 29), 468, 29);
        centred(flag(lists, 2250, 356, 29, 29), 356, 29);
        centred(flag(lists, 2250, 385, 29, 29), 385, 29);
        centred(flag(contests, 1180, 554, 90, 44), 554, 44);
        centred(flag(contests, 1466, 554, 26, 44), 554, 44);
        centred(flag(contests, 1493, 554, 26, 44), 554, 44);
        context.runOnClient(client -> PeaceScreen.reset());
        context.waitTicks(2);
        show(context, "KOR", fixture(directory, "peace-contest", Map.of("target\":\"KOR", "target\":\"CHI", "target\":\"PRC", "target\":\"CHI")));
        click(context, 1181, 912, LEFT);
        click(context, 2465, 126, LEFT);
        String negotiators = tip(context, 2452, 242);
        check(negotiators.contains("대한민국, 중화인민공화국"), "A beneficiary names every country that demands for it: " + negotiators);
        shot(context, "hoi-peace-negotiators");
    }
    public static void run(ClientGameTestContext context) {
        String directory = System.getenv("HOI_PEACE_PREVIEW");
        check(directory != null, "Peace conference fixtures are generated for this suite");
        var take = fixture(directory, "peace-take");
        var puppet = fixture(directory, "peace-puppet");
        var loser = fixture(directory, "peace-loser");
        var waiting = fixture(directory, "peace-waiting");
        var contest = fixture(directory, "peace-contest");
        SoundEventListener listener = (sound, event, range) -> SOUNDS.add(sound.getIdentifier().getPath());
        context.getInput().resizeWindow(2560, 1440);
        context.runOnClient(client -> {
            client.options.guiScale().set(2);
            client.getSoundManager().addListener(listener);
        });
        show(context, "KOR", take);
        shot(context, "hoi-peace-turn1");
        click(context, 2465, 126, LEFT);
        check(silent(), "The beneficiary tab stays disabled while no other country receives anything");
        check(tip(context, 287, 423).equals(label(take, "PEACE_PARTICIPANT_DELIMITER_ITEM")), "Giver groups start closed with the original expand button");
        click(context, 287, 423, LEFT);
        check(played("ui.confirm") && tip(context, 160, 480).startsWith("§e"), "The expand button opens the giver group");
        var choice = take.actions().stream().filter(value -> value.kind() == Kind.TAKE_STATES).findFirst().orElseThrow();
        String action = tip(context, 38, 270);
        check(choice.count() > 0 && action.equals(choice.name() + "\n" + choice.description()), "Action button keeps its name and description: " + action);
        check(tip(context, 160, 410).equals(label(take, "PEACE_CONFERENCE_RIGHTCLICK_GOTO_CAPITAL")), "Giver header points to its capital");
        var first = take.offers().getFirst();
        var place = take.places().get(first.demand().place());
        var click = context.computeOnClient(client -> PeaceScreen.selection().click(take, first));
        check(click == PeaceSelection.Click.SELECT, "The first demand is affordable on the first turn: " + click);
        String row = tip(context, 160, 480);
        String head = "§e" + place.name() + "§r " + label(take, "PEACE_CONFERENCE_COST_TOOLTIP", "COST", first.cost(0)) + "\n" + label(take, "PEACE_CONFERENCE_ON_CLICK_SELECT_ACTION")
                + "\n" + label(take, "PEACE_CONFERENCE_RIGHTCLICK_GOTO_STATE") + "\n" + first.text() + "\n\n";
        check(row.startsWith(head) && row.endsWith(ProtocolTooltip.DELAYED + "\n\n" + label(take, "HOLD_SHIFT_FOR_BREAKDOWN")), "Row tooltip keeps the original order: " + row);
        check(!row.contains("$") && !row.contains("PEACE_"), "Row tooltip has no raw tokens: " + row);
        shot(context, "hoi-peace-row-tooltip");
        context.waitTicks(32);
        shot(context, "hoi-peace-row-tooltip-later");
        for (int i = 0; i < 3; i++) {
            click(context, 160, 480 + 29 * i, LEFT);
            check(played("ui.click"), "Selecting a demand clicks");
        }
        check(picks(context) == 3, "Three demands are selected");
        String threat = context.computeOnClient(client -> label(take, "PEACE_THREAT_GENERATED", "VALUE", PeaceLabels.number(PeaceScreen.selection().pick(first.demand().place()).tension(take), 2)));
        String picked = tip(context, 160, 480);
        check(picked.endsWith(ProtocolTooltip.DELAYED + "\n\n" + threat + "\n" + label(take, "HOLD_SHIFT_FOR_BREAKDOWN")), "The generated threat follows a second later as in the original: " + picked);
        context.waitTicks(32);
        shot(context, "hoi-peace-picked-tooltip-later");
        String done = tip(context, 2401, 54);
        check(done.equals(label(take, "PEACE_DONE_HAS_TAKEN_ACTION") + "\n" + label(take, "PEACE_DONE_DESC")), "Leave tooltip after taking actions: " + done);
        click(context, 2401, 54, LEFT);
        check(showing(context, PeaceScreen.class) && silent(), "Leave is disabled while demands are selected");
        shot(context, "hoi-peace-picked");
        String end = tip(context, 2396, 1398);
        check(end.equals(label(take, "PEACE_END_TURN_DESC", "NUM", 3)), "End turn tooltip: " + end);
        shot(context, "hoi-peace-submit-tooltip");
        click(context, 160, 480, RIGHT);
        check(picks(context) == 3 && showing(context, PeaceScreen.class), "Right click only locates the state");
        click(context, 160, 480, LEFT);
        check(picks(context) == 2 && played("ui.click"), "Clicking a selected demand cancels it");
        check(tip(context, 164, 1397).equals(label(take, "PEACE_CONFERENCE_RESET")), "Reset button tooltip");
        click(context, 164, 1397, LEFT);
        check(picks(context) == 0 && played("ui.confirm"), "Reset clears every selected demand");
        click(context, 164, 1397, LEFT);
        check(picks(context) == 0 && played("ui.confirm"), "Reset stays enabled without demands as in the original");
        click(context, 160, 452, LEFT);
        check(picks(context) == take.offers().size() && played("ui.click"), "The group row selects every demand of the giver: " + picks(context));
        click(context, 160, 452, LEFT);
        check(picks(context) == 0 && played("ui.click"), "The group row cancels them once all are selected");
        check(tip(context, 2401, 54).equals(label(take, "PEACE_DONE_DESC")), "Leave tooltip without actions");
        click(context, 2401, 54, LEFT);
        check(showing(context, CommanderConfirmation.class) && played("ui.confirm"), "Leaving asks for confirmation");
        shot(context, "hoi-peace-leave");
        context.runOnClient(client -> client.gui.screen().onClose());
        context.waitTicks(2);
        check(showing(context, PeaceScreen.class), "Cancelling the confirmation returns to the conference");
        context.getInput().resizeWindow(1920, 1080);
        shot(context, "hoi-peace-1080");
        check(tip(context, 38, 270).equals(action), "The layout keeps its scale at 1920x1080");
        click(context, 323, 980, LEFT);
        check(!tip(context, 160, 480).equals(tip(context, 160, 509)) && !tip(context, 160, 480).startsWith("§e" + place.name() + "§r"), "The scroll bar at the panel edge moves the list");
        click(context, 323, 390, LEFT);
        check(tip(context, 160, 480).startsWith("§e" + place.name() + "§r"), "The upper arrow moves the list back");
        context.getInput().resizeWindow(2560, 1440);
        context.waitTicks(2);
        context.runOnClient(client -> PeaceScreen.accept(puppet));
        context.waitTicks(2);
        var dmz = puppet.additions().stream().filter(value -> value.extra() == Extra.DEMILITARIZED_ZONE).findFirst().orElseThrow();
        boolean stackable = puppet.offers().stream().anyMatch(offer -> puppet.places().get(offer.demand().place()).extras().contains(Extra.DEMILITARIZED_ZONE));
        String extra = tip(context, 38, 335);
        check(extra.equals(label(puppet, "PEACE_STACK_WITH", "ACTION", dmz.name()) + "\n" + (stackable ? dmz.description() : label(puppet, "PEACE_BID_ACTION_DISABLED_NO_ITEM"))), "Stack button tooltip: " + extra);
        click(context, 38, 335, LEFT);
        check(context.computeOnClient(client -> PeaceScreen.selection().stack().contains(Extra.DEMILITARIZED_ZONE)) == stackable, "The stack button toggles only when a demand can take it");
        shot(context, "hoi-peace-puppet");
        if (stackable) click(context, 38, 335, LEFT);
        click(context, 287, 423, LEFT);
        click(context, 160, 480, LEFT);
        check(picks(context) == 1, "A puppet demand is selected");
        click(context, 2465, 126, LEFT);
        check(played("ui.confirm"), "The beneficiary tab opens once a country receives something");
        shot(context, "hoi-peace-beneficiaries");
        click(context, 2320, 126, LEFT);
        check(played("ui.confirm"), "The victor tab returns to the winners");
        SOUNDS.clear();
        context.runOnClient(client -> PeaceScreen.accept(waiting));
        context.waitTicks(2);
        check(tip(context, 2396, 1398).equals(label(waiting, "PEACE_PASS_DESC")), "Waiting winners see the pass description");
        click(context, 2396, 1398, LEFT);
        check(silent(), "End turn is disabled after submitting");
        shot(context, "hoi-peace-waiting");
        SOUNDS.clear();
        context.runOnClient(client -> PeaceScreen.accept(contest));
        context.waitTicks(3);
        check(played("ui.peace.contested_bid"), "A contested turn opens with the contest sound");
        shot(context, "hoi-peace-contest");
        var rival = contest.contests().getFirst();
        int slot = rival.demand().place();
        click(context, 1505, 912, LEFT);
        check(played("ui.close") && !context.computeOnClient(client -> PeaceScreen.selection().unresolved(contest).isEmpty()), "Bid stays enabled with nothing checked and settles nothing");
        click(context, 1345, 572, LEFT);
        check(played("ui.click"), "Checking a contested demand clicks");
        boolean affordable = rival.cost(0) <= contest.winner("KOR").score();
        click(context, affordable ? 1505 : 1343, 912, LEFT);
        check(played("ui.close"), "Resolving a contest closes with the original sound");
        check(context.computeOnClient(client -> PeaceScreen.selection().unresolved(contest).isEmpty() && (PeaceScreen.selection().pick(slot) != null) == affordable), "Bidding or forfeiting settles the contest");
        shot(context, "hoi-peace-resolved");
        click(context, 1181, 912, LEFT);
        var states = contest.actions().stream().filter(value -> value.kind() == Kind.TAKE_STATES).findFirst().orElseThrow();
        check(played("ui.close") && tip(context, 38, 270).equals(states.name() + "\n" + (states.count() > 0 ? states.description() : label(contest, "PEACE_BID_ACTION_DISABLED_NO_ITEM"))),
                "Closing the contest window returns to the conference");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(2);
        check(showing(context, PauseScreen.class), "Escape opens the pause menu while the winner stays in the conference");
        show(context, "JAP", loser);
        check(tip(context, 2396, 1398).equals(label(loser, "PEACE_PASS_DESC")), "Losers cannot end a turn");
        shot(context, "hoi-peace-loser");
        flags(context, directory);
        context.runOnClient(client -> PeaceScreen.accept(null));
        context.waitTicks(2);
        check(context.computeOnClient(client -> client.gui.screen() == null), "The end of the conference closes the screen");
        dev.hoi.client.ui.UiNativeFontTest.run(context);
        var notice = new DialogView("", 0, DialogView.Kind.GLOBAL_EVENT, "외교 알림", "전리품은 승자의 몫입니다.",
                "[KOR.GetFlag] §Y대한민국§!  측이 전쟁에서 [PRK.GetFlag] §Y조선민주주의인민공화국§!   측을 패배시켰습니다.", "", "", "",
                List.of(new DialogView.Tile("flag_1", "대한민국", "KOR", "country/kor/flag", ""), new DialogView.Tile("flag_2", "조선민주주의인민공화국", "PRK", "country/prk/flag", "")),
                List.of(new DialogView.Choice("ack", "닫기")), "peace_popup");
        context.setScreen(() -> new DialogPeacePopup(notice, (opened, answer) -> {}));
        shot(context, "hoi-peace-notice");
        var letters = new DialogView("", 0, notice.kind(), notice.title(), notice.subtitle(), notice.body().replace("대한민국", "BSL (AFL–CIO)").replace("조선민주주의인민공화국", "세케이푈드 연방공화국").replace("KOR", "GMA").replace("PRK", "TRA"), "", "", "",
                List.of(new DialogView.Tile("flag_1", "BSL (AFL–CIO)", "GMA", "country/gma/flag", ""), new DialogView.Tile("flag_2", "세케이푈드 연방공화국", "TRA", "country/tra/flag", "")), notice.choices(), "peace_popup");
        context.setScreen(() -> new DialogPeacePopup(letters, (opened, answer) -> {}));
        shot(context, "hoi-peace-letters");
        context.runOnClient(client -> client.gui.setScreen(null));
        context.runOnClient(client -> {
            client.getSoundManager().removeListener(listener);
            ClientCampaignHud.accept(HudPayloads.State.HIDDEN);
        });
        context.getInput().resizeWindow(1600, 1000);
        context.waitTicks(2);
    }
}
