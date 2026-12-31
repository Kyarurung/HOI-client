package dev.hoi.client.screen.agency;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import dev.hoi.protocol.agency.AgencyPayloads;
import dev.hoi.protocol.agency.AgencyView;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.resources.Identifier;

public final class AgencyCandidateFlagsTest {
    private static final List<String> COUNTRIES = List.of("KOR", "PRK", "JAP", "PRC", "USA", "GER");
    private static final List<String> NAMES = List.of("대한민국", "조선민주주의인민공화국", "일본국", "중화인민공화국", "미합중국", "독일 연방공화국");
    private static final int[] COUNTS = {1, 2, 3, 6};
    private static final int CELL_LEFT = 436, CELL_RIGHT = 502, CELL_TOP = 16, CELL_BOTTOM = 40;
    private record Row(int x, int y) {}
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    public static JsonArray flags(AgencyView.Nationality own, int count) {
        var result = new JsonArray();
        for (int i = 0; i < count; i++) result.add(new Gson().toJsonTree(new AgencyView.Nationality(COUNTRIES.get(i), own.tooltip().replace(NAMES.getFirst(), NAMES.get(i)))));
        return result;
    }
    private static AgencyView flagged(AgencyView view) {
        var json = new Gson().toJsonTree(view).getAsJsonObject();
        for (int i = 0; i < COUNTS.length; i++) {
            var issued = view.candidates().get(i).nationalities();
            require(issued.size() == 1 && issued.getFirst().country().equals("KOR") && issued.getFirst().tooltip().contains(NAMES.getFirst()), "The server names the operative's own country: " + issued);
            json.getAsJsonArray("candidates").get(i).getAsJsonObject().add("nationalities", flags(issued.getFirst(), COUNTS[i]));
        }
        return new AgencyPayloads.Response(json.toString()).view();
    }
    private static BufferedImage background(ClientGameTestContext context) {
        return context.computeOnClient(client -> {
            try (var input = client.getResourceManager().getResourceOrThrow(Identifier.parse("hoi:textures/gui/commander/ui/army.png")).open()) { return ImageIO.read(input); }
            catch (IOException failure) { throw new UncheckedIOException(failure); }
        });
    }
    static void run(ClientGameTestContext context, AgencyView source, int width) {
        var view = flagged(source);
        context.setScreen(() -> new AgencyCandidates(new AgencyScreen(null, view.session(), view, request -> {}), view, id -> { throw new AssertionError("Looking at flags cannot hire"); }));
        context.getInput().setCursorPos(3, 3);
        context.waitTicks(2);
        BufferedImage photo;
        try { photo = ImageIO.read(context.takeScreenshot("hoi-agency-candidate-nationalities-" + width + "-gui2").toFile()); }
        catch (IOException failure) { throw new UncheckedIOException(failure); }
        var rows = context.computeOnClient(client -> client.gui.screen().children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(button -> button.getWidth() == 255 && button.getHeight() == 49).map(button -> new Row(button.getX() * 2, button.getY() * 2)).toList());
        require(rows.size() == COUNTS.length, "One row for each number of nationalities: " + rows);
        var plain = background(context);
        for (int i = 0; i < COUNTS.length; i++) {
            int left = CELL_RIGHT, right = CELL_LEFT, top = CELL_BOTTOM, bottom = CELL_TOP;
            for (int y = CELL_TOP; y < CELL_BOTTOM; y++) for (int x = CELL_LEFT; x < CELL_RIGHT; x++) {
                int first = photo.getRGB(rows.get(i).x() + x, rows.get(i).y() + y), second = plain.getRGB(x, y), worst = 0;
                for (int shift = 0; shift < 24; shift += 8) worst = Math.max(worst, Math.abs((first >> shift & 255) - (second >> shift & 255)));
                if (worst <= 40) continue;
                left = Math.min(left, x); right = Math.max(right, x + 1); top = Math.min(top, y); bottom = Math.max(bottom, y + 1);
            }
            int count = COUNTS[i];
            require(left == AgencyNationalities.left(0, count) && right == AgencyNationalities.right(count - 1, count) && top == AgencyNationalities.TOP && bottom == AgencyNationalities.TOP + AgencyNationalities.HEIGHT,
                    count + " flags must fill " + AgencyNationalities.left(0, count) + ".." + AgencyNationalities.right(count - 1, count) + " in the middle of the cell: x " + left + ".." + right + " y " + top + ".." + bottom);
        }
        if (width != 2560) return;
        context.getInput().setCursorPos(rows.get(2).x() + AgencyNationalities.left(1, 3) + 5, rows.get(2).y() + 27);
        context.waitTicks(2);
        context.takeScreenshot("hoi-agency-candidate-nationality-tooltip-" + width + "-gui2");
        context.waitTicks(28);
        context.takeScreenshot("hoi-agency-candidate-nationality-tooltip-full-" + width + "-gui2");
        context.getInput().setCursorPos(3, 3);
    }
}
