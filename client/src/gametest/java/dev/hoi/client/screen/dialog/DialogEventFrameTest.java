package dev.hoi.client.screen.dialog;

import dev.hoi.client.ui.UiNativeFont;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.protocol.dialog.DialogView;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.InputStreamReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public final class DialogEventFrameTest {
    record Example(String name, String id, DialogView view) {}
    record Fixtures(List<Example> cases) {}
    public static void showHudFixture(ClientGameTestContext context) {
        var input=Objects.requireNonNull(DialogEventFrameTest.class.getResourceAsStream("/event-frame-fixtures.json"));
        var examples=new Gson().fromJson(new InputStreamReader(input,StandardCharsets.UTF_8),Fixtures.class).cases();
        var view=examples.stream().map(Example::view).filter(v->v.kind()==DialogView.Kind.EVENT).findFirst().orElseThrow();
        context.setScreen(()->new DialogScreen(view,(v,choice)->{}));
    }
    public static void run(ClientGameTestContext context) {
        var input = Objects.requireNonNull(DialogEventFrameTest.class.getResourceAsStream("/event-frame-fixtures.json"));
        var examples = new Gson().fromJson(new InputStreamReader(input, StandardCharsets.UTF_8), Fixtures.class).cases();
        var breaks = new Gson().fromJson(new InputStreamReader(Objects.requireNonNull(DialogEventFrameTest.class.getResourceAsStream("/event-line-breaks.json")), StandardCharsets.UTF_8), JsonObject.class);
        var measurements = new LinkedHashMap<String, Object>();
        DialogScreenChecks.choicePages(context);
        for (int[] size : new int[][]{{2560, 1440}, {1280, 720}}) {
            context.getInput().resizeWindow(size[0], size[1]);
            context.runOnClient(c -> c.options.guiScale().set(2));
            context.getInput().setCursorPos(10, 10);
            for (var example : examples) {
                var sent = new ArrayList<String>();
                var view = example.view().issued(UUID.randomUUID().toString(), 7);
                context.setScreen(() -> new DialogScreen(view) {
                    @Override protected void choose(String choice) { sent.add(view().token() + "/" + view().revision() + "/" + choice); }
                });
                context.runOnClient(c -> c.gui.screen().setFocused(null));
                context.getInput().setCursorPos(10, 10);
                context.waitTicks(4);
                int[] panel = context.computeOnClient(c -> {
                    var screen = (DialogScreen)c.gui.screen();
                    check(c.getWindow().getGuiScale() == 2, "Effective GUI scale 2 is required");
                    check(screen.panelLeft() >= 0 && screen.panelTop() >= 0 && screen.panelLeft() + screen.panelWidth() <= screen.width
                            && screen.panelTop() + screen.panelHeight() <= screen.height, "Entire source frame must fit on screen: " + example.id());
                    check(UiNativeFont.of(screen.getFont()) == (view.kind() == DialogView.Kind.SUPER_EVENT ? UiNativeFont.VCR02_16 : UiNativeFont.ELECTRO), "Event bodies use their original font: " + example.id());
                    if (view.kind() != DialogView.Kind.SUPER_EVENT && screen.panelHeight() + 16 <= screen.height)
                        check(screen.panelTop() == (screen.height - screen.panelHeight()) / 2, "National and news events are vertically centred: " + example.id());
                    if (size[0] == 2560 && view.kind() == DialogView.Kind.SUPER_EVENT) {
                        int[] offset = UiAssets.eventSuperOffset(view.image());
                        check(screen.panelLeft() == screen.width / 2 + (int)Math.round(offset[0] * .5)
                                && screen.panelTop() == screen.height / 2 + (int)Math.round(offset[1] * .5), "Native 982x594 root center and TFRKP show offset retained");
                    }
                    check(screen.bodyViewportHeight() >= screen.pitch(), "Visible body line must remain available");
                    int[] body = screen.eventBodyBounds(), picture = screen.eventPictureBounds(), title = screen.eventHeadingBounds();
                    if (size[0] == 2560 && breaks.has(example.name())) {
                        var original = breaks.getAsJsonArray(example.name()).asList().stream().map(JsonElement::getAsString).toList();
                        var drawn = screen.bodyRows().stream().map(row -> written(row.line())).toList();
                        check(drawn.equals(original), "The body breaks its lines where the original photo does: " + example.id() + " " + drawn);
                    }
                    check(title[1] + title[3] <= (view.kind() == DialogView.Kind.GLOBAL_EVENT ? picture[1] : body[1]), "Title must clear body and picture");
                    check(screen.titleFace() == (view.kind() == DialogView.Kind.SUPER_EVENT ? UiNativeFont.VCR02_20 : view.kind() == DialogView.Kind.GLOBAL_EVENT ? UiNativeFont.KENYAN_28 : UiNativeFont.ELECTRO_20), "Event titles use their original font: " + example.id());
                    if (view.kind() != DialogView.Kind.SUPER_EVENT) check(title[3] >= screen.eventTitleHeight(title[2]), "National and news titles show every wrapped line: " + example.id());
                    if (view.kind() == DialogView.Kind.EVENT) check(body[1] - title[1] - title[3] >= screen.pitch(), "A blank row separates the national event title from its body");
                    var buttons = choiceButtons(screen, view);
                    if (view.kind() == DialogView.Kind.GLOBAL_EVENT) {
                        check(buttons.getFirst().getY() == body[1] + body[3] + (int)Math.round(18 * screen.frameScale()), "News choices follow the visible description with 20 native pixels to the visible sprite edge");
                        check(body[3] % screen.pitch() == 0, "News starts with complete body lines");
                        check(buttons.getLast().getBottom() <= screen.panelTop() + (int)Math.round(800 * screen.frameScale()), "News choices clear the bottom paper fade");
                    }
                    check(buttons.stream().map(Button::getX).distinct().count() == 1, "Original choices use one column");
                    for (var b : buttons) {
                        check(b.getY() >= body[1] + body[3], "Choices must clear body viewport");
                        if (view.kind() == DialogView.Kind.EVENT) check(b.getBottom() <= picture[1], "National event picture follows every visible choice");
                        check(b.getX() >= screen.panelLeft() && b.getRight() <= screen.panelLeft() + screen.panelWidth()
                                && b.getBottom() <= screen.panelTop() + screen.panelHeight(), "Choice must stay in its frame");
                        if (view.kind() == DialogView.Kind.SUPER_EVENT) { check(b.getHeight() == (int)Math.round(35 * screen.frameScale()), "A super event button keeps its original single-line height"); continue; }
                        var face = UiNativeFont.HOI_20BS;
                        var lines = dev.hoi.client.ui.tooltip.Tooltips.split(face.font(), dev.hoi.client.ui.tooltip.Tooltips.officerText(b.getMessage().getString()), Math.max(1, b.getWidth() - 6));
                        check(lines.size() * face.line() <= b.getHeight() - 2, "Every option line fits its background");
                        var rendered = new StringBuilder();
                        for (var line : lines) {
                            check(face.font().width(line) <= b.getWidth() - 6, "Choice text stays inside its background");
                            line.accept((index, style, point) -> { if (!Character.isWhitespace(point)) rendered.appendCodePoint(point); return true; });
                        }
                        check(rendered.toString().equals(b.getMessage().getString().replaceAll("\\s", "")), "Every choice character and punctuation retained");
                    }
                    if (!view.image().isEmpty()) {
                        int[] source = UiAssets.eventImageSize(view.image());
                        check(source[0] > 0 && source[1] > 0 && picture[2] > 0 && picture[3] > 0, "Source image dimensions available");
                        check(Math.abs(picture[2] / (double)picture[3] - source[0] / (double)source[1]) <= 2.0 / picture[3], "Original image ratio retained");
                    } else check(picture[2] == 0 && picture[3] == 0, "Missing source image stays empty");
                    measurements.put(example.name() + "-" + size[0], Map.of("id", example.id(), "panelGui", new int[]{screen.panelLeft(), screen.panelTop(), screen.panelWidth(), screen.panelHeight()},
                            "titleGui", title, "bodyGui", body, "pictureGui", picture, "scale", screen.frameScale(), "choicesGui", boxes(buttons),
                            "bodyLines", screen.bodyRows().size(), "bodyScrollPixels", screen.bodyBar().maximum()));
                    return new int[]{screen.panelLeft() * 2, screen.panelTop() * 2, screen.panelWidth() * 2, screen.panelHeight() * 2};
                });
                capture(context, "hoi-event-frame-" + example.name() + "-" + size[0] + "-gui2", panel);
                context.runOnClient(c -> {
                    var screen = (DialogScreen)c.gui.screen();
                    var reached = new LinkedHashSet<String>();
                    for (int page = 0; page < 24; page++) {
                        var buttons = choiceButtons(screen, view);
                        reached.addAll(screen.displayedEventChoices());
                        var next = screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                                .filter(b -> b.getMessage().getString().equals("다음 선택지")).findFirst();
                        if (next.isEmpty()) break;
                        var b = next.get();
                        screen.mouseClicked(mouse(b, InputConstants.MOUSE_BUTTON_RIGHT), false);
                        check(choiceButtons(screen, view).equals(buttons), "Right click does not turn a page");
                        screen.mouseClicked(mouse(b, InputConstants.MOUSE_BUTTON_LEFT), false);
                    }
                    check(reached.size() == view.choices().size(), "All source options must be reachable");
                    int[] body = screen.eventBodyBounds(), picture = screen.eventPictureBounds();
                    var choices = boxes(choiceButtons(screen, view));
                    check(!screen.mouseScrolled(picture[0], picture[1], 0, -100), "Picture does not scroll the body");
                    int maximum = Math.max(0, screen.bodyContentHeight() - body[3]);
                    check(view.kind() == DialogView.Kind.SUPER_EVENT ? body[3] == Math.max(screen.pitch(), screen.bodyContentHeight()) : body[3] % screen.pitch() == 0, "Body viewport contains complete lines");
                    screen.mouseScrolled(body[0] + 1, body[1] + 1, 0, -1);
                    check(screen.scrollOffset() % screen.pitch() == 0, "Wheel scrolling cannot clip a partial first line");
                    if (maximum > 0) {
                        check(screen.keyPressed(new KeyEvent(InputConstants.KEY_END, 0, 0)) && screen.scrollOffset() == maximum, "End exposes the last complete source line");
                        check(body[1] + screen.bodyContentHeight() - screen.pitch() - screen.scrollOffset() >= body[1]
                                && body[1] + screen.bodyContentHeight() - screen.scrollOffset() <= body[1] + body[3], "Final glyph row clears scissor bounds");
                        check(screen.keyPressed(new KeyEvent(InputConstants.KEY_HOME, 0, 0)) && screen.scrollOffset() == 0, "Home returns to the first line");
                        screen.keyPressed(new KeyEvent(InputConstants.KEY_PAGEDOWN, 0, 0));
                        check(screen.scrollOffset() == Math.min(maximum, body[3]), "PageDown advances by a complete viewport");
                        screen.keyPressed(new KeyEvent(InputConstants.KEY_PAGEUP, 0, 0));
                        check(screen.scrollOffset() == 0 && sent.isEmpty(), "Reading controls never choose an option");
                        int bar = body[0] + body[2] + 4, bottom = body[1] + body[3];
                        check(body[3] >= 24, "The text slider needs room for its arrows and its handle: " + body[3]);
                        check(screen.mouseClicked(mouse(bar, bottom - 4), false) && screen.scrollOffset() == screen.pitch(), "The lower arrow moves one line");
                        screen.mouseDragged(mouse(bar, bottom - 9), 0, 0);
                        check(screen.scrollOffset() == screen.pitch(), "An arrow does not start dragging");
                        check(screen.mouseClicked(mouse(bar, body[1] + 4), false) && screen.scrollOffset() == 0, "The upper arrow moves back");
                        check(screen.mouseClicked(mouse(bar, bottom - 9), false) && screen.scrollOffset() == maximum, "The end of the track shows the last line");
                        check(screen.mouseDragged(mouse(bar, body[1] - 40), 0, 0) && screen.scrollOffset() == 0, "Dragging past the top shows the first line");
                        check(screen.mouseReleased(mouse(bar, body[1])), "The handle can be released outside the bar");
                        screen.mouseDragged(mouse(bar, bottom), 0, 0);
                        check(screen.scrollOffset() == 0 && sent.isEmpty(), "A released handle stays");
                    }
                    screen.mouseScrolled(body[0] + 1, body[1] + 1, 0, -100);
                    check(screen.scrollOffset() == maximum, "All source text remains reachable by wheel");
                    if (view.kind() == DialogView.Kind.SUPER_EVENT) check(maximum == 0, "A super event shows its whole quote without scrolling: " + example.id());
                    if (example.name().equals("national-long-body") && size[1] < 1440)
                        check(screen.scrollOffset() > 0, "Long body scrolls");
                    check(Arrays.equals(picture, screen.eventPictureBounds()) && choices.equals(boxes(choiceButtons(screen, view))), "Body scrolling leaves picture and choices fixed");
                    var first = choiceButtons(screen, view).getFirst();
                    screen.mouseClicked(mouse(first, InputConstants.MOUSE_BUTTON_RIGHT), false);
                    check(sent.isEmpty(), "Right click cannot choose an event option");
                    screen.mouseDragged(mouse(first, InputConstants.MOUSE_BUTTON_RIGHT), 10, 10);
                    check(sent.isEmpty(), "Dragging cannot submit an option");
                    first.active = false;
                    screen.mouseClicked(mouse(first, InputConstants.MOUSE_BUTTON_LEFT), false);
                    check(sent.isEmpty(), "Disabled option cannot submit");
                    first.active = true;
                    screen.mouseClicked(mouse(first, InputConstants.MOUSE_BUTTON_LEFT), false);
                    check(sent.size() == 1 && sent.getFirst().startsWith(view.token() + "/7/"), "Left click retains issued token/revision");
                    screen.mouseClicked(mouse(first, InputConstants.MOUSE_BUTTON_LEFT), true);
                    check(sent.size() == 2 && sent.getFirst().equals(sent.getLast()), "Repeated click cannot invent another option or revision");
                    screen.update(view.issued(view.token(), 6));
                    check(screen.view().revision() == 7, "Stale response rejected");
                    screen.setFocused(null);
                });
                context.getInput().setCursorPos(10, 10);
                context.waitTicks(3);
                capture(context, "hoi-event-frame-" + example.name() + "-" + size[0] + "-gui2-scrolled-last-page", panel);
                context.runOnClient(c -> {
                    var screen = (DialogScreen)c.gui.screen();
                    screen.setFocused(null);
                    screen.keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 0, 0));
                    check(c.gui.screen() == null && (view.kind() == DialogView.Kind.SUPER_EVENT ? sent.getLast().equals(view.token() + "/7/") : sent.size() == 2), "Esc minimizes answerable events without sending an empty choice; super events retain dismissal");
                });
            }
        }
        measurements.put("superEvents", superEvents(context));
        try { Files.writeString(Path.of("event-frame-measurements.json"), new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(measurements), StandardCharsets.UTF_8); }
        catch (IOException error) { throw new UncheckedIOException(error); }
        var json = new Gson().toJsonTree(examples.stream().map(Example::view).filter(v -> v.kind() == DialogView.Kind.EVENT).findFirst().orElseThrow()).getAsJsonObject();
        json.addProperty("body", "§Y경애하는 주석 동지께,§!\n\n\n£MSS_event_texticon\n\n\n\n\n경의를 표하며,\n\n£GFX_china_communist_texticon\n\n£GFX_The_JoongAng");
        json.getAsJsonArray("choices").get(0).getAsJsonObject().addProperty("tooltip", "TFR KOREA PLUS 개발팀은 당신의 §Y\"코리아 플러스\"§! 플레이에 감사드리며, §7좋은 경험§!이 되셨길 바랍니다!\n\n\n\n\n£GFX_kor_ending_ten_texticon\n\n\n\n\n\n§g이 앞에 펼쳐진 미래에는, 무한의 가능성이 있으니까요!§!");
        var imageView = new Gson().fromJson(json, DialogView.class).issued(UUID.randomUUID().toString(), 7);
        context.getInput().resizeWindow(2560, 1440);
        context.setScreen(() -> new DialogScreen(imageView, (v, choice) -> {}));
        context.waitTicks(4);
        context.runOnClient(c -> {
            var rows = ((DialogScreen)c.gui.screen()).bodyRows();
            var images = rows.stream().filter(r -> r.image() != null).toList();
            check(images.stream().map(DialogScreen.BodyRow::image).toList().equals(List.of("keywords/source/mss_event_texticon", "keywords/source/china_communist_texticon")) && images.getFirst().width() >= 100, "A body line holding only a tall image is drawn as that image at its source size: " + images);
            check(rows.stream().map(row -> row.image() != null ? "image" : c.gui.screen().getFont().width(row.line()) > 0 ? "text" : "").toList().equals(List.of("text", "", "image", "", "text", "", "image", "", "text")), "Each image is one paragraph separated by one blank line and a one-line logo stays in the text: " + rows);
        });
        context.takeScreenshot("hoi-event-inline-image-2560-gui2");
        int[] ending = context.computeOnClient(c -> { var button = choiceButtons((DialogScreen)c.gui.screen(), imageView).getFirst(); return new int[]{button.getX() * 2 + button.getWidth(), button.getY() * 2 + button.getHeight()}; });
        context.getInput().setCursorPos(ending[0], ending[1]);
        context.waitTicks(4);
        context.runOnClient(c -> {
            var tooltip = ((DialogScreen)c.gui.screen()).tooltipBounds();
            check(tooltip != null && tooltip.width() == 150 && tooltip.height() >= 64, "The Korean ending picture must fill the width of its tooltip: " + tooltip);
        });
        context.takeScreenshot("hoi-event-ending-tooltip-2560-gui2");
        for (var shot : Map.of("national-max", 7, "national-four", 4, "news-four", 4).entrySet()) {
            var paged = DialogScreenChecks.limited(examples.stream().filter(e -> e.name().equals(shot.getKey())).findFirst().orElseThrow().view(), shot.getValue());
            DialogScreenChecks.capturePages(context, () -> new DialogScreen(paged, (v, choice) -> {}), "hoi-event-pages-" + shot.getKey() + "-2560-gui2", shot.getValue() == 7 ? 3 : 2);
        }
        context.setScreen(() -> null);
        context.getInput().resizeWindow(1600, 1000);
        context.waitTicks(3);
    }
    private static String written(net.minecraft.util.FormattedCharSequence line) {
        var text = new StringBuilder();
        line.accept((index, style, point) -> { text.appendCodePoint(point); return true; });
        return text.toString().strip();
    }
    private record SuperText(String id, String title, String body, String button, String image) {
        DialogView view(int choices) {
            return new DialogView(UUID.randomUUID().toString(), 7, DialogView.Kind.SUPER_EVENT, title, "", body, "", image, "", List.of(),
                    java.util.stream.IntStream.range(0, choices).mapToObj(i -> new DialogView.Choice("c" + i, button)).toList());
        }
    }
    private static List<Map<String, Object>> superEvents(ClientGameTestContext context) {
        var input = Objects.requireNonNull(DialogEventFrameTest.class.getResourceAsStream("/super-event-texts.json"));
        var texts = List.of(new Gson().fromJson(new InputStreamReader(input, StandardCharsets.UTF_8), SuperText[].class));
        var measured = new ArrayList<Map<String, Object>>();
        for (int[] size : new int[][]{{2560, 1440}, {1280, 720}}) {
            context.getInput().resizeWindow(size[0], size[1]); context.getInput().setCursorPos(10, 10); context.waitTicks(3);
            context.runOnClient(c -> {
                for (var text : texts) for (int choices : new int[]{1, 2}) {
                    var screen = new DialogScreen(text.view(choices), (v, choice) -> {});
                    c.gui.setScreen(screen);
                    int[] body = screen.eventBodyBounds(), title = screen.eventHeadingBounds();
                    var buttons = screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).toList();
                    var button = buttons.getFirst();
                    double scale = screen.frameScale(); int left = screen.panelLeft(), top = screen.panelTop();
                    double written = UiNativeFont.VCR02_16.font().width(dev.hoi.client.ui.tooltip.Tooltips.officerText(text.button()));
                    int original = (int)Math.round(300 * scale), middle = left + (int)Math.round(350 * scale) + original / 2;
                    check(buttons.size() == choices && body[3] == screen.bodyContentHeight() && screen.bodyBar().maximum() == 0, "Every line of a super event quote is visible without a scroll bar: " + text.id());
                    check(body[1] >= title[1] + title[3] && body[1] - Math.round(23 * scale) >= top + Math.round(72 * scale), "A raised quote box stays below the title: " + text.id());
                    check(body[1] + body[3] <= button.getY() && body[1] + body[3] <= top + Math.round(570 * scale), "A super event quote ends above the lower plate and its button: " + text.id());
                    screen.mouseScrolled(body[0] + 1, body[1] + 1, 0, -100);
                    check(screen.scrollOffset() == 0, "The wheel never moves a super event quote: " + text.id());
                    check(written <= button.getWidth() - 6 - 2 * Math.floor(15 * scale) && (button.getWidth() == original || button.getWidth() <= written + 2 * 15 * scale + 10), "A super event button is as wide as its text plus the original margins: " + text.id() + " " + written + "/" + button.getWidth());
                    check(button.getWidth() >= original && Math.abs(button.getX() + button.getWidth() / 2.0 - middle) <= 1, "A super event button stays centred and never narrower than the original: " + text.id());
                    check(button.getHeight() == (int)Math.round(35 * scale) && button.getBottom() <= top + screen.panelHeight(), "A super event button keeps its original height: " + text.id());
                    check(button.getX() >= left + Math.round(115 * scale) && button.getRight() <= left + Math.round(887 * scale), "A super event button fits the lower plate: " + text.id() + " " + button.getWidth());
                    check(choices == 1 || button.getBottom() <= buttons.getLast().getY() && buttons.getLast().getBottom() <= top + screen.panelHeight(), "Super event choices and the page button do not overlap: " + text.id());
                    if (choices == 1) measured.add(Map.of("id", text.id(), "window", size[0], "button", text.button(), "textPixels", Math.round(written * 2), "buttonPixels", button.getWidth() * 2, "platePixels", Math.round(772 * scale * 2), "quoteLines", screen.bodyRows().size(), "raisedPixels", 2 * Math.max(0, top + (int)Math.round(435 * scale) - body[1])));
                }
            });
            for (String id : List.of("tfr_se_kor_pdto_win_army", "PRC_eadi_victory_super_event", "SOV_30_days_war_super_flag")) {
                var text = texts.stream().filter(t -> t.id().equals(id)).findFirst().orElseThrow();
                context.setScreen(() -> new DialogScreen(text.view(1), (v, choice) -> {}));
                context.runOnClient(c -> c.gui.screen().setFocused(null)); context.waitTicks(4);
                int[] box = context.computeOnClient(c -> { var b = (Button)c.gui.screen().children().getFirst(); return new int[]{b.getX() * 2, b.getY() * 2, b.getRight() * 2, b.getBottom() * 2}; });
                var path = context.takeScreenshot("hoi-super-event-" + id.toLowerCase(Locale.ROOT) + "-" + size[0] + "-gui2");
                try {
                    var image = javax.imageio.ImageIO.read(path.toFile()); int dark = 0, border = (int)Math.round((box[3] - box[1]) * 8 / 35.0);
                    for (int x : new int[]{box[0] + border, box[2] - 1 - border}) for (int y = box[1]; y < box[3]; y++) { int color = image.getRGB(x, y); if ((color >> 16 & 255) + (color >> 8 & 255) + (color & 255) < 75) dark++; }
                    check(dark >= 2 * (box[3] - box[1]) * 4 / 5, "The dark ends of the super event button keep their shape and height: " + dark + "/" + 2 * (box[3] - box[1]));
                } catch (IOException error) { throw new UncheckedIOException(error); }
            }
        }
        return measured;
    }
    private static List<Button> choiceButtons(DialogScreen screen, DialogView view) {
        return screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> view.choices().stream().anyMatch(choice -> choice.label().equals(b.getMessage().getString()))).toList();
    }
    private static List<List<Integer>> boxes(List<Button> buttons) { return buttons.stream().map(b -> List.of(b.getX(), b.getY(), b.getWidth(), b.getHeight())).toList(); }
    private static MouseButtonEvent mouse(double x, double y) { return new MouseButtonEvent(x, y, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)); }
    private static MouseButtonEvent mouse(Button b, int button) { return new MouseButtonEvent(b.getX() + b.getWidth() / 2.0, b.getY() + b.getHeight() / 2.0, new MouseButtonInfo(button, 0)); }
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
    private static void capture(ClientGameTestContext context, String name, int[] panel) {
        var path = context.takeScreenshot(name);
        try {
            var image = javax.imageio.ImageIO.read(path.toFile());
            javax.imageio.ImageIO.write(image.getSubimage(panel[0], panel[1], panel[2], panel[3]), "png", path.resolveSibling(path.getFileName().toString().replace(".png", "-window.png")).toFile());
        } catch (IOException error) { throw new UncheckedIOException(error); }
    }
}
