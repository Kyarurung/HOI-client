package dev.hoi.client.ui.industry;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;

public final class IndustryDivisionListTest {
    private static final int GUI = 2, BORDER = 6, WHITE = 170, GREEN = 8;
    private record Row(String name, int left, int top, int right, int bottom, int nameLeft, int windowLeft) {}
    private IndustryDivisionListTest() {}
    public static void run(ClientGameTestContext game, String shot, Screen screen, IndustryDivisionList list, boolean icons) {
        int[] corner = game.computeOnClient(client -> new int[]{client.getWindow().getScreenWidth() - 3, client.getWindow().getScreenHeight() - 3});
        game.getInput().setCursorPos(corner[0], corner[1]);
        game.waitTicks(3);
        var rows = game.computeOnClient(client -> screen.children().stream().filter(child -> child instanceof Button button && button.getHeight() == list.step()
                && button.getX() == list.frame().ix(8) && button.getRight() == Math.min(list.frame().ix(8 + list.rowWidth()), list.bar().x())
                && button.getY() >= list.bar().top() && button.getBottom() <= list.bar().bottom()).map(child -> (Button)child)
                .map(row -> new Row(shot + " / " + row.getMessage().getString(), row.getX() * GUI, row.getY() * GUI, row.getRight() * GUI, row.getBottom() * GUI,
                        row.getX() * GUI + Math.round(list.nameX() * list.frame().scale() * GUI), Math.round(list.frame().x(BORDER) * GUI))).toList());
        if (rows.isEmpty()) throw new AssertionError("The open list must show whole rows: " + shot);
        try {
            var image = ImageIO.read(game.takeScreenshot(shot).toFile());
            for (var row : rows) {
                String name = row.name();
                int left = row.left(), top = row.top(), right = row.right(), bottom = row.bottom(), nameLeft = row.nameLeft(), windowLeft = row.windowLeft();
                double middle = (top + bottom) / 2.0;
                IntPredicate white = rgb -> Math.min(rgb >> 16 & 255, Math.min(rgb >> 8 & 255, rgb & 255)) >= WHITE;
                IntPredicate green = rgb -> (rgb >> 8 & 255) - Math.max(rgb >> 16 & 255, rgb & 255) >= GREEN;
                int[] text = IntStream.range(top, bottom).filter(y -> IntStream.range(nameLeft, right).anyMatch(x -> white.test(image.getRGB(x, y)))).toArray();
                if (text.length == 0 || Math.abs((text[0] + text[text.length - 1] + 1) / 2.0 - middle) > 1)
                    throw new AssertionError("The name must sit in the vertical middle of its row: " + name + " " + (text.length == 0 ? "empty" : text[0] + ".." + (text[text.length - 1] + 1)) + " middle " + middle);
                int[] across = IntStream.range(windowLeft, right).filter(x -> IntStream.range(top, bottom).anyMatch(y -> green.test(image.getRGB(x, y)))).toArray();
                if (!icons) {
                    if (across.length > 0) throw new AssertionError("A name row has no unit icon: " + name);
                    continue;
                }
                int[] down = IntStream.range(top, bottom).filter(y -> IntStream.range(windowLeft, nameLeft).anyMatch(x -> green.test(image.getRGB(x, y)))).toArray();
                if (across.length == 0) throw new AssertionError("The unit icon must be visible: " + name);
                int first = IntStream.range(nameLeft - 2, right).filter(x -> IntStream.range(top, bottom).anyMatch(y -> white.test(image.getRGB(x, y)))).findFirst().orElseThrow();
                String box = " icon " + across[0] + ".." + (across[across.length - 1] + 1) + " x " + down[0] + ".." + (down[down.length - 1] + 1) + " row " + left + ".." + right + " x " + top + ".." + bottom + " name " + first;
                if (across[0] < left + 4 || down[0] < top + 4 || down[down.length - 1] >= bottom - 4) throw new AssertionError("The unit icon must stay inside its row: " + name + box);
                if (across[across.length - 1] + 1 >= first) throw new AssertionError("The unit icon must not touch the name: " + name + box);
                if (Math.abs((down[0] + down[down.length - 1] + 1) / 2.0 - middle) > 1) throw new AssertionError("The unit icon must sit in the vertical middle of its row: " + name + box);
            }
        } catch (IOException error) { throw new UncheckedIOException(error); }
    }
}
