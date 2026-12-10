package dev.hoi.client.ui.hud;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.map.commander.CommanderHud;
import dev.hoi.client.screen.ScreenKoreanMusic;
import dev.hoi.client.screen.ScreenMenu;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.industry.IndustryEquipmentDesigns;
import dev.hoi.client.screen.commander.CommanderOverview;
import dev.hoi.protocol.commander.CommanderHudPayloads;
import dev.hoi.protocol.commander.CommanderOverviewPayloads;
import dev.hoi.protocol.commander.CommanderOverviewPayloads.Tab;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.menu.MenuTab;
import dev.hoi.protocol.menu.MenuView;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

public final class HudTimeControlsTest {
    private static final String DATE = "16:00, 26 12월, 2022";
    private HudTimeControlsTest() {}
    public static void run(ClientGameTestContext game, MenuView menu) {
        String directory = System.getenv("HOI_COMMANDER_PREVIEW");
        if (directory == null) throw new AssertionError("Authoritative commander fixtures are required for the topbar overview buttons");
        var previous = game.computeOnClient(c -> ClientCampaignHud.visible() ? HudPayloads.State.of(ClientCampaignHud.country(), ClientCampaignHud.hud()) : HudPayloads.State.HIDDEN);
        var commands = new ArrayList<String>();
        var overviews = new ArrayList<CommanderOverviewPayloads.Request>();
        var sounds = new ArrayList<String>();
        net.minecraft.client.sounds.SoundEventListener listener = (sound, event, range) -> { if (sound.getSource() != net.minecraft.sounds.SoundSource.MUSIC) sounds.add(sound.getIdentifier().getPath()); };
        game.runOnClient(c -> c.getSoundManager().addListener(listener));
        try {
            var army = view(directory, "army-two-theaters");
            game.getInput().resizeWindow(2560, 1440);
            game.runOnClient(c -> {
                c.options.guiScale().set(2);
                HudTimeControls.commandObserver = commands::add;
                CommanderOverview.requestObserver = overviews::add;
                ClientCampaignHud.accept(HudPayloads.State.of(army.country(), menu.hud()));
                ClientCampaignHud.accept(new HudPayloads.Clock(DATE, "X3", false));
                CommanderHud.reset();
                CommanderHud.accept(local(c, army));
            });
            game.setScreen(MapCursor::new);
            game.getInput().setCursorPos(1280, 900); game.waitTicks(3);
            game.runOnClient(c -> {
                for (String key : List.of("SPEED_INCREASE", "SPEED_DECREASE", "TOPBAR_ARMY", "TOPBAR_ARMY_DESC", "TOPBAR_NAVY", "TOPBAR_NAVY_DESC", "TOPBAR_AIR", "TOPBAR_AIR_DESC"))
                    check(!IndustryEquipmentDesigns.tooltip(key).equals(key), "Topbar label resolves from the original localisation: " + key);
                check(IndustryEquipmentDesigns.tooltip("SPEED_INCREASE").contains("속도 빠르게") && IndustryEquipmentDesigns.tooltip("SPEED_DECREASE").contains("속도 느리게"), "Speed buttons keep the original Korean labels");
                var screen = c.gui.screen();
                check(controls(screen).size() == 11, "Two speed buttons, the date bar, five speed steps and three branch buttons: " + controls(screen).size());
                for (String label : List.of("속도 느리게", "속도 빠르게", "일시정지", "2배속", "10배속")) check(!button(screen, label).active, "Only operators control the campaign speed: " + label);
                for (var branch : HudTimeControls.BRANCHES) check(button(screen, IndustryEquipmentDesigns.tooltip(branch.label() + "_DESC")).active, "Every assigned player can open the overview lists");
                click(screen, button(screen, "속도 빠르게"));
                click(screen, button(screen, "일시정지"));
                click(screen, button(screen, "10배속"));
                int left = HudTimeControls.left(screen.width), right = HudMenuBar.tensionX(screen.width);
                for (var widget : controls(screen))
                    check(widget.getX() >= left && widget.getRight() <= right + 1 && widget.getBottom() <= HudMenuBar.height(screen.width), "Topbar time controls stay inside the original background: " + widget.getMessage().getString());
                check(HudMenuBar.statsRight(screen.width) == left, "The resource strip ends where the original time background starts");
            });
            check(commands.isEmpty(), "A viewer click never sends a speed command: " + commands);
            var viewer = capture(game, "hoi-topbar-time-viewer");
            checkSteps(viewer, 2, false);
            checkDate(viewer);
            noTooltips(game);
            sounds.clear();
            game.getInput().setCursorPos(px(254 + 13.5), py(23.5)); game.waitTicks(2);
            game.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT); game.waitTicks(2);
            var viewerHeld = shot(game, "hoi-topbar-speed-up-viewer-held");
            game.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT); game.waitTicks(1);
            check(sounds.isEmpty() && commands.isEmpty() && Math.abs(mean(viewerHeld, 1280, 2, 254, 10, 27, 27) - mean(viewer, 1280, 2, 254, 10, 27, 27)) < 1,
                    "A disabled speed button neither highlights, presses nor plays a sound: " + sounds + " " + mean(viewerHeld, 1280, 2, 254, 10, 27, 27) + "/" + mean(viewer, 1280, 2, 254, 10, 27, 27));
            game.setScreen(MapCursor::new); game.waitTicks(2);
            game.runOnClient(c -> ClientCampaignHud.accept(new HudPayloads.Clock(DATE, "X3", true)));
            game.waitTicks(2);
            var operator = capture(game, "hoi-topbar-time-operator");
            for (int bx : new int[]{79, 254})
                check(brightest(operator, bx, 10, 27, 27) > brightest(viewer, bx, 10, 27, 27) + 40, "Speed buttons are grey only for players without speed control: " + bx);
            game.runOnClient(c -> {
                var screen = c.gui.screen();
                for (String label : List.of("속도 느리게", "속도 빠르게", "일시정지", "2배속", "10배속")) check(button(screen, label).active, "Operators control the campaign speed: " + label);
                click(screen, button(screen, "속도 빠르게"));
                click(screen, button(screen, "속도 느리게"));
                click(screen, button(screen, "10배속"));
                click(screen, button(screen, "일시정지"));
            });
            check(commands.equals(List.of("속도 4", "속도 2", "속도 10", "속도 0")), "Speed clicks send the authoritative speed command: " + commands);
            commands.clear();
            game.runOnClient(c -> ClientCampaignHud.accept(new HudPayloads.Clock(DATE, "X10", true)));
            game.waitTicks(2);
            game.runOnClient(c -> {
                click(c.gui.screen(), button(c.gui.screen(), "속도 빠르게"));
                ClientCampaignHud.accept(new HudPayloads.Clock("17:00, 26 12월, 2022", "PAUSED", true));
            });
            game.waitTicks(2);
            var paused = capture(game, "hoi-topbar-time-paused");
            checkSteps(paused, 5, true);
            game.runOnClient(c -> {
                var screen = c.gui.screen();
                click(screen, button(screen, "속도 빠르게"));
                click(screen, button(screen, "속도 느리게"));
                click(screen, button(screen, "일시정지"));
            });
            check(commands.equals(List.of("속도 9")), "Paused speed changes wait for the resume click like the original: " + commands);
            hover(game, 254 + 13.5, 23.5, "hoi-topbar-speed-up-tooltip");
            hover(game, 124 + 19, 65, "hoi-topbar-army-tooltip");
            noTooltips(game);
            var up = capture(game, "hoi-topbar-army-up");
            sounds.clear();
            game.getInput().setCursorPos(px(124 + 19), py(65)); game.waitTicks(2);
            var over = shot(game, "hoi-topbar-army-over");
            check(sounds.equals(List.of("ui.menu_over")), "Entering the army button plays the original oversound once: " + sounds);
            hold(game, px(124 + 19), py(65)); game.waitTicks(2);
            var held = shot(game, "hoi-topbar-army-pressed");
            game.runOnClient(c -> check(CommanderHud.overviewShown(Tab.ARMY) && opened(overviews, Tab.ARMY), "The army button opens the army overview on press, as hoi4.exe clicks on mouse down: " + overviews));
            game.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT); game.waitTicks(2);
            var released = shot(game, "hoi-topbar-army-released");
            double normal = mean(up, 1280, 2, 124, 46, 38, 38), lit = mean(over, 1280, 2, 124, 46, 38, 38), down = mean(held, 1280, 2, 124, 46, 38, 38), after = mean(released, 1280, 2, 124, 46, 38, 38);
            check(lit > normal + 6 && down < normal - 6 && Math.abs(after - lit) < 1, "The army button keeps its first frame with the original Over and Down effects: " + normal + "/" + lit + "/" + down + "/" + after);
            check(green(held, 124, 46, 38, 38) < 10 && green(released, 124, 46, 38, 38) < 10, "The colored second frame never appears, as in hoi4.exe");
            check(sounds.equals(List.of("ui.menu_over", "ui.close", "ui.window_open")), "Pressing the army button plays click_close once and the opened overview its menu_open_window: " + sounds);
            sounds.clear();
            int requests = overviews.size();
            game.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT); game.waitTicks(2);
            var right = shot(game, "hoi-topbar-army-right-held");
            game.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT); game.waitTicks(2);
            check(overviews.size() == requests && sounds.isEmpty() && Math.abs(mean(right, 1280, 2, 124, 46, 38, 38) - lit) < 1, "A right click neither presses nor toggles the overview button: " + sounds + " " + overviews.size());
            game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT); game.waitTicks(2);
            game.runOnClient(c -> check(!CommanderHud.overviewShown(Tab.ARMY) && overviews.getLast().action() == CommanderOverviewPayloads.Action.CLOSE, "A second army click closes the army overview: " + overviews));
            check(sounds.equals(List.of("ui.close")), "Closing the overview plays click_close once: " + sounds);
            game.setScreen(MapCursor::new); game.waitTicks(2);
            noTooltips(game);
            game.getInput().setCursorPos(px(124 + 19), py(65)); game.waitTicks(2);
            sounds.clear();
            hold(game, px(124 + 19), py(65)); game.waitTicks(2);
            game.getInput().setCursorPos(1280, 900); game.waitTicks(2);
            var dragged = shot(game, "hoi-topbar-army-dragged-out");
            game.getInput().setCursorPos(px(124 + 19), py(65)); game.waitTicks(2);
            var back = shot(game, "hoi-topbar-army-dragged-back");
            game.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT); game.waitTicks(2);
            check(Math.abs(mean(dragged, 1280, 2, 124, 46, 38, 38) - normal) < 1 && Math.abs(mean(back, 1280, 2, 124, 46, 38, 38) - lit) < 1,
                    "Dragging out of a pressed button shows the normal frame and re-entering shows Over, as hoi4.exe OnMouseLeave/OnMouseEnter: " + mean(dragged, 1280, 2, 124, 46, 38, 38) + "/" + mean(back, 1280, 2, 124, 46, 38, 38));
            check(sounds.equals(List.of("ui.close", "ui.window_open", "ui.menu_over")), "The press, the opened overview and the re-entry play their own sounds: " + sounds);
            game.runOnClient(c -> check(CommanderHud.overviewShown(Tab.ARMY), "A press dragged out still opens the overview, as hoi4.exe clicks on mouse down: " + overviews));
            game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT); game.waitTicks(2);
            game.runOnClient(c -> check(!CommanderHud.overviewShown(Tab.ARMY), "The next army click closes the overview again"));
            game.setScreen(MapCursor::new); game.waitTicks(2);
            game.runOnClient(c -> ClientCampaignHud.accept(new HudPayloads.Clock(DATE, "X4", true)));
            noTooltips(game);
            var pauseUp = capture(game, "hoi-topbar-pause-up");
            game.getInput().setCursorPos(px(180), py(22.5)); game.waitTicks(2);
            var pauseOver = shot(game, "hoi-topbar-pause-over");
            sounds.clear(); commands.clear();
            for (int i = 0; i < 4; i++) { game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT); game.waitTicks(1); }
            game.waitTicks(2);
            var repeated = shot(game, "hoi-topbar-pause-repeated");
            double pauseNormal = mean(pauseUp, 1280, 2, 106, 9, 148, 27), pauseLit = mean(pauseOver, 1280, 2, 106, 9, 148, 27);
            check(pauseLit > pauseNormal + 6 && Math.abs(mean(repeated, 1280, 2, 106, 9, 148, 27) - pauseLit) < 1 && commands.equals(List.of("속도 0", "속도 0", "속도 0", "속도 0"))
                    && sounds.equals(List.of("ui.pause", "ui.pause", "ui.pause", "ui.pause")), "Repeated pause clicks send and sound once per click and end on Over: " + pauseNormal + "/" + pauseLit + "/" + mean(repeated, 1280, 2, 106, 9, 148, 27) + " " + commands + " " + sounds);
            game.setScreen(MapCursor::new); game.waitTicks(2);
            game.runOnClient(c -> click(c.gui.screen(), branch(c.gui.screen(), Tab.NAVY)));
            game.waitTicks(2);
            game.runOnClient(c -> check(CommanderHud.overviewShown(Tab.NAVY) && opened(overviews, Tab.NAVY), "The navy button opens the navy overview"));
            game.runOnClient(c -> click(c.gui.screen(), branch(c.gui.screen(), Tab.AIR)));
            game.waitTicks(2);
            game.runOnClient(c -> check(CommanderHud.overviewShown(Tab.AIR) && opened(overviews, Tab.AIR), "The air button switches to the air overview"));
            game.setScreen(() -> new ScreenMenu(menu)); game.waitTicks(3);
            checkTab(game, sounds, MenuTab.LOGISTICS, 2, "gui2");
            checkFlag(game, sounds);
            game.setScreen(MapCursor::new); game.waitTicks(3);
            checkDefcon(game, sounds);
            game.setScreen(() -> new ScreenMenu(menu)); game.waitTicks(3);
            game.runOnClient(c -> click(c.gui.screen(), branch(c.gui.screen(), Tab.ARMY)));
            game.waitTicks(3);
            game.runOnClient(c -> check(c.gui.screen() instanceof CommanderOverview overview && overview.tab() == Tab.ARMY, "The army button leaves a national menu for the army overview: " + c.gui.screen()));
            game.runOnClient(c -> {
                var music = c.gui.screen().children().stream().filter(child -> child instanceof HudMusicButton).map(child -> (AbstractWidget)child).findFirst().orElseThrow();
                check(Math.abs(music.getX() - HudTimeControls.x(c.gui.screen().width, 88)) < 1 && Math.abs(music.getY() - HudTimeControls.y(c.gui.screen().width, 48)) < 1, "The playlist button keeps the original socket");
                click(c.gui.screen(), music);
                check(c.gui.screen() instanceof ScreenKoreanMusic, "The playlist button opens the playlist");
            });
            game.setScreen(MapCursor::new);
            for (int[] size : new int[][]{{1920, 1080, 2}, {2560, 1440, 3}, {854, 480, 2}}) {
                game.getInput().resizeWindow(size[0], size[1]);
                game.runOnClient(c -> c.options.guiScale().set(size[2]));
                game.setScreen(MapCursor::new); game.waitTicks(3);
                game.runOnClient(c -> {
                    var screen = c.gui.screen();
                    var tabs = screen.children().stream().filter(child -> child instanceof HudMenuBar.HudTabButton).map(child -> (AbstractWidget)child).toList();
                    check(tabs.stream().allMatch(tab -> tab.getRight() <= HudTimeControls.left(screen.width)), "Time controls never cover a menu tab at " + size[0] + "x" + size[1] + " GUI " + size[2]);
                });
                game.takeScreenshot("hoi-topbar-time-" + size[0] + "x" + size[1] + "-gui" + size[2]);
                if (size[2] != 3) continue;
                noTooltips(game);
                int width = game.computeOnClient(c -> c.gui.screen().width);
                var upGui3 = capture(game, "hoi-topbar-army-up-gui3");
                game.getInput().setCursorPos(HudTimeControls.x(width, 124 + 19) * 3, HudTimeControls.y(width, 65) * 3); game.waitTicks(2);
                var overGui3 = shot(game, "hoi-topbar-army-over-gui3");
                hold(game, HudTimeControls.x(width, 124 + 19) * 3, HudTimeControls.y(width, 65) * 3); game.waitTicks(2);
                var heldGui3 = shot(game, "hoi-topbar-army-pressed-gui3");
                game.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT); game.waitTicks(2);
                game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT); game.waitTicks(2);
                double normal3 = mean(upGui3, width, 3, 124, 46, 38, 38);
                check(mean(overGui3, width, 3, 124, 46, 38, 38) > normal3 + 6 && mean(heldGui3, width, 3, 124, 46, 38, 38) < normal3 - 6,
                        "GUI 3 keeps the original Over and Down effects: " + normal3 + "/" + mean(overGui3, width, 3, 124, 46, 38, 38) + "/" + mean(heldGui3, width, 3, 124, 46, 38, 38));
                game.setScreen(() -> new ScreenMenu(menu)); game.waitTicks(3);
                checkTab(game, sounds, MenuTab.LOGISTICS, 3, "gui3");
                game.setScreen(MapCursor::new); game.waitTicks(2);
            }
        } catch (IOException error) { throw new AssertionError(error); }
        finally {
            game.runOnClient(c -> c.getSoundManager().removeListener(listener));
            game.getInput().resizeWindow(2560, 1440);
            game.runOnClient(c -> { c.options.guiScale().set(2); HudTimeControls.commandObserver = null; CommanderOverview.requestObserver = null; CommanderHud.reset(); ClientCampaignHud.accept(previous); });
        }
    }
    private static CommanderHudPayloads.View view(String directory, String name) throws IOException {
        return new CommanderHudPayloads.Snapshot(Files.readString(Path.of(directory, "kor-command-panel-" + name + ".json"))).view();
    }
    private static CommanderHudPayloads.View local(Minecraft client, CommanderHudPayloads.View source) {
        return new CommanderHudPayloads.View(source.country(), client.level.dimension().identifier().toString(), source.branch(), source.cards(), source.wings(), source.running(), source.theaters(), source.armyTheaters());
    }
    private static List<AbstractWidget> controls(Screen screen) {
        return screen.children().stream().filter(child -> child instanceof HudTimeControls.HudTimeButton).map(child -> (AbstractWidget)child).toList();
    }
    private static AbstractWidget button(Screen screen, String label) {
        return controls(screen).stream().filter(widget -> widget.getMessage().getString().equals(label)).findFirst().orElseThrow(() -> new AssertionError("Missing topbar control: " + label));
    }
    private static AbstractWidget branch(Screen screen, Tab tab) {
        return button(screen, IndustryEquipmentDesigns.tooltip(HudTimeControls.BRANCHES.stream().filter(branch -> branch.tab() == tab).findFirst().orElseThrow().label() + "_DESC"));
    }
    private static boolean opened(List<CommanderOverviewPayloads.Request> requests, Tab tab) {
        return requests.stream().filter(request -> request.action() == CommanderOverviewPayloads.Action.OPEN).reduce((first, second) -> second).map(request -> request.tab() == tab).orElse(false);
    }
    private static void click(Screen screen, AbstractWidget widget) {
        var event = new MouseButtonEvent(widget.getX() + widget.getWidth() / 2.0, widget.getY() + widget.getHeight() / 2.0, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
        screen.mouseClicked(event, false);
        screen.mouseReleased(event);
    }
    private static void hold(ClientGameTestContext game, double x, double y) {
        game.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        game.getInput().setCursorPos(x, y);
        noTooltips(game);
    }
    private static BufferedImage capture(ClientGameTestContext game, String name) {
        game.getInput().setCursorPos(1280, 900); game.waitTicks(2);
        return shot(game, name);
    }
    private static BufferedImage shot(ClientGameTestContext game, String name) {
        try { return ImageIO.read(game.takeScreenshot(name.matches(".*-gui\\d") ? name : name + "-gui2").toFile()); }
        catch (IOException error) { throw new AssertionError(error); }
    }
    private static void noTooltips(ClientGameTestContext game) {
        game.runOnClient(c -> { if (c.gui.screen() != null) c.gui.screen().children().forEach(child -> { if (child instanceof AbstractWidget widget) widget.setTooltip(null); }); });
    }
    private static int[] tab(ClientGameTestContext game, MenuTab tab, int scale) {
        return game.computeOnClient(c -> c.gui.screen().children().stream().filter(child -> child instanceof HudMenuBar.HudTabButton button && button.getMessage().getString().equals(tab.label() + " 메뉴"))
                .map(child -> (AbstractWidget)child).map(widget -> new int[]{widget.getX() * scale, widget.getY() * scale, widget.getRight() * scale, widget.getBottom() * scale}).findFirst().orElseThrow());
    }
    private static void checkTab(ClientGameTestContext game, List<String> sounds, MenuTab tab, int scale, String suffix) {
        int[] box = tab(game, tab, scale);
        int middle = (box[0] + box[2]) / 2;
        var normal = capture(game, "hoi-topbar-tab-" + tab.id() + "-up-" + suffix);
        sounds.clear();
        game.getInput().setCursorPos(box[2] - scale, (box[1] + box[3]) / 2.0); game.waitTicks(2);
        var over = shot(game, "hoi-topbar-tab-" + tab.id() + "-over-" + suffix);
        hold(game, box[2] - scale, (box[1] + box[3]) / 2.0); game.waitTicks(3);
        var held = shot(game, "hoi-topbar-tab-" + tab.id() + "-pressed-" + suffix);
        game.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT); game.waitTicks(2);
        var released = shot(game, "hoi-topbar-tab-" + tab.id() + "-released-" + suffix);
        var open = capture(game, "hoi-topbar-tab-" + tab.id() + "-open-" + suffix);
        double up = mean(normal, box[0], box[1], middle, box[3]), lit = mean(over, box[0], box[1], middle, box[3]);
        double down = mean(held, box[0], box[1], middle, box[3]), after = mean(released, box[0], box[1], middle, box[3]), selected = mean(open, box[0], box[1], middle, box[3]);
        check(lit > up + 8 && down < selected - 8 && after > selected + 8, "The " + tab.id() + " menu button shows Over, the pressed open frame while held and Over after release at " + suffix + ": " + up + "/" + lit + "/" + down + "/" + after + "/" + selected);
        check(sounds.equals(List.of("ui.menu_over", "ui.menu_tab")), "The menu button plays ui_menu_over on entry and click_close on press: " + sounds);
    }
    private static void checkFlag(ClientGameTestContext game, List<String> sounds) {
        int[] box = tab(game, MenuTab.POLITICS, 2);
        var normal = capture(game, "hoi-topbar-flag-up");
        sounds.clear();
        game.getInput().setCursorPos(box[2] - 4, (box[1] + box[3]) / 2.0); game.waitTicks(2);
        var over = shot(game, "hoi-topbar-flag-over");
        hold(game, box[2] - 4, (box[1] + box[3]) / 2.0); game.waitTicks(3);
        var held = shot(game, "hoi-topbar-flag-pressed");
        game.getInput().setCursorPos(1280, 900); game.waitTicks(2);
        var dragged = shot(game, "hoi-topbar-flag-dragged-out");
        game.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT); game.waitTicks(2);
        int left = box[0] + 10, top = box[1] + 12, right = (box[0] + box[2]) / 2, bottom = box[1] + 50;
        double up = mean(normal, left, top, right, bottom), lit = mean(over, left, top, right, bottom), down = mean(held, left, top, right, bottom), out = mean(dragged, left, top, right, bottom);
        check(lit > up + 1 && down < up - 8 && Math.abs(out - up) < 1, "The player flag follows the original maskedflag Over (+0.1) and Down (-0.1) states: " + up + "/" + lit + "/" + down + "/" + out);
        check(sounds.equals(List.of("ui.menu_over", "ui.menu_tab")), "The flag plays ui_menu_over on entry and click_close on press: " + sounds);
    }
    private static void checkDefcon(ClientGameTestContext game, List<String> sounds) {
        int width = game.computeOnClient(c -> c.gui.screen().width);
        float k = HudMenuBar.scale(width) / 2, left = HudMenuBar.tensionLeft(width);
        int x0 = (int)Math.ceil((left + 16 * k) * 2), y0 = (int)Math.ceil(25 * k * 2), x1 = (int)Math.floor((left + 60 * k) * 2), y1 = (int)Math.floor(59 * k * 2);
        double cx = (left + 18 * k) * 2, cy = 42 * k * 2;
        noTooltips(game);
        var normal = capture(game, "hoi-topbar-defcon-up");
        sounds.clear();
        game.getInput().setCursorPos(cx, cy); game.waitTicks(2);
        var over = shot(game, "hoi-topbar-defcon-over");
        check(sounds.isEmpty(), "The DEFCON button has no oversound, like threat_button in topbar.gui: " + sounds);
        hold(game, cx, cy); game.waitTicks(3);
        var held = shot(game, "hoi-topbar-defcon-pressed");
        game.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT); game.waitTicks(2);
        var released = shot(game, "hoi-topbar-defcon-released");
        double up = mean(normal, x0, y0, x1, y1), lit = mean(over, x0, y0, x1, y1), down = mean(held, x0, y0, x1, y1), after = mean(released, x0, y0, x1, y1);
        check(lit > up + 4 && down < up - 4 && Math.abs(after - lit) < 1, "The DEFCON icon follows the original buttonstate Over and Down (+/-5.5 on the mostly transparent DEFCON 4 frame): " + up + "/" + lit + "/" + down + "/" + after);
        check(sounds.equals(List.of("ui.click")), "The DEFCON button plays click_default once: " + sounds);
    }
    private static double mean(BufferedImage image, int x0, int y0, int x1, int y1) {
        long sum = 0;
        for (int y = y0 + 1; y < y1 - 1; y++) for (int x = x0 + 1; x < x1 - 1; x++) {
            int rgb = image.getRGB(x, y);
            sum += ((rgb >> 16) & 255) + ((rgb >> 8) & 255) + (rgb & 255);
        }
        return sum / (3.0 * Math.max(1, (x1 - x0 - 2) * (y1 - y0 - 2)));
    }
    private static double mean(BufferedImage image, int width, int scale, double bx, double by, double bw, double bh) {
        return mean(image, (int)Math.ceil(HudTimeControls.x(width, bx) * scale), (int)Math.ceil(HudTimeControls.y(width, by) * scale),
                (int)Math.floor(HudTimeControls.x(width, bx + bw) * scale), (int)Math.floor(HudTimeControls.y(width, by + bh) * scale));
    }
    private static void hover(ClientGameTestContext game, double bx, double by, String name) {
        game.getInput().setCursorPos(HudTimeControls.x(1280, bx) * 2, HudTimeControls.y(1280, by) * 2); game.waitTicks(4);
        game.takeScreenshot(name + "-gui2");
    }
    private static int px(double bx) { return Math.round(HudTimeControls.x(1280, bx) * 2); }
    private static int py(double by) { return Math.round(HudTimeControls.y(1280, by) * 2); }
    private static int brightest(BufferedImage image, double bx, double by, double bw, double bh) {
        int best = 0;
        for (int y = py(by); y < py(by + bh); y++) for (int x = px(bx); x < px(bx + bw); x++) {
            int rgb = image.getRGB(x, y);
            best = Math.max(best, Math.min((rgb >> 16) & 255, Math.min((rgb >> 8) & 255, rgb & 255)));
        }
        return best;
    }
    private static int green(BufferedImage image, double bx, double by, double bw, double bh) {
        int count = 0;
        for (int y = py(by); y < py(by + bh); y++) for (int x = px(bx); x < px(bx + bw); x++) {
            int rgb = image.getRGB(x, y), r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
            if (g > 90 && g > r + 30 && g > b + 30) count++;
        }
        return count;
    }
    private static void checkSteps(BufferedImage image, int lit, boolean redLast) {
        for (int i = 0; i < HudTimeControls.STEPS; i++) {
            int rgb = image.getRGB(px(129 + 25 * i), py(41)), r = (rgb >> 16) & 255, g = (rgb >> 8) & 255;
            boolean red = r > g + 30, green = g > 120 && g > r;
            if (i >= lit) check(!red && !green, "Speed step " + i + " stays dark");
            else if (redLast && i == HudTimeControls.STEPS - 1) check(red, "The last lit speed step is red like the original");
            else check(green, "Speed step " + i + " is lit green: " + Integer.toHexString(rgb));
        }
    }
    private static void checkDate(BufferedImage image) {
        int bright = 0, rightmost = -1;
        for (int y = py(11); y < py(31); y++) for (int x = px(99); x < px(254); x++) {
            int rgb = image.getRGB(x, y);
            if (((rgb >> 16) & 255) > 200 && ((rgb >> 8) & 255) > 200 && (rgb & 255) > 200) { bright++; rightmost = Math.max(rightmost, x); }
        }
        check(bright > 60, "The campaign date is drawn in the original clock font: " + bright);
        check(rightmost >= px(249) - 4 && rightmost <= px(249), "The date stays right-aligned to the original DateText box: " + rightmost + " vs " + px(249));
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
