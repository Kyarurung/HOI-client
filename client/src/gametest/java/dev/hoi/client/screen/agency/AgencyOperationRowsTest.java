package dev.hoi.client.screen.agency;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.client.ui.UiGlow;
import dev.hoi.client.ui.UiHoverRegion;
import dev.hoi.protocol.agency.AgencyPayloads;
import dev.hoi.protocol.agency.AgencyView;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.resources.Identifier;

final class AgencyOperationRowsTest {
    private static final int TEXT = 0xE0E3DD, GOLD = 0xFFAA00, SHIFTED = 8, SHADE = 48;
    private static final List<String> STAGES = List.of("COMPLETED", "COMPLETED", "RUNNING", "PREPARED", "COLLECTING", "", "");
    private record Row(AgencyView.Item item, String stage, int x, int y) {}
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static BufferedImage read(Path path) {
        try { return ImageIO.read(path.toFile()); }
        catch (IOException failure) { throw new UncheckedIOException(failure); }
    }
    private static BufferedImage picture(ClientGameTestContext context, String path) {
        return context.computeOnClient(client -> {
            try (var input = client.getResourceManager().getResourceOrThrow(Identifier.parse("hoi:textures/gui/" + path + ".png")).open()) { return ImageIO.read(input); }
            catch (IOException failure) { throw new UncheckedIOException(failure); }
        });
    }
    private static AgencyView states(String directory) {
        AgencyView source;
        try { source = new AgencyPayloads.Response(Files.readString(Path.of(directory, "kor-agency-operation-stages.json"))).view(); }
        catch (IOException failure) { throw new UncheckedIOException(failure); }
        var ids = new ArrayList<String>();
        for (boolean risked : new boolean[]{false, true})
            ids.add(source.operations().stream().filter(value -> value.stage().equals("COMPLETED") && value.risked() == risked).findFirst().orElseThrow().item());
        for (String stage : List.of("RUNNING", "PREPARED", "COLLECTING"))
            ids.add(source.operations().stream().filter(value -> value.stage().equals(stage)).findFirst().orElseThrow().item());
        for (boolean enabled : new boolean[]{true, false})
            ids.add(source.offers().stream().filter(value -> value.enabled() == enabled).findFirst().orElseThrow().item());
        var json = new Gson().toJsonTree(source).getAsJsonObject();
        var items = new JsonArray();
        for (String id : ids) for (var item : json.getAsJsonArray("items")) if (item.getAsJsonObject().get("id").getAsString().equals(id)) items.add(item);
        for (var item : json.getAsJsonArray("items")) if (!item.getAsJsonObject().get("group").getAsString().equals("operations")) items.add(item);
        json.add("items", items);
        return new AgencyPayloads.Response(json.toString()).view();
    }
    static void run(ClientGameTestContext context, String directory, int width) {
        var view = states(directory);
        var sent = new ArrayList<AgencyPayloads.Request>();
        context.getInput().setCursorPos(width - 3, 3);
        try {
            context.runOnClient(client -> UiGlow.hold(0));
            context.setScreen(() -> new AgencyScreen(null, view.session(), view, sent::add));
            context.waitTicks(2);
            var resting = context.takeScreenshot("hoi-operation-states-" + width + "-gui2");
            var shown = read(resting);
            var rows = context.computeOnClient(client -> rows(client.gui.screen(), view));
            require(width < 2560 || rows.size() == STAGES.size(), "Every operation state must be visible in the list: " + rows.size());
            context.runOnClient(client -> UiGlow.hold(Math.round(AgencyOperationRow.STRIPE_LOOP * SHIFTED / (double)AgencyOperationRow.STRIPE_WIDTH)));
            context.waitTicks(2);
            var moved = read(context.takeScreenshot("hoi-operation-states-later-" + width + "-gui2"));
            for (var row : rows) {
                buttons(context, row, shown, 0);
                buttons(context, row, moved, SHIFTED);
                background(context, row, shown);
            }
            if (width == 2560) { completed(context, rows, shown); countdown(context, view, rows.get(3), shown, sent, width); }
            if (width == 2560) {
                context.setScreen(() -> new AgencyScreen(null, view.session(), view, sent::add));
                var risked = rows.get(1);
                context.runOnClient(client -> dev.hoi.client.ui.UiText.holdMarquee(false));
                context.waitTicks(30);
                var later = context.takeScreenshot("hoi-operation-states-date-" + width + "-gui2");
                context.runOnClient(client -> dev.hoi.client.ui.UiText.holdMarquee(true));
                dev.hoi.client.ui.UiTextLines.still(resting, later, risked.x() + 264, risked.y() + 50, risked.x() + 388, risked.y() + 80);
                for (String date : List.of("2020년 12월 27일", "2020년 12월 27일 2020년 12월 27일")) {
                    var json = new Gson().toJsonTree(view).getAsJsonObject();
                    for (var operation : json.getAsJsonArray("operations")) if (operation.getAsJsonObject().get("item").getAsString().equals(risked.item().id())) operation.getAsJsonObject().addProperty("completes", date);
                    var dated = new AgencyPayloads.Response(json.toString()).view();
                    context.setScreen(() -> new AgencyScreen(null, dated.session(), dated, sent::add));
                    context.waitTicks(2);
                    mark(risked, read(context.takeScreenshot("hoi-operation-states-date-" + date.length() + "-synthetic-" + width + "-gui2")));
                }
            }
            clicks(context, view, rows, sent);
        } finally { context.runOnClient(client -> UiGlow.hold(0)); }
    }
    private static List<Row> rows(Screen screen, AgencyView view) {
        var result = new ArrayList<Row>();
        for (var child : screen.children()) if (child instanceof Button button && button.getWidth() == 260 && button.getHeight() == 44)
            result.add(new Row(view.items().get(result.size()), STAGES.get(result.size()), button.getX() * 2, button.getY() * 2));
        for (var row : result) require(screen.children().stream().anyMatch(child -> child instanceof Button button && button.getX() * 2 == row.x() && button.getY() * 2 == row.y()
                && button.getMessage().getString().equals(row.item().title())), "Rows must follow the issued order: " + row);
        return result;
    }
    private static boolean offered(Row row) { return !row.item().id().startsWith("operation:") || row.item().enabled(); }
    private static int shade(int argb, boolean offered) {
        return offered ? argb : argb & 0xFF000000 | (int)Math.round((argb >> 16 & 255) * .212671 + (argb >> 8 & 255) * .715160 + (argb & 255) * .072169) * 0x010101;
    }
    private static int distance(int first, int second) {
        int worst = 0;
        for (int shift = 0; shift < 24; shift += 8) worst = Math.max(worst, Math.abs((first >> shift & 255) - (second >> shift & 255)));
        return worst;
    }
    private static int over(int top, int base) {
        int alpha = top >>> 24, result = 0;
        for (int shift = 0; shift < 24; shift += 8) result |= Math.round(((top >> shift & 255) * alpha + (base >> shift & 255) * (255 - alpha)) / 255f) << shift;
        return result;
    }
    private static void buttons(ClientGameTestContext context, Row row, BufferedImage photo, int shift) {
        String path = "agency/operations/gfx_launch_operation_button_anim/";
        boolean green = List.of("PREPARED", "RUNNING", "COMPLETED").contains(row.stage()), moving = List.of("COLLECTING", "RUNNING").contains(row.stage());
        var frame = picture(context, path + (green ? "frame_1" : "frame_0"));
        var stripes = picture(context, path + "scroll");
        require(frame.getWidth() == AgencyOperationRow.BUTTON_WIDTH && frame.getHeight() == AgencyOperationRow.BUTTON_HEIGHT
                && stripes.getWidth() == AgencyOperationRow.STRIPE_WIDTH && stripes.getHeight() == AgencyOperationRow.STRIPE_HEIGHT, "Original button picture sizes changed");
        int striped = 0;
        for (int y = 0; y < frame.getHeight(); y++) for (int x = 0; x < frame.getWidth(); x++) {
            boolean inside = x >= 5 && x < 101 && y >= 6 && y < 32;
            if (frame.getRGB(x, y) >>> 24 != 255 || inside && y >= 10 && y < 29) continue;
            int expected = shade(frame.getRGB(x, y), offered(row));
            if (moving && inside) {
                int plain = expected;
                expected = over(stripes.getRGB(Math.floorMod(x - 5 - shift, stripes.getWidth()), y - 5), plain);
                if (distance(expected, plain) > 6) striped++;
            }
            int actual = photo.getRGB(row.x() + 395 + x, row.y() + 45 + y);
            require(distance(actual, expected) <= 3, "Button of a " + (row.stage().isEmpty() ? "new" : row.stage()) + " row differs from the original at " + x + "," + y + " shift " + shift
                    + ": " + Integer.toHexString(actual) + " instead of " + Integer.toHexString(expected));
        }
        require(moving == striped > 40, "Only collecting and running operations have moving stripes: " + row.stage() + " " + striped);
    }
    private static void background(ClientGameTestContext context, Row row, BufferedImage photo) {
        var plain = picture(context, "agency/ui/operation_row0");
        for (int y = 5; y < 44; y++) for (int x = 435; x < 462; x++) if (plain.getRGB(x, y) >>> 24 == 255)
            require(distance(photo.getRGB(row.x() + x, row.y() + y), shade(plain.getRGB(x, y), offered(row))) <= 2, "Every state keeps the first row picture: " + row.stage() + " " + x + "," + y);
        if (row.stage().equals("COMPLETED")) return;
        var icon = picture(context, row.item().texture() + "/frame_0");
        for (int y = 0; y < icon.getHeight(); y++) for (int x = 0; x < icon.getWidth(); x++) if (icon.getRGB(x, y) >>> 24 == 255)
            require(distance(photo.getRGB(row.x() + 10 + x, row.y() + 1 + y), shade(icon.getRGB(x, y), offered(row))) <= 2, "Operation picture must keep its original place and size: " + row.item().id() + " " + x + "," + y);
    }
    private static void completed(ClientGameTestContext context, List<Row> rows, BufferedImage photo) {
        var plain = picture(context, "agency/ui/operation_row0");
        Row running = rows.get(2), done = rows.get(0), risked = rows.get(1);
        for (var row : List.of(done, risked)) {
            int[] covered = new int[89];
            for (int y = 0; y < 89; y++) for (int x = 300; x < 394; x++)
                if (plain.getRGB(x, y) >>> 24 == 255 && distance(photo.getRGB(row.x() + x, row.y() + y), plain.getRGB(x, y)) > 2) covered[y]++;
            for (int y = 0; y < 89; y++) require(y >= 2 && y < 84 ? covered[y] > 94 / (y < 3 || y > 81 ? 8 : 4) : covered[y] == 0, "Completed mask must cover the original rows 2 to 83 only: " + y + " " + covered[y]);
        }
        int[] tint = new int[2];
        for (int i = 0; i < 2; i++) for (int y = 34; y < 48; y++) for (int x = 200; x < 390; x++) {
            int color = photo.getRGB((i == 0 ? done : risked).x() + x, (i == 0 ? done : risked).y() + y);
            tint[i] += (color >> 8 & 255) - (color >> 16 & 255);
        }
        require(tint[0] > 4 * Math.abs(tint[1]) && tint[0] > 190 * 14 * 4, "Green stripes mean success, grey ones a detected operative: " + tint[0] + " " + tint[1]);
        int name = 0, hidden = 0, numbers = 0, gold = 0;
        for (int y = 0; y < 89; y++) for (int x = 96; x < 390; x++) {
            boolean text = distance(photo.getRGB(running.x() + x, running.y() + y), TEXT) <= SHADE, same = distance(photo.getRGB(done.x() + x, done.y() + y), TEXT) <= SHADE;
            if (y < 40 && text) { name++; if (!same) hidden++; }
            if (y >= 50 && x < 240 && text) { numbers++; require(same, "Requirement numbers lie above the stripes: " + x + "," + y); }
            if (y >= 50 && x >= 240 && distance(photo.getRGB(done.x() + x, done.y() + y), GOLD) <= SHADE) gold++;
        }
        require(name > 100 && hidden > name / 4, "The operation name lies under the stripes: " + hidden + " of " + name);
        require(numbers > 40 && gold > 100, "Numbers and date stay readable: " + numbers + " " + gold);
        for (int y = 0; y < 89; y++) for (int x = 215; x < 390; x++) require(!warning(photo.getRGB(done.x() + x, done.y() + y)), "A clean operation has no warning mark");
        mark(risked, photo);
    }
    private static int[] bounds(Row row, BufferedImage photo, java.util.function.IntPredicate shown) {
        int[] found = {Integer.MAX_VALUE, Integer.MAX_VALUE, -1, -1};
        for (int y = 45; y < 84; y++) for (int x = 215; x < 390; x++) if (shown.test(photo.getRGB(row.x() + x, row.y() + y))) {
            found[0] = Math.min(found[0], x); found[1] = Math.min(found[1], y); found[2] = Math.max(found[2], x); found[3] = Math.max(found[3], y);
        }
        return found;
    }
    private static void mark(Row row, BufferedImage photo) {
        int[] mark = bounds(row, photo, AgencyOperationRowsTest::warning), date = bounds(row, photo, color -> distance(color, GOLD) <= SHADE);
        String places = "mark " + java.util.Arrays.toString(mark) + " date " + java.util.Arrays.toString(date);
        require(mark[2] >= 0 && mark[3] - mark[1] >= 14, "A detected operative must show the original warning mark: " + places);
        require(date[0] - mark[2] >= 5 && date[0] - mark[2] <= 7, "The warning mark stands right before the date: " + places);
        require(Math.abs(mark[1] + mark[3] - date[1] - date[3]) <= 2, "The warning mark and the date share their middle: " + places);
    }
    private static boolean warning(int color) { return (color >> 16 & 255) > (color >> 8 & 255) + 60 && (color >> 8 & 255) < 100 && (color & 255) < 100; }
    private static void countdown(ClientGameTestContext context, AgencyView view, Row row, BufferedImage photo, List<AgencyPayloads.Request> sent, int width) {
        int days = view.operations().stream().filter(value -> value.item().equals(row.item().id())).findFirst().orElseThrow().expires();
        var stopwatch = picture(context, "agency/operations/gfx_operation_ready_countdown_icon/frame_0");
        for (int y = 0; y < stopwatch.getHeight(); y++) for (int x = 0; x < stopwatch.getWidth(); x++) if (stopwatch.getRGB(x, y) >>> 24 == 255)
            require(distance(photo.getRGB(row.x() + 370 + x, row.y() + 5 + y), stopwatch.getRGB(x, y)) <= 2, "Prepared operation lost its stopwatch at " + x + "," + y);
        var regions = context.computeOnClient(client -> client.gui.screen().children().stream().filter(UiHoverRegion.class::isInstance).map(UiHoverRegion.class::cast)
                .filter(value -> value.getY() * 2 >= row.y() - 1 && value.getY() * 2 < row.y() + 88).map(value -> List.of(value.getMessage().getString(), Integer.toString(value.getX() + 4), Integer.toString(value.getY() + 4))).toList());
        require(regions.size() == 1 && regions.getFirst().getFirst().contains("§R" + days + "§!"), "Stopwatch tooltip must name the days left: " + regions);
        require(context.computeOnClient(client -> client.gui.screen().children().stream().filter(UiHoverRegion.class::isInstance).count()) == 1, "Only a prepared operation counts down");
        int tipX = Integer.parseInt(regions.getFirst().get(1)) * 2, tipY = Integer.parseInt(regions.getFirst().get(2)) * 2, red = 0;
        context.getInput().setCursorPos(tipX, tipY);
        context.waitTicks(3);
        var hovered = read(context.takeScreenshot("hoi-operation-countdown-" + width + "-gui2"));
        for (int y = tipY; y < tipY + 80; y++) for (int x = tipX + 20; x < tipX + 400; x++) if (warning(hovered.getRGB(x, y)) && !warning(photo.getRGB(x, y))) red++;
        require(red > 20, "The days left keep the original red: " + red);
        context.getInput().setCursorPos(width - 3, 3);
        context.runOnClient(client -> {
            click(client.gui.screen(), row.x() / 2.0 + 190, row.y() / 2.0 + 8, InputConstants.MOUSE_BUTTON_LEFT);
            require(client.gui.screen() instanceof AgencyOperation && sent.isEmpty(), "The stopwatch lets the row open its details");
            client.gui.setScreen(((AgencyOperation)client.gui.screen()).backdrop());
        });
        context.waitTicks(2);
    }
    private static void click(Screen screen, double x, double y, int button) {
        var event = new MouseButtonEvent(x, y, new MouseButtonInfo(button, 0));
        screen.mouseClicked(event, false);
        screen.mouseReleased(event);
    }
    private static void clicks(ClientGameTestContext context, AgencyView view, List<Row> rows, List<AgencyPayloads.Request> sent) {
        for (var row : rows) for (double[] at : new double[][]{{200, 24}, {249, 40}, {194, 24}, {225, 18}}) {
            context.setScreen(() -> new AgencyScreen(null, view.session(), view, sent::add));
            context.runOnClient(client -> {
                sent.clear();
                boolean button = row.stage().equals("COMPLETED") && at[0] >= 197.5 && at[1] >= 22.5;
                click(client.gui.screen(), row.x() / 2.0 + at[0], row.y() / 2.0 + at[1], InputConstants.MOUSE_BUTTON_LEFT);
                require(button ? client.gui.screen() instanceof AgencyScreen && sent.size() == 1 && sent.getFirst().item().equals(row.item().id())
                        : client.gui.screen() instanceof AgencyOperation && sent.isEmpty(), "Click at " + at[0] + "," + at[1] + " of a " + row.stage() + " row: " + sent + " " + client.gui.screen().getClass().getSimpleName());
            });
        }
        require(context.computeOnClient(client -> UiCommandLabels.text("PREPARE", "")).equals("준비하기"), "The original caption of a new operation is missing");
    }
}
