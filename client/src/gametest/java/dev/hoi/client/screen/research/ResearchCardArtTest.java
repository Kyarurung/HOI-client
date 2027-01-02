package dev.hoi.client.screen.research;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiGlow;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.UiText;
import dev.hoi.protocol.research.ResearchView;
import dev.hoi.protocol.research.ResearchView.Status;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.*;
import java.util.function.BiPredicate;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.resources.Identifier;

final class ResearchCardArtTest {
    private static final int BORDER_STEPS = 18;
    private static final Map<String, String> TABS = Map.of("보병", "infantry-", "공군", "air-", "해군", "navy-");
    private static final Map<String, List<String>> RESEARCHED = Map.of("보병", List.of("infantry_rifle_upgrade2", "infantry_weapons2"), "공군", List.of("improved_small_airframe"), "해군", List.of("basic_ship_hull_light"));
    private static final Map<String, Status> STATES = Map.ofEntries(Map.entry("infantry_weapons1", Status.COMPLETED), Map.entry("infantry_weapons2", Status.ACTIVE),
            Map.entry("infantry_weapons3", Status.AVAILABLE), Map.entry("infantry_weapons4", Status.LOCKED), Map.entry("infantry_rifle_upgrade", Status.COMPLETED),
            Map.entry("infantry_rifle_upgrade2", Status.ACTIVE), Map.entry("infantry_rifle_upgrade3", Status.AVAILABLE), Map.entry("infantry_rifle_upgrade4", Status.LOCKED),
            Map.entry("mechanised_infantry1", Status.COMPLETED), Map.entry("amphibious_mechanized_infantry", Status.ACTIVE), Map.entry("mechanised_infantry3", Status.AVAILABLE),
            Map.entry("amphibious_mechanized_infantry_2", Status.LOCKED), Map.entry("early_ship_hull_light", Status.COMPLETED), Map.entry("basic_ship_hull_light", Status.ACTIVE),
            Map.entry("improved_ship_hull_light", Status.AVAILABLE), Map.entry("advanced_ship_hull_light", Status.LOCKED), Map.entry("basic_ship_hull_heavy", Status.COMPLETED),
            Map.entry("ship_hull_super_heavy", Status.AVAILABLE), Map.entry("improved_small_airframe", Status.ACTIVE));
    static void run(ClientGameTestContext game, ResearchView source, int width) throws IOException {
        var technologies = source.technologies().stream().map(tech -> new ResearchView.Tech(tech.id(), tech.category(), tech.name(), tech.year(), tech.tier(), tech.baseDays(), tech.progress(), tech.dailyRate(),
                tech.prerequisites(), tech.effects(), tech.unlocks(), STATES.getOrDefault(tech.source().id(), tech.status()), tech.source(), tech.tooltipOnlyEffects(), tech.upgrades(), tech.units(), tech.modifiers())).toList();
        var view = new ResearchView(source.session(), source.revision(), source.country(), source.countryName(), source.day(), source.date(), source.speed(), source.slots(), technologies, source.message(), source.hud(), source.benefits(), source.designTeams(), source.designTeamText());
        var screen = game.computeOnClient(client -> new ResearchScreen(view, request -> {}));
        game.setScreen(() -> screen); game.waitTicks(3);
        game.runOnClient(client -> { screen.showDetail(technologies.getFirst().id()); escape(screen); });
        var seen = new TreeMap<String, Integer>();
        for (var tab : List.of("보병", "공군", "해군")) {
            String name = "hoi-research-cards-" + TABS.get(tab) + width + "-gui2";
            open(game, screen, tab, width);
            var image = ImageIO.read(game.takeScreenshot(name).toFile());
            if (width == 2560) game.runOnClient(client -> compare(client, screen, view.country(), image, seen));
            game.runOnClient(client -> UiGlow.hold(200)); game.waitTicks(2);
            var later = ImageIO.read(game.takeScreenshot(name + "-later").toFile());
            game.runOnClient(client -> UiGlow.hold(0));
            String active = RESEARCHED.get(tab).getLast();
            var plate = game.computeOnClient(client -> card(screen, active));
            if (same(image, later, plate)) throw new AssertionError("The card under research must move like the original strip: " + active);
        }
        if (width == 2560) for (var art : ResearchCardArt.values()) for (var status : Status.values())
            if (!seen.containsKey(art + " " + status)) throw new AssertionError("No " + art + " card was compared while " + status + ": " + seen);
        borders(game, screen, width);
        subTechnologies(game, screen, width);
        keyboard(game, screen, width);
        longNames(game, screen, width);
        game.setScreen(() -> null);
    }
    private static void borders(ClientGameTestContext game, ResearchScreen screen, int width) throws IOException {
        var colors = new TreeMap<String, List<Integer>>();
        for (var tab : RESEARCHED.entrySet()) {
            open(game, screen, tab.getKey(), width);
            for (int step = 0; step < BORDER_STEPS; step++) {
                long time = Math.round(step * 600.0 / BORDER_STEPS);
                game.runOnClient(client -> UiGlow.hold(time)); game.waitTicks(1);
                var image = ImageIO.read(game.takeScreenshot("hoi-research-card-borders-" + TABS.get(tab.getKey()) + width + "-gui2-" + (100 + step)).toFile());
                for (String id : tab.getValue()) colors.computeIfAbsent(id, ignored -> new ArrayList<>()).add(game.computeOnClient(client -> border(image, screen, id)));
                if (tab.getKey().equals("해군")) game.runOnClient(client -> stripes(image, screen, "basic_ship_hull_light"));
            }
        }
        var square = colors.get("infantry_rifle_upgrade2");
        for (var each : colors.entrySet()) if (!each.getValue().equals(square)) throw new AssertionError("Every card under research must show the border color of the square card at the same time: " + each.getKey() + " " + each.getValue() + " / " + square);
        int yellow = square.getFirst(), green = square.get(BORDER_STEPS * 8 / 9);
        if ((yellow >> 16 & 255) <= (yellow >> 8 & 255) || (green >> 16 & 255) >= (green >> 8 & 255)) throw new AssertionError("The border must go from yellow to green: " + square);
        open(game, screen, "보병", width);
        double scroll = (double)game.computeOnClient(client -> field(screen, "scrollY"));
        game.runOnClient(client -> {
            UiGlow.clear(); UiGlow.hold(-1);
            var nodes = RESEARCHED.get("보병").stream().map(id -> node(screen, id)).sorted(Comparator.comparingInt(ResearchLayout.ResearchNode::y)).toList();
            if (nodes.getFirst().y() + nodes.getFirst().height() >= nodes.getLast().y() - 10) throw new AssertionError("The two cards must not share a row");
            scroll(screen, nodes.getLast().y() - 10.0);
        });
        game.waitTicks(7);
        game.runOnClient(client -> scroll(screen, scroll)); game.waitTicks(2);
        var live = ImageIO.read(game.takeScreenshot("hoi-research-card-borders-live-" + width + "-gui2").toFile());
        game.runOnClient(client -> {
            UiGlow.hold(0);
            var found = RESEARCHED.get("보병").stream().map(id -> border(live, screen, id)).distinct().toList();
            if (found.size() != 1) throw new AssertionError("A card that comes into view later must join the same color: " + found);
        });
        open(game, screen, "해군", width);
    }
    private static int border(BufferedImage image, ResearchScreen screen, String id) {
        var node = node(screen, id); var art = ResearchCardArt.of(node.tech()); var frame = art.frame(node, left(screen, node), top(screen, node));
        int edge = art == ResearchCardArt.SMALL ? 0 : -1, gui = (int)Minecraft.getInstance().getWindow().getGuiScale();
        return image.getRGB(Math.round(frame.x(edge + 8) * gui), Math.round(frame.y(edge + 10) * gui)) & 0xFFFFFF;
    }
    private static void stripes(BufferedImage image, ResearchScreen screen, String id) {
        var node = node(screen, id); var art = ResearchCardArt.of(node.tech()); var frame = art.frame(node, left(screen, node), top(screen, node));
        int gui = (int)Minecraft.getInstance().getWindow().getGuiScale(), left = Math.round(frame.x(16) * gui), right = Math.round(frame.x(art.width - 16) * gui), top = Math.round(frame.y(78) * gui), rows = 12;
        int[] ink = ink(image, frame, art, gui);
        for (int x = left; x < right - 20; x++) {
            if (x + 20 > ink[0] - 4 && x < ink[2] + 4) continue;
            double apart = 0;
            for (int y = top; y < top + rows; y++) apart += Math.abs(light(image, x, y) - light(image, x + 20, y));
            if (apart / rows > 20) throw new AssertionError("The stripes of the naval plate must repeat every 20 pixels without a break: " + (x - left) + " " + apart / rows);
        }
    }
    private static double light(BufferedImage image, int x, int y) {
        int rgb = image.getRGB(x, y);
        return ((rgb >> 16 & 255) + (rgb >> 8 & 255) + (rgb & 255)) / 3.0;
    }
    private static void scroll(ResearchScreen screen, double y) {
        try { var field = ResearchScreen.class.getDeclaredField("scrollY"); field.setAccessible(true); field.setDouble(screen, y); }
        catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }
    static void genericNames(ClientGameTestContext game, ResearchView view, int width) throws IOException {
        var screen = game.computeOnClient(client -> new ResearchScreen(view, request -> {}));
        game.setScreen(() -> screen); game.waitTicks(3);
        game.runOnClient(client -> { screen.showDetail(view.technologies().getFirst().id()); escape(screen); });
        open(game, screen, "보병", width);
        var image = ImageIO.read(game.takeScreenshot("hoi-research-cards-generic-names-" + width + "-gui2").toFile());
        var drawn = game.computeOnClient(client -> names(client, screen, image));
        if (!drawn.containsAll(List.of("냉전 이후 보병장비", "현대 보병장비"))) throw new AssertionError("A country without its own names shows the shared names: " + drawn);
        game.setScreen(() -> null);
    }
    private static void open(ClientGameTestContext game, ResearchScreen screen, String tab, int width) {
        game.waitTicks(2);
        game.runOnClient(client -> {
            var button = screen.children().stream().filter(child -> child instanceof ResearchTabButton each && each.getMessage().getString().equals(tab)).map(ResearchTabButton.class::cast).findFirst().orElseThrow();
            click(screen, button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0);
        });
        game.getInput().setCursorPos(width - 10, 10); game.waitTicks(3);
    }
    private static void longNames(ClientGameTestContext game, ResearchScreen screen, int width) throws IOException {
        open(game, screen, "포", width);
        var first = ImageIO.read(game.takeScreenshot("hoi-research-cards-artillery-" + width + "-gui2").toFile());
        var drawn = game.computeOnClient(client -> names(client, screen, first));
        if (!drawn.contains("KH179")) throw new AssertionError("Artillery cards show the Korean equipment names: " + drawn);
        game.runOnClient(client -> UiText.holdMarquee(false)); game.waitTicks(30); game.runOnClient(client -> UiText.holdMarquee(true)); game.waitTicks(2);
        var later = ImageIO.read(game.takeScreenshot("hoi-research-cards-artillery-" + width + "-gui2-scrolled").toFile());
        int scrolled = game.computeOnClient(client -> {
            int gui = (int)client.getWindow().getGuiScale(), count = 0;
            for (var node : visible(screen)) {
                var art = ResearchCardArt.of(node.tech()); String name = art.name(node.tech());
                if (name.isEmpty() || node.tech().status() == Status.ACTIVE) continue;
                var frame = art.frame(node, left(screen, node), top(screen, node));
                boolean wide = UiNativeFont.VCR02_14.font().width(name) > frame.size(art.width - 20), moved = false;
                for (int y = (int)(frame.y(78) * gui); y < frame.y(94) * gui; y++) for (int x = (int)(frame.x(0) * gui); x < frame.x(art.width) * gui; x++) {
                    if (first.getRGB(x, y) == later.getRGB(x, y)) continue;
                    if (x < frame.x(10) * gui - 1 || x > frame.x(art.width - 10) * gui) throw new AssertionError("A scrolling name leaves its band: " + name + " at " + x);
                    moved = true;
                }
                if (moved != wide) throw new AssertionError("Only names wider than their band scroll: " + name);
                if (wide) count++;
            }
            return count;
        });
        if (scrolled == 0) throw new AssertionError("No long equipment name was visible");
    }
    private static List<ResearchLayout.ResearchNode> visible(ResearchScreen screen) {
        int top = (int)field(screen, "treeTop"), bottom = (int)field(screen, "treeBottom");
        return ((ResearchLayout)field(screen, "layout")).nodes().stream().filter(node -> left(screen, node) >= 0 && left(screen, node) + node.width() + 40 <= screen.width
                && top(screen, node) >= top && top(screen, node) + node.height() <= bottom).toList();
    }
    private static List<String> names(Minecraft client, ResearchScreen screen, BufferedImage image) {
        int gui = (int)client.getWindow().getGuiScale(); var result = new ArrayList<String>();
        for (var node : visible(screen)) {
            var art = ResearchCardArt.of(node.tech());
            if (art == ResearchCardArt.SMALL) continue;
            var frame = art.frame(node, left(screen, node), top(screen, node)); String name = art.name(node.tech());
            int[] ink = ink(image, frame, art, gui);
            if (ink == null != name.isEmpty()) throw new AssertionError(node.tech().id() + " must " + (name.isEmpty() ? "have an empty band" : "show " + name));
            if (ink == null) continue;
            result.add(name);
            double middle = (ink[1] + ink[3] + 1) / 2.0, wanted = frame.y(art.bandCenter(node.tech().status())) * gui;
            if (Math.abs(middle - wanted) > 1) throw new AssertionError(name + " must sit in the middle of its band: " + middle + " / " + wanted);
            double center = (ink[0] + ink[2] + 1) / 2.0;
            if (UiNativeFont.VCR02_14.font().width(name) <= frame.size(art.width - 20) && Math.abs(center - frame.x(art.width / 2.0) * gui) > 2) throw new AssertionError(name + " must be centred: " + center);
        }
        return result;
    }
    private static int[] ink(BufferedImage image, UiMenuStyle.Frame frame, ResearchCardArt art, int gui) {
        int[] ink = null;
        for (int y = Math.round(frame.y(77) * gui); y < frame.y(96) * gui; y++) for (int x = Math.round(frame.x(10) * gui); x < frame.x(art.width - 10) * gui; x++) {
            int rgb = image.getRGB(x, y);
            if (Math.min(rgb >> 16 & 255, Math.min(rgb >> 8 & 255, rgb & 255)) < 140) continue;
            if (ink == null) ink = new int[]{x, y, x, y};
            ink[0] = Math.min(ink[0], x); ink[2] = Math.max(ink[2], x); ink[3] = y;
        }
        return ink;
    }
    private static void compare(Minecraft client, ResearchScreen screen, String country, BufferedImage image, Map<String, Integer> seen) {
        int gui = (int)client.getWindow().getGuiScale();
        if (names(client, screen, image).isEmpty()) throw new AssertionError("Wide research cards show the names of their equipment");
        for (var node : visible(screen)) {
            var art = ResearchCardArt.of(node.tech()); var frame = art.frame(node, left(screen, node), top(screen, node)); var status = node.tech().status();
            int[] ink = art == ResearchCardArt.SMALL ? null : ink(image, frame, art, gui);
            if (frame.scale() * gui != 1) throw new AssertionError("Research cards are drawn at their natural size at GUI scale 2: " + frame.scale());
            var background = read(client, art.background(status) + "/frame_0");
            int offset = status == Status.ACTIVE && art != ResearchCardArt.SMALL ? 10 : 0;
            boolean joined = status == Status.ACTIVE && art == ResearchCardArt.NAVAL;
            int added = art.width - 2 * offset - background.getWidth();
            String path = UiAssets.technologyPath(country, node.tech());
            if (path.isEmpty()) continue;
            var picture = read(client, path);
            double halfWidth = picture.getWidth() / 2.0, halfHeight = picture.getHeight() / 2.0;
            int compared = pixels(image, background, frame.x(offset) * gui, frame.y(offset) * gui, node, "background", (col, row) -> {
                double cx = col + offset, cy = row + offset;
                if (ink != null && frame.x(cx) * gui > ink[0] - 4 && frame.x(cx) * gui < ink[2] + 4 && frame.y(cy) * gui > ink[1] - 4 && frame.y(cy) * gui < ink[3] + 4) return true;
                return joined && col >= 36 || cx < 30 || cx >= art.width || Math.abs(cx + .5 - art.pictureX) < halfWidth + 1 && Math.abs(cy + .5 - art.pictureY) < halfHeight + 1 || art.overSubTechnology(frame, frame.x(cx), frame.y(cy));
            });
            if (joined) compared += pixels(image, background, frame.x(offset + added) * gui, frame.y(offset) * gui, node, "right end", (col, row) -> col < 178 || row + offset < art.pictureY + halfHeight + 1);
            if (status == Status.ACTIVE && art != ResearchCardArt.SMALL && (art.pictureX - halfWidth < offset || art.pictureX + halfWidth > art.width - offset || art.pictureY - halfHeight < offset || art.pictureY + halfHeight > art.height - offset))
                throw new AssertionError("The technology picture must stay inside the striped plate: " + path);
            if (picture.getWidth() > art.width - 14 || picture.getHeight() > art.height - 14) throw new AssertionError("The technology picture leaves its card: " + path);
            compared += pixels(image, picture, frame.x(art.pictureX - halfWidth) * gui, frame.y(art.pictureY - halfHeight) * gui, node, "picture", (col, row) -> row >= picture.getHeight() * 2 / 3 || col < 24 || col >= picture.getWidth() - 48);
            if (compared < 400) throw new AssertionError("Too few pixels compared for " + node.tech().id() + ": " + compared);
            seen.merge(art + " " + status, 1, Integer::sum);
        }
    }
    private static int pixels(BufferedImage image, BufferedImage art, double left, double top, ResearchLayout.ResearchNode node, String part, BiPredicate<Integer, Integer> covered) {
        int x0 = (int)Math.round(left), y0 = (int)Math.round(top), compared = 0;
        for (int y = 0; y < art.getHeight(); y++) for (int x = 0; x < art.getWidth(); x++) {
            int wanted = art.getRGB(x, y);
            if (wanted >>> 24 != 255 || covered.test(x, y)) continue;
            int found = image.getRGB(x0 + x, y0 + y);
            for (int shift = 0; shift < 24; shift += 8) if (Math.abs((wanted >>> shift & 255) - (found >>> shift & 255)) > 2)
                throw new AssertionError(node.tech().id() + " " + part + " differs from the original at " + x + "," + y + ": " + Integer.toHexString(wanted) + " / " + Integer.toHexString(found));
            compared++;
        }
        return compared;
    }
    private static void subTechnologies(ClientGameTestContext game, ResearchScreen screen, int width) {
        String heavy = game.computeOnClient(client -> node(screen, "basic_ship_hull_heavy").tech().id());
        open(game, screen, "보병", width);
        game.runOnClient(client -> { screen.showDetail(heavy); escape(screen); }); game.waitTicks(2);
        game.runOnClient(client -> {
            var parent = node(screen, "basic_ship_hull_heavy");
            var art = ResearchCardArt.of(parent.tech()); var frame = art.frame(parent, left(screen, parent), top(screen, parent));
            double x = frame.x(216 + 20), y = frame.y(10 + 13);
            if (!art.overSubTechnology(frame, x, y) || art.overSubTechnology(frame, frame.x(200), y) || art.overSubTechnology(frame, x, frame.y(45))) throw new AssertionError("The sub-technology slot must sit at the original place");
            click(screen, x, y);
            if (!String.valueOf(field(screen, "detail")).endsWith("/ship_hull_super_heavy")) throw new AssertionError("The sub-technology slot must open its own research: " + field(screen, "detail"));
        });
        game.waitTicks(3); game.takeScreenshot("hoi-research-subtechnology-slot-" + width + "-gui2");
        game.runOnClient(client -> {
            escape(screen);
            var parent = node(screen, "basic_ship_hull_heavy");
            click(screen, left(screen, parent) + 20, top(screen, parent) + 12);
            if (!String.valueOf(field(screen, "detail")).endsWith("/basic_ship_hull_heavy")) throw new AssertionError("The card itself must open its own research: " + field(screen, "detail"));
            escape(screen);
        });
        game.waitTicks(2);
    }
    private static void keyboard(ClientGameTestContext game, ResearchScreen screen, int width) throws IOException {
        game.runOnClient(client -> client.setLastInputType(InputType.MOUSE)); game.waitTicks(2);
        var mouse = ImageIO.read(game.takeScreenshot("hoi-research-card-mouse-" + width + "-gui2").toFile());
        game.runOnClient(client -> client.setLastInputType(InputType.KEYBOARD_ARROW)); game.waitTicks(2);
        var keys = ImageIO.read(game.takeScreenshot("hoi-research-card-keyboard-" + width + "-gui2").toFile());
        game.runOnClient(client -> client.setLastInputType(InputType.MOUSE));
        var area = game.computeOnClient(client -> card(screen, "basic_ship_hull_heavy"));
        if (same(mouse, keys, area)) throw new AssertionError("Arrow keys must still show which card is chosen");
        if ((mouse.getRGB(area[0], area[1]) & 0xFFFFFF) == (keys.getRGB(area[0], area[1]) & 0xFFFFFF)) throw new AssertionError("A mouse choice leaves the original card without a white line");
    }
    private static boolean same(BufferedImage first, BufferedImage second, int[] area) {
        for (int y = area[1]; y < area[1] + area[3]; y++) for (int x = area[0]; x < area[0] + area[2]; x++) if (first.getRGB(x, y) != second.getRGB(x, y)) return false;
        return true;
    }
    private static int[] card(ResearchScreen screen, String id) {
        int gui = (int)Minecraft.getInstance().getWindow().getGuiScale(); var node = node(screen, id);
        return new int[]{left(screen, node) * gui, top(screen, node) * gui, node.width() * gui, node.height() * gui};
    }
    private static ResearchLayout.ResearchNode node(ResearchScreen screen, String id) {
        return ((ResearchLayout)field(screen, "layout")).nodes().stream().filter(node -> node.tech().source().id().equals(id)).findFirst().orElseThrow();
    }
    private static int left(ResearchScreen screen, ResearchLayout.ResearchNode node) { return (int)(node.x() - (double)field(screen, "scrollX")); }
    private static int top(ResearchScreen screen, ResearchLayout.ResearchNode node) { return (int)((int)field(screen, "treeTop") + node.y() - (double)field(screen, "scrollY")); }
    private static void click(ResearchScreen screen, double x, double y) {
        var event = new MouseButtonEvent(x, y, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
        screen.mouseClicked(event, false); screen.mouseReleased(event);
    }
    private static void escape(ResearchScreen screen) { screen.keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 0, 0)); }
    private static BufferedImage read(Minecraft client, String path) {
        try (var input = client.getResourceManager().getResource(Identifier.parse("hoi:textures/gui/" + path + ".png")).orElseThrow(() -> new AssertionError("Missing picture " + path)).open()) { return ImageIO.read(input); }
        catch (IOException error) { throw new AssertionError(error); }
    }
    private static Object field(ResearchScreen screen, String name) {
        try { var field = ResearchScreen.class.getDeclaredField(name); field.setAccessible(true); return field.get(screen); }
        catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }
}
