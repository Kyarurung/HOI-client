package dev.hoi.client.screen.politics;

import dev.hoi.protocol.dialog.DialogPayloads;
import dev.hoi.protocol.dialog.DialogView;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import com.mojang.blaze3d.platform.InputConstants;

public final class PoliticsSpiritTest {
    private static final int[][] SIZES = {{1280, 720}, {1920, 1080}, {2560, 1440}};
    private PoliticsSpiritTest() {}
    public static void run(ClientGameTestContext context, DialogView quote, Screen parent) {
        var repeated = new ArrayList<DialogView.Tile>();
        for (int copy = 0; copy < 3; copy++) repeated.addAll(quote.tiles());
        var longer = new DialogView(quote.token(), quote.revision(), quote.kind(), quote.title(), quote.subtitle(), quote.body(), quote.flag(), quote.image(), quote.sound(), repeated, quote.choices());
        for (int[] size : SIZES) {
            context.getInput().resizeWindow(size[0], size[1]);
            context.setScreen(() -> new PoliticsChoice(quote, parent));
            context.getInput().setCursorPos(size[0] - 4, size[1] - 4);
            context.waitTicks(3);
            var photo = photo(context, "hoi-officer-spirit-layout-" + size[0] + "-gui2");
            context.runOnClient(client -> {
                var screen = screen(client);
                var rows = rows(screen);
                if (rows.size() != quote.tiles().size()) throw new AssertionError("Every spirit is offered: " + rows.size());
                beside(screen);
                aligned(photo, rows);
            });
            context.setScreen(() -> new PoliticsChoice(longer, parent));
            context.waitTicks(3);
            context.runOnClient(client -> {
                var screen = screen(client);
                var bar = screen.bar();
                if (bar.maximum() == 0) throw new AssertionError("A long spirit list scrolls");
                beside(screen);
                press(screen, bar.x() + 4, bar.top() + 12);
                screen.mouseDragged(new MouseButtonEvent(bar.x() + 4, bar.bottom() - 9, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), 0, 0);
                screen.mouseReleased(new MouseButtonEvent(bar.x() + 4, bar.bottom() - 9, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)));
                beside(screen);
                var last = rows(screen).getLast();
                int full = rows(screen).stream().mapToInt(PoliticsSpiritButton::getHeight).max().orElseThrow();
                if (!last.getMessage().getString().equals(repeated.getLast().name()) || last.getHeight() != full)
                    throw new AssertionError("Dragging to the end shows the whole last spirit: " + last.getMessage().getString() + " " + last.getHeight() + "/" + full);
            });
            context.waitTicks(1);
            photo(context, "hoi-officer-spirit-scrolled-" + size[0] + "-gui2");
            context.runOnClient(client -> {
                var screen = screen(client);
                var bar = screen.bar();
                for (int click = 0; click < repeated.size(); click++) press(screen, bar.x() + 4, bar.top() + 2);
                if (!rows(screen).getFirst().getMessage().getString().equals(quote.tiles().getFirst().name())) throw new AssertionError("The upper arrow returns to the first spirit");
                screen.mouseScrolled(bar.x() - 20, bar.top() + 20, 0, -1);
                if (rows(screen).getFirst().getHeight() >= rows(screen).get(2).getHeight()) throw new AssertionError("One wheel step moves half a row and cuts the first row at the list edge");
            });
        }
        var sent = new ArrayList<DialogPayloads.Action>();
        var issued = quote.issued(UUID.randomUUID().toString(), 1);
        context.setScreen(() -> new PoliticsChoice(issued, parent, sent::add));
        context.waitTicks(1);
        context.runOnClient(client -> {
            screen(client).keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 0, 0));
            if (client.gui.screen() != parent || sent.size() != 1 || !sent.getFirst().choice().isEmpty()) throw new AssertionError("Escape closes the spirit window without a choice: " + sent);
        });
    }
    private static PoliticsChoice screen(Minecraft client) { return (PoliticsChoice)client.gui.screen(); }
    private static List<PoliticsSpiritButton> rows(PoliticsChoice screen) {
        return screen.children().stream().filter(PoliticsSpiritButton.class::isInstance).map(PoliticsSpiritButton.class::cast).toList();
    }
    private static void press(PoliticsChoice screen, double x, double y) {
        var event = new MouseButtonEvent(x, y, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
        screen.mouseClicked(event, false);
        if (y < screen.bar().top() + 8) screen.mouseReleased(event);
    }
    private static void beside(PoliticsChoice screen) {
        for (var row : rows(screen)) if (row.getX() + row.getWidth() > screen.bar().x() || row.getY() < screen.bar().top() || row.getY() + row.getHeight() > screen.bar().bottom())
            throw new AssertionError("A spirit row stays inside the list and left of its scroll bar: " + row.getMessage().getString());
    }
    private static void aligned(BufferedImage photo, List<PoliticsSpiritButton> rows) {
        for (int column = 0; column < 2; column++) {
            int side = column;
            var edges = IntStream.range(0, rows.size()).filter(i -> i % 2 == side).map(i -> edge(photo, rows.get(i))).boxed().distinct().toList();
            if (edges.size() > 1) throw new AssertionError("The chosen cell stands in line with its column: " + edges);
        }
    }
    private static int edge(BufferedImage photo, PoliticsSpiritButton row) {
        int y = row.getY() * 2 + row.getHeight();
        for (int x = row.getX() * 2 - 12; x < row.getX() * 2 + 12; x++) {
            int color = photo.getRGB(x, y), light = (color >> 16 & 255) + (color >> 8 & 255) + (color & 255);
            if (light > 100) return x;
        }
        throw new AssertionError("The spirit cell has a visible border: " + row.getMessage().getString());
    }
    private static BufferedImage photo(ClientGameTestContext context, String name) {
        try { return javax.imageio.ImageIO.read(context.takeScreenshot(name).toFile()); }
        catch (java.io.IOException error) { throw new java.io.UncheckedIOException(error); }
    }
}
