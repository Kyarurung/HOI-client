package dev.hoi.client.screen.dialog;

import dev.hoi.client.screen.diplomacy.DiplomacySourceViews;
import dev.hoi.client.screen.map.*;
import dev.hoi.client.screen.politics.PoliticsChoice;
import dev.hoi.client.screen.politics.PoliticsChoiceTest;
import dev.hoi.protocol.audio.*;
import dev.hoi.protocol.dialog.*;
import dev.hoi.protocol.hud.*;
import com.google.gson.Gson;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.resources.Identifier;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class DialogScreenChecks {
    static final List<String> OPTIONS = List.of("드미트리 파트루셰프!", "세르게이 소뱌닌!", "미하일 미슈스틴!", "안드레이 벨로우소프!", "뱌체슬라프 볼로딘!", "세르게이 쇼이구!", "세르게이 나리시킨!", "미하일 델랴긴!",
            "파벨 그루디닌!", "발렌틴 코노발로프!", "자하르 프릴레핀!", "알렉산드르 루카셴코!", "니콜라이 플라토시킨!", "블라디슬라프 다반코프!", "안톤 알리하노프!",
            "블룸버그가 압승했다!", "앤드루 양.", "카멀라 해리스.", "끝까지 RFK.", "버니 샌더스.", "피트 부티지지.", "밋 롬니.", "니키 헤일리.", "베토 오루크.");
    private static final List<String> SUPER_OPTIONS = List.of("대멸종", "경례!", "동족상잔", "앞으로!", "가즈아!", "낙원의 혼돈", "분열된 집안", "의지의 승리", "혁명의 승리", "인민의 승리", "무적의 연방", "명예와 충성", "마지막 해방", "워썹 아시아", "끝없는 공포", "군주제의 붕괴", "흥미롭군...", "역사의 종말?", "동방은 붉도다", "시작이다...", "돈은 권력이다", "힘이 곧 정의", "포효하는 용", "위대한 승리");
    private static final String ELECTION = "모든 정당의 역동적인 선거 운동, 정치적 타협, 그리고 후보 등록이 끝난 후, 중앙선거관리위원회는 모든 표를 성공적으로 집계했습니다. 각 정당의 당원들과 일반 시민들은 이제 숨을 죽이고 TV, 모바일 기기, 컴퓨터를 통해 러시아 선거의 승자가 누구인지 확인하고 있습니다.";
    private static final String LONGEST = "임기 말의 관저는 조용했다. 떠날 사람의 집이란 원래 그런 것이다. 짐은 아직 그대로인데, 소리가 먼저 빠져나간다.\n\n김민석이 도착했을 때 대통령은 서재에 있었다. 책상 위에는 결재 문서 대신 낡은 사진 한 장이 놓여 있었다. 성남 시절의 사진이었다. 지금보다 머리숱이 많고, 지금보다 웃음이 서툴던 시절의. 이재명은 안경을 벗으며 손님을 맞았다.\n\n\"오셨습니까. 앉으시죠.\"\n\"대통령님. 밤늦게 무슨 일로...\"\n\"이제 몇 달이면 대통령도 아니고 그냥 성남 사는 이 아무개인데 편하게 하세요.\"\n\n찻물이 끓는 동안 두 사람은 별말이 없었다. 오래 함께 일한 사람들의 침묵은 어색하지 않다. 이재명이 찻잔을 내밀며 입을 열었다.\n\n\"정산을 해 봤습니다. 오 년 치 정산.\"\n\"역대 최고 지지율로 마치는 임기입니다. 정산이랄 게 있습니까.\"\n\"숫자 말고. 내가 하려던 것과, 한 것 사이의 차액 말하는 거죠.\"\n\n이재명은 창밖을 보았다. 북악의 능선이 밤하늘보다 조금 더 검게 누워 있었다.\n\n\"가끔은 그런 생각을 하곤 해요. 소년공이 여기까지 왔으면 많이 날았지. 그런데 총리님, 어느 높이부턴가 그만 올라가게 되더라고요. 바람이 무서워서가 아니라 내가 어디서 왔는지를 계속 내려다봐야 했거든요. 바닥을 보며 나는 사람은, 그 바닥보다 아주 높이는 못 올라가요.\"\n\"대통령님께서 올린 높이가 있었기에 나라가 여기까지 왔습니다.\"\n\"위로는 됐고.\"\n\n이재명은 웃었다. 그리고 웃음을 거두는 데는 시간이 걸리지 않았다.\n\n\"다음 하늘은 총리님이 나시죠.\"\n\n김민석은 찻잔을 내려놓았다. 소리가 나지 않게, 아주 천천히.\n\n\"...경선에 나가라는 말씀이십니까.\"\n\"당에 사람이 없어서 하는 말이 아닌 건 아실테죠. 아주 많잖아요. 정말 많아. 그런데 설계도를 읽을 줄 아는 사람과, 설계를 할 줄 아는 사람은 달라. 총리님은 학생회장 때부터 판 전체를 그리던 사람아니던가요? 삼십 년을 돌아서 왔죠. 돌아온 길이 긴 사람이 만든 지도는 꽤 정확하더라고.\"\n\"저는 각하처럼 바닥에서 오지 않았습니다. 국민들이 그걸 물을 겁니다.\"\n\"물어보라지. 대신 다른 걸 가졌잖아. 나는 오르는 법을 알았고, 총리님은 하늘의 지도를 알잖아요. 내 날개는 여기까지고. 여기서부터는 새 날개가 필요합니다.\"\n\n서재의 괘종시계가 자정을 알렸다. 열두 번의 종소리가 다 지나가도록 김민석은 대답하지 않았다. 이재명도 재촉하지 않았다. 다만 마지막 종소리의 여운이 사라질 때쯤, 그는 목소리를 낮추어 덧붙였다.\n\n\"너무 낮게 날지는 마시죠. 바다가 날개를 적시니까. 그런데 너무 높게도 날지 마세요.\"\n\"...태양이 밀랍을 녹이니까요?\"\n\"아니. 태양쯤 되면, 녹는 줄도 모르고 녹거든.\"\n\n김민석은 그 밤 관저를 나서며 하늘을 올려다보았다. 겨울 하늘은 맑았고, 별은 손에 닿을 것처럼 가까웠으며, 태양은 지구 반대편에서 떠오를 준비를 하고 있었다.\n\n스승은 중간을 날라고 했다. 그는 고개를 끄덕였었다. 그러나 계단을 내려오는 그의 심장 어딘가에서, 끄덕이지 않은 것이 하나 있었다.\n\n보름 뒤, 김민석은 당 경선 출마를 선언했다. 출마 회견의 마지막 문장은 이랬다.\n\n\"지금까지 이재명 정부 성공을 위해 헌신해왔고, 이제 제게 남은 마지막 과제는 집권당인 민주당 정권을 연장시키는 것이라고 생각합니다.\"\n\n단상 아래에서 그 문장을 들은 이재명은 박수를 쳤다. 오래, 그리고 누구보다 크게. 다만 박수 치는 그의 얼굴에, 아주 잠깐, 설계자만이 지을 수 있는 표정이 스쳤다.\n\n자신이 만든 날개가 어디까지 버티는지, 만든 사람은 알고 있을 테니까.";
    static Button pageButton(DialogScreen screen, String name) {
        return screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).filter(b -> b.getMessage().getString().equals(name)).findFirst().orElse(null);
    }
    private static void turn(Button button) { button.onPress(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0)); }
    static int checkPages(DialogScreen screen) {
        for (Button next; (next = pageButton(screen, "다음 선택지")) != null; ) turn(next);
        if (pageButton(screen, "처음 선택지") != null) turn(pageButton(screen, "처음 선택지"));
        var start = shownChoices(screen);
        int pages = 1;
        for (Button next; (next = pageButton(screen, "다음 선택지")) != null; pages++) {
            if (pageButton(screen, "처음 선택지") != null) throw new AssertionError("Page " + pages + " shows one page control");
            checkPageButton(screen, next);
            turn(next);
            if (shownChoices(screen).equals(start)) throw new AssertionError("The next page shows other choices: " + start);
        }
        var first = pageButton(screen, "처음 선택지");
        if ((first != null) != (pages > 1)) throw new AssertionError("Only the last of several pages returns to the first choices: " + pages);
        if (first != null) {
            checkPageButton(screen, first);
            turn(first);
            if (!shownChoices(screen).equals(start)) throw new AssertionError("The first choices return unchanged: " + shownChoices(screen) + " instead of " + start);
        }
        return pages;
    }
    private static List<Button> choiceButtons(DialogScreen screen) {
        return screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> screen.view().choices().stream().anyMatch(choice -> choice.label().equals(b.getMessage().getString()))).toList();
    }
    private static List<List<Object>> shownChoices(DialogScreen screen) {
        return choiceButtons(screen).stream().map(b -> List.<Object>of(b.getMessage().getString(), b.getX(), b.getY(), b.getWidth(), b.getHeight())).toList();
    }
    private static Map<String, Object> look(Button button) {
        try {
            var look = new HashMap<String, Object>();
            for (String name : List.of("background", "sound", "textScale", "textShadow", "wrapLabel", "bold")) {
                var field = dev.hoi.client.ui.UiMenuButton.class.getDeclaredField(name);
                field.setAccessible(true);
                look.put(name, field.get(button));
            }
            return look;
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }
    private static void checkPageButton(DialogScreen screen, Button control) {
        var choices = choiceButtons(screen);
        var last = choices.getLast();
        if (!control.active) throw new AssertionError("A visible page control can be pressed");
        if (control.getX() != last.getX() || control.getWidth() != last.getWidth() || control.getHeight() != last.getHeight() || !look(control).equals(look(last)))
            throw new AssertionError("The page control looks like the choices above it: " + look(control) + " " + look(last));
        if (control.getY() < last.getBottom() - 1 || choices.size() > 1 && Math.abs(control.getY() - last.getY() - (last.getY() - choices.get(choices.size() - 2).getY())) > 1)
            throw new AssertionError("The page control follows the choices with their row spacing: " + control.getY() + " " + shownChoices(screen));
        var kind = screen.view().kind();
        int bottom = kind == DialogView.Kind.GLOBAL_EVENT ? screen.panelTop() + (int)Math.round(800 * screen.frameScale()) : screen.panelTop() + screen.panelHeight();
        if (kind == DialogView.Kind.EVENT && !(screen instanceof DialogLeaderEvent) && screen.eventPictureBounds()[3] > 0) bottom = Math.min(bottom, screen.eventPictureBounds()[1]);
        int[] body = screen.eventBodyBounds();
        if (control.getBottom() > bottom || choices.getFirst().getY() < body[1] + body[3]) throw new AssertionError(kind + " rows stay between the text and the picture or frame: " + control.getBottom() + " > " + bottom);
    }
    static void choicePages(ClientGameTestContext context) {
        var picture = new Gson().fromJson(new InputStreamReader(Objects.requireNonNull(DialogScreenChecks.class.getResourceAsStream("/event-frame-fixtures.json")), StandardCharsets.UTF_8), com.google.gson.JsonObject.class)
                .getAsJsonArray("cases").asList().stream().map(c -> new Gson().fromJson(c.getAsJsonObject().get("view"), DialogView.class))
                .filter(v -> v.kind() == DialogView.Kind.EVENT && !v.image().isEmpty()).findFirst().orElseThrow().image();
        for (int[] size : new int[][]{{1280, 720}, {2560, 1440}}) {
            context.getInput().resizeWindow(size[0], size[1]); context.waitTicks(3);
            context.runOnClient(client -> {
                client.options.guiScale().set(2);
                for (int window = 0; window < 4; window++) {
                    boolean leader = window == 3;
                    var kind = List.of(DialogView.Kind.EVENT, DialogView.Kind.GLOBAL_EVENT, DialogView.Kind.SUPER_EVENT, DialogView.Kind.EVENT).get(window);
                    var seen = new java.util.TreeSet<Integer>();
                    var options = kind == DialogView.Kind.SUPER_EVENT ? SUPER_OPTIONS : OPTIONS;
                    for (int count = 1; count <= 24; count++) {
                        var view = new DialogView(UUID.randomUUID().toString(), 7, kind, kind == DialogView.Kind.SUPER_EVENT ? "계엄령" : "선거 결과!", "", kind == DialogView.Kind.SUPER_EVENT ? "\"내 일생 조국과 민족을 위하여\" \n- 박정희" : ELECTION, "", kind == DialogView.Kind.EVENT && !leader ? picture : "", "", List.of(),
                                java.util.stream.IntStream.range(0, count).mapToObj(i -> new DialogView.Choice("c" + i, options.get(i))).toList());
                        var sent = new ArrayList<String>();
                        java.util.function.Supplier<DialogScreen> open = () -> {
                            var screen = leader ? new DialogLeaderEvent(view, (v, choice) -> sent.add(choice)) : new DialogScreen(view, (v, choice) -> sent.add(choice));
                            client.gui.setScreen(screen);
                            return screen;
                        };
                        int pages = checkPages(open.get());
                        seen.add(pages);
                        var reached = new ArrayList<String>();
                        for (int page = 0; page < pages; page++) {
                            var screen = open.get();
                            for (int turned = 0; turned < page; turned++) turn(pageButton(screen, "다음 선택지"));
                            var buttons = choiceButtons(screen);
                            buttons.forEach(b -> reached.add(b.getMessage().getString()));
                            var chosen = buttons.get(page % buttons.size());
                            sent.clear();
                            turn(chosen);
                            if (!sent.equals(List.of("c" + options.indexOf(chosen.getMessage().getString())))) throw new AssertionError(kind + " page " + page + " sends the pressed choice: " + chosen.getMessage().getString() + " " + sent);
                            if (kind != DialogView.Kind.SUPER_EVENT && screen.children().stream().anyMatch(b -> b instanceof Button button && button.active && !button.getMessage().getString().equals("최소화")))
                                throw new AssertionError(kind + " waits for the answer with every choice and page control disabled");
                        }
                        if (!reached.equals(view.choices().stream().map(DialogView.Choice::label).toList())) throw new AssertionError(kind + " pages show every choice once in order: " + reached);
                    }
                    if (!seen.containsAll(leader && size[0] == 2560 ? List.of(1, 2) : List.of(1, 2, 3))) throw new AssertionError(kind + (leader ? " leader" : "") + " must cover one, two and three pages: " + seen);
                }
                client.gui.setScreen(null);
            });
        }
    }
    static void capturePages(ClientGameTestContext context, java.util.function.Supplier<DialogScreen> screen, String name, int pages) {
        context.setScreen(screen::get);
        for (int page = 1; page <= pages; page++) {
            context.getInput().setCursorPos(10, 10); context.waitTicks(4);
            context.takeScreenshot(name + "-" + page + "of" + pages);
            context.runOnClient(c -> {
                var current = (DialogScreen)c.gui.screen();
                turn(Objects.requireNonNullElseGet(pageButton(current, "다음 선택지"), () -> pageButton(current, "처음 선택지")));
                current.setFocused(null);
            });
        }
        if (context.computeOnClient(c -> checkPages((DialogScreen)c.gui.screen())) != pages) throw new AssertionError(name + " has " + pages + " pages");
    }
    static DialogView limited(DialogView view, int choices) {
        return new DialogView(UUID.randomUUID().toString(), 7, view.kind(), view.title(), view.subtitle(), view.body(), view.flag(), view.image(), view.sound(), view.tiles(), view.choices().subList(0, choices), view.presentation());
    }
    public static void disconnectThread(ClientGameTestContext context) {
        var hud = context.computeOnClient(c -> dev.hoi.client.ClientCampaignHud.visible() ? HudPayloads.State.of(dev.hoi.client.ClientCampaignHud.country(), dev.hoi.client.ClientCampaignHud.hud()) : HudPayloads.State.HIDDEN);
        var removedOnClient = new java.util.concurrent.atomic.AtomicReference<Boolean>();
        context.runOnClient(c -> {
            var detail = new DialogView(UUID.randomUUID().toString(), 1, DialogView.Kind.STATE,
                    "경기도", "", "", "", "", "", List.of(), List.of());
            DialogCoordinator.receive(DialogPayloads.Show.of(detail, true));
            net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.remove(c.gui.screen()).register(screen -> removedOnClient.set(c.isSameThread()));
        });
        context.runOnClient(dev.hoi.client.ClientSessionReset::clear);
        context.runOnClient(c -> {
            if (!Boolean.TRUE.equals(removedOnClient.get()) || c.gui.screen() != null)
                throw new AssertionError("Disconnect must remove the dialog on the client thread");
            dev.hoi.client.ClientCampaignHud.accept(hud);
        });
    }
    private static void detailFlags(ClientGameTestContext context, DialogView land) {
        var previous = context.computeOnClient(c -> dev.hoi.client.ClientCampaignHud.visible()
                ? HudPayloads.State.of(dev.hoi.client.ClientCampaignHud.country(), dev.hoi.client.ClientCampaignHud.hud()) : HudPayloads.State.HIDDEN);
        try {
            context.getInput().resizeWindow(2560, 1440);
            context.runOnClient(c -> {
                c.options.guiScale().set(2);
                dev.hoi.client.ClientCampaignHud.accept(HudPayloads.State.of("KOR", DiplomacySourceViews.hud()));
            });
            context.setScreen(MapCursor::new);
            context.getInput().setCursorPos(1800, 800); context.waitTicks(3);
            var baseline = javax.imageio.ImageIO.read(context.takeScreenshot("hoi-map-country-flag-gui2").toFile());
            var bounds = context.computeOnClient(c -> {
                double scale = c.getWindow().getGuiScale(), k = dev.hoi.client.ui.hud.HudMenuBar.flagWidth(c.gui.screen().width) / 49.0;
                int left = (int)Math.ceil(4.5 * k * scale), top = (int)Math.ceil(7.5 * k * scale);
                return new int[]{left, top, (int)Math.floor(45.5 * k * scale) - left, (int)Math.floor(32.5 * k * scale) - top};
            });
            for (var view : List.of(land, DiplomacySourceViews.window("kor-sea-region"), DiplomacySourceViews.window("kor-air-region"))) {
                String image = view.image();
                context.runOnClient(c -> DialogCoordinator.receive(DialogPayloads.Show.of(view, true)));
                context.waitTicks(3);
                var actual = javax.imageio.ImageIO.read(context.takeScreenshot("hoi-detail-country-flag-" + image.substring(image.lastIndexOf('/') + 1) + "-gui2").toFile());
                for (int y = bounds[1]; y < bounds[1] + bounds[3]; y++)
                    for (int x = bounds[0]; x < bounds[0] + bounds[2]; x++)
                        if (actual.getRGB(x, y) != baseline.getRGB(x, y))
                            throw new AssertionError("Opening " + image + " replaced the player's country flag at " + x + "," + y);
            }
        } catch (IOException error) { throw new UncheckedIOException(error); }
        finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> dev.hoi.client.ClientCampaignHud.accept(previous));
        }
    }
    private static void tooltipNumbers(ClientGameTestContext context) {
        context.getInput().resizeWindow(2560, 1369);
        context.runOnClient(c -> {
            c.options.guiScale().set(2);
            var rich = net.minecraft.network.chat.Component.literal("효과").withColor(0xEEC923)
                    .append(net.minecraft.network.chat.Component.literal("\n사단 방어: -5.555%\n훈련: 0\n\n\n제거 불가능").withColor(0xDE5646));
            var formatted = dev.hoi.client.ui.tooltip.Tooltips.format(rich);
            if (!formatted.getString().equals("효과\n사단 방어: -5.555%\n\n제거 불가능")) throw new AssertionError(formatted.getString());
            var party = dev.hoi.client.ui.tooltip.Tooltips.format(net.minecraft.network.chat.Component.literal("정당 지지도\n매일 변화: §a+0.0025§r"));
            if (!party.getString().contains("+0.0025")) throw new AssertionError("Party precision changed");
        });
        var tiles=List.of(
                new DialogView.Tile("empty","현대화된 농업","0","politics/laws/industrial_development","\n\n\n§c제거 불가능"),
                new DialogView.Tile("zero","전문여단","0","politics/laws/military_training","징병 가능 인구 변동치: §a+5%§r\n사단 훈련 시간: 0\n사단 조직력: §c-5%§r\n사단 방어: §c-5%§r\n사단 공격: §c-5%§r\n특수부대 수용량 증가치: 0\n육군 고문 비용: 0\n공군 고문 비용: 0\n해군 고문 비용: 0\n육군 교리 비용: §c+5%§r\n\n\n§c제거 불가능"));
        var view=new DialogView(UUID.randomUUID().toString(),1,DialogView.Kind.POLITICS,"산업 개발","","","","","",tiles,List.of());
        context.setScreen(() -> new PoliticsChoice(view,null));
        for(int index=0;index<2;index++) {
            int target=index+1;
            var position=context.computeOnClient(c -> {
                var b=(Button)c.gui.screen().children().get(target);
                double scale=c.getWindow().getGuiScale();
                return new double[]{(b.getX()+b.getWidth()/2.0)*scale,(b.getY()+b.getHeight()/2.0)*scale};
            });
            context.getInput().setCursorPos(position[0],position[1]);context.waitTicks(18);
            context.takeScreenshot("hoi-tooltip-"+(index==0?"single-blank-line":"zero-effects-hidden")+"-gui2");
        }
        context.setScreen(() -> null);
    }
    private static void choiceLayouts(ClientGameTestContext context) {
        PoliticsChoiceTest.run(context);
        String detail="§H육군 경험치 획득량§!: §G+0.15§! 매일\n사단 조직력: §G+8.0%§!\n\n비용 (£pol_power ): §Y110§!";
        var staff=List.of(
                new DialogView.Tile("hoi:test/current","한웨이궈","적용 중\n육군 편성\n(전문가)","politics/vacant",detail+"\n\n§G클릭으로 §H한웨이궈§G 제거§!"),
                new DialogView.Tile("hoi:test/open","리차오밍","§e110§r\n육군 공격\n(전문가)","politics/vacant",detail),
                new DialogView.Tile("hoi:test/poor","류전리","§c9110§r\n육군 계획\n(전문가)","politics/vacant",detail),
                new DialogView.Tile("hoi:test/blocked","리쭤청","§e165§r\n육군 공격\n(천재)","politics/vacant",detail),
                new DialogView.Tile("hoi:test/plain","장유샤","§e110§r\n포병 만능론자","politics/vacant",detail));
        var staffChoices=List.of(new DialogView.Choice(PoliticsChoice.VACANT,"공석"),new DialogView.Choice("hoi:test/open","리차오밍"),
                new DialogView.Choice("hoi:test/plain","장유샤"));
        for(String slot:List.of("army_chief","navy_chief","air_chief","high_command")) {
            String title=switch(slot){case "navy_chief" -> "해군참모총장";case "air_chief" -> "공군참모총장";case "high_command" -> "최고사령부";default -> "육군참모총장";};
            var view=new DialogView(UUID.randomUUID().toString(),1,DialogView.Kind.POLITICS,title,"§Y"+title+"§! 선택","","","advisor/"+slot,"",staff,staffChoices);
            var sent=new ArrayList<DialogPayloads.Action>();
            context.setScreen(() -> new PoliticsChoice(view,null,sent::add));
            context.getInput().setCursorPos(2400,1300);context.waitTicks(3);
            context.takeScreenshot("hoi-politics-choice-"+slot+"-gui2");
            context.runOnClient(client -> {
                var screen=(PoliticsChoice)client.gui.screen();
                var buttons=screen.children().stream().filter(c -> c instanceof Button).map(c -> (Button)c)
                        .filter(b -> staff.stream().anyMatch(tile -> tile.name().equals(b.getMessage().getString()))).toList();
                if(buttons.size()!=staff.size())throw new AssertionError("Every staff candidate needs one tile: "+buttons.size());
                if(buttons.stream().map(Button::getX).distinct().count()!=2)throw new AssertionError("Staff candidates use the source two-column grid");
                if(buttons.stream().anyMatch(b -> b.getWidth()!=115 && b.getWidth()!=116 || b.getHeight()!=37))throw new AssertionError("Staff candidate tiles keep the source 231x74 slot at GUI 2");
                for(var tile:staff) {
                    var button=buttons.stream().filter(b -> b.getMessage().getString().equals(tile.name())).findFirst().orElseThrow();
                    boolean expected=tile.section().equals("hoi:test/current") || staffChoices.stream().anyMatch(choice -> choice.id().equals(tile.section()));
                    if(button.active!=expected)throw new AssertionError("Unexpected staff candidate state: "+tile.name());
                }
                if(!PoliticsChoice.cost(staff.get(1)).equals("§e110§r") || !PoliticsChoice.traits(staff.get(1)).equals(List.of("육군 공격","(전문가)"))
                        || !PoliticsChoice.traits(staff.get(4)).equals(List.of("포병 만능론자")))throw new AssertionError("Staff tile cost and trait lines must stay separate");
                var current=buttons.stream().filter(b -> b.getMessage().getString().equals("한웨이궈")).findFirst().orElseThrow();
                screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(current.getX()+current.getWidth()/2.0,current.getY()+current.getHeight()/2.0,
                        new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0)),false);
                if(sent.size()!=1 || !sent.getFirst().choice().equals(PoliticsChoice.VACANT))throw new AssertionError("Clicking the appointed staff tile removes the appointment: "+sent);
            });
        }
        var laws=List.of(
                new DialogView.Tile("hoi:test/law_blocked","안보 없음","§c500§r","politics/vacant","효과 없음"),
                new DialogView.Tile("hoi:test/law_poor","부족한 안보","§c400§r","politics/vacant","효과 없음"),
                new DialogView.Tile("hoi:test/law_open","온건한 안보","§e200§r","politics/vacant","효과 없음"),
                new DialogView.Tile("hoi:test/law_current","집중 감시","적용 중","politics/vacant","효과 없음"),
                new DialogView.Tile("hoi:test/law_locked","감시국가","§e100§r","politics/vacant","효과 없음"));
        var lawView=new DialogView(UUID.randomUUID().toString(),1,DialogView.Kind.POLITICS,"안보법","§Y집중 감시§!(을)를 교체하시겠습니까?","","","","",laws,
                List.of(new DialogView.Choice("hoi:test/law_open","온건한 안보")));
        context.setScreen(() -> new PoliticsChoice(lawView,null));
        context.getInput().setCursorPos(2400,1300);context.waitTicks(3);
        context.takeScreenshot("hoi-politics-choice-law-list-gui2");
        context.runOnClient(client -> {
            var buttons=client.gui.screen().children().stream().filter(c -> c instanceof Button).map(c -> (Button)c)
                    .filter(b -> laws.stream().anyMatch(tile -> tile.name().equals(b.getMessage().getString()))).toList();
            if(buttons.size()!=laws.size() || buttons.stream().map(Button::getX).distinct().count()!=1)throw new AssertionError("Law candidates use the source single-column list");
            if(buttons.stream().anyMatch(b -> b.getWidth()!=231 || b.getHeight()!=37))throw new AssertionError("Law rows keep the source 462x75 slot at GUI 2");
        });
        context.setScreen(() -> null);
    }
    record DialogFixtures(List<DialogView> views, List<String> sounds) {}
    public static void run(ClientGameTestContext context) {
        DialogEventFrameTest.run(context);
        disconnectThread(context);
        var regions = MapDetailChecks.run(context);
        MapAirDetailChecks.run(context);
        detailFlags(context, regions.get(1));
        tooltipNumbers(context);
        choiceLayouts(context);
        DialogFixtures fixture;
        try (var input = DialogScreenChecks.class.getResourceAsStream("/dialog-fixtures.json")) {
            fixture = new Gson().fromJson(new InputStreamReader(Objects.requireNonNull(input), StandardCharsets.UTF_8), DialogFixtures.class);
        } catch (IOException error) { throw new UncheckedIOException(error); }
        context.runOnClient(client -> {
            DialogPayloads.registerPayloadTypes(); DialogPayloads.registerPayloadTypes();
            for (var path : fixture.sounds()) if (client.getSoundManager().getSoundEvent(Identifier.fromNamespaceAndPath("hoi", path)) == null)
                throw new AssertionError("Missing super-event sound: " + path);
            for (var view : fixture.views()) {
                if (!EnumSet.of(DialogView.Kind.EVENT, DialogView.Kind.GLOBAL_EVENT, DialogView.Kind.SUPER_EVENT).contains(view.kind()))
                    throw new AssertionError("Generic dialog fixtures must not recreate country or map detail screens");
                if (!view.image().isEmpty() && client.getResourceManager().getResource(Identifier.parse("hoi:textures/gui/" + view.image() + ".png")).isEmpty())
                    throw new AssertionError("Missing event picture: " + view.title());
                var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), net.minecraft.core.RegistryAccess.EMPTY);
                try { var payload = DialogPayloads.Show.of(view, true); DialogPayloads.Show.CODEC.encode(buffer, payload);
                    if (!view.equals(DialogPayloads.Show.CODEC.decode(buffer).view())) throw new AssertionError("Dialog codec must preserve original text");
                } finally { buffer.release(); }
            }
        });
        var choices = java.util.stream.IntStream.rangeClosed(1, 11).mapToObj(i -> new DialogView.Choice("option-" + i, OPTIONS.get(i - 1))).toList();
        var multiChoice = new DialogView(UUID.randomUUID().toString(), 1, DialogView.Kind.EVENT, "후계자", "",
                LONGEST, "", "", "", List.of(), choices);
        var views = new ArrayList<>(fixture.views()); views.add(multiChoice);
        for (var view : views) {
            context.setScreen(() -> new DialogScreen(view)); context.waitTicks(4);
            context.takeScreenshot("hoi-dialog-" + view.kind().name().toLowerCase(Locale.ROOT));
        }
        for (int[] size : new int[][]{{2560, 1440}, {1600, 1000}, {854, 480}, {640, 360}}) {
            context.runOnClient(client -> client.options.guiScale().set(2));
            context.getInput().resizeWindow(size[0], size[1]); context.waitTicks(3);
            for (var view : views) {
                context.setScreen(() -> new DialogScreen(view)); context.waitTicks(2);
                context.runOnClient(client -> {
                    var screen = (DialogScreen) client.gui.screen();
                    if (size[0] >= 1600 && (screen.width != size[0] / 2 || screen.height != size[1] / 2))
                        throw new AssertionError("Reference captures require effective GUI scale 2");
                    float expectedScale=dev.hoi.client.ui.UiText.scale(client.font);
                    if (screen.textScale()!=expectedScale) throw new AssertionError("Every event uses the minimum 10 GUI font height");
                    if (screen.panelLeft() < 0 || screen.panelTop() < 0 || screen.panelLeft() + screen.panelWidth() > screen.width || screen.panelTop() + screen.panelHeight() > screen.height) throw new AssertionError("Source event frame outside viewport");
                    if (size[0] == 2560 && view.kind() == DialogView.Kind.SUPER_EVENT && screen.panelWidth() <= screen.panelHeight())
                        throw new AssertionError("Super event keeps the wide reference proportions");
                    if (size[0] == 2560 && (view.kind() == DialogView.Kind.EVENT || view.kind() == DialogView.Kind.GLOBAL_EVENT) && screen.panelWidth() >= screen.panelHeight())
                        throw new AssertionError("Country and global events keep portrait proportions");
                    if (screen.bodyViewportHeight() <= 0) throw new AssertionError("Choices must leave a visible body viewport");
                    for (var child : screen.children()) if (child instanceof Button b && (b.getX() < 0 || b.getY() < 0 || b.getRight() > screen.width || b.getBottom() > screen.height))
                        throw new AssertionError("Dialog control outside compact screen");
                    int[] body = screen.eventBodyBounds();
                    screen.mouseScrolled(body[0] + 1, body[1] + 1, 0, -100);
                    if (view == multiChoice) {
                        if (screen.scrollOffset() <= 0) throw new AssertionError("Long event body must scroll with many choices");
                        var reached = new HashSet<String>();
                        for (int page = 0; page < 11; page++) {
                            for (var child : screen.children()) if (child instanceof Button b && OPTIONS.contains(b.getMessage().getString())) {
                                if (b.getY() < 0 || b.getBottom() > screen.height) throw new AssertionError("Paged choice outside viewport");
                                reached.add(b.getMessage().getString());
                            }
                            var next = pageButton(screen, "다음 선택지");
                            if (next == null) break;
                            next.onPress(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0));
                        }
                        if (reached.size() != 11) throw new AssertionError("Every server choice must remain accessible in a compact viewport");
                    }
                });
                context.waitTicks(2); context.takeScreenshot("hoi-dialog-" + view.kind().name().toLowerCase(Locale.ROOT) + "-" + size[0] + (size[0] >= 1600 ? "-gui2" : "-compact"));
            }
        }
        context.runOnClient(client -> {
            for (var kind : List.of(DialogView.Kind.EVENT, DialogView.Kind.GLOBAL_EVENT, DialogView.Kind.SUPER_EVENT)) {
                var sent = new ArrayList<String>();
                var view = new DialogView(UUID.randomUUID().toString(), 7, kind, "새로운 10년", "", "서울특별시 종로구 종로 54에 위치한 보신각에서 제야의 종소리가 울려 퍼졌습니다.", "", "", "",
                        List.of(), List.of(new DialogView.Choice("issued-choice", "올해는 좀 좋아지겠지.")));
                var screen = new DialogScreen(view) {
                    @Override protected void choose(String choice) { sent.add(view().token() + "/" + view().revision() + "/" + choice); }
                };
                client.gui.setScreen(screen);
                for (int key : new int[]{com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER}) {
                    int before = sent.size();
                    screen.keyPressed(new net.minecraft.client.input.KeyEvent(key, 0, 0));
                    if (sent.size() != before + 1 || !sent.getLast().equals(view.token() + "/7/issued-choice"))
                        throw new AssertionError("Enter must submit exactly the server-issued event choice");
                }
                var multiple = new DialogView(view.token(), 8, kind, view.title(), "", view.body(), "", "", "", List.of(),
                        List.of(new DialogView.Choice("a", "올해는 좀 좋아지겠지."), new DialogView.Choice("b", "대비책을 강구하라.")));
                screen.update(multiple); screen.setFocused(null);
                screen.keyPressed(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0));
                if (client.gui.screen() != null || (kind == DialogView.Kind.SUPER_EVENT ? !sent.getLast().equals(view.token() + "/8/") : sent.size() != 2))
                    throw new AssertionError("Enter without a selected option minimizes answerable events without a gameplay request");
                client.gui.setScreen(screen);
                if (kind == DialogView.Kind.SUPER_EVENT) {
                    var next = (Button)screen.children().stream().filter(w -> w instanceof Button b && b.getMessage().getString().equals("다음 선택지")).findFirst().orElseThrow();
                    next.onPress(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0));
                }
                var second = (Button)screen.children().stream().filter(w -> w instanceof Button b && b.getMessage().getString().equals("대비책을 강구하라.")).findFirst().orElseThrow();
                screen.setFocused(second);
                screen.keyPressed(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0));
                if (!sent.getLast().equals(view.token() + "/8/b")) throw new AssertionError("Enter activates the focused server choice");
            }
            client.gui.setScreen(null);
            var one = fixture.views().getFirst().issued(UUID.randomUUID().toString(), 0);
            DialogCoordinator.receive(DialogPayloads.Show.of(one, true));
            DialogCoordinator.close(one.token());
            DialogCoordinator.receive(DialogPayloads.Show.of(one.issued(one.token(), 1), false));
            if (client.gui.screen() != null) throw new AssertionError("Late refresh reopened a revoked private dialog");
        });
        context.runOnClient(client -> {
            var event = fixture.views().stream().filter(v -> v.kind() == DialogView.Kind.SUPER_EVENT).findFirst().orElseThrow()
                    .issued(UUID.randomUUID().toString(), 0);
            DialogCoordinator.receive(DialogPayloads.Show.of(event, true));
            if (!(client.gui.screen() instanceof DialogStack stack) || stack.find(event.token()) == null) throw new AssertionError("Super event must be visible before stop");
            DialogCoordinator.close(event.token());
            if (!dev.hoi.client.audio.AudioSuperEvent.active()) throw new AssertionError("Closing a popup must preserve event music");
            dev.hoi.client.audio.AudioStoryMusic.play("music.korea.extinction");
            if (!dev.hoi.client.audio.AudioSuperEvent.active()) throw new AssertionError("National focus waits for global super event music");
            dev.hoi.client.audio.AudioUiSounds.receive(AudioPayloads.Cue.STOP);
            if (client.gui.screen() != null || dev.hoi.client.audio.AudioSuperEvent.active())
                throw new AssertionError("Stop must dismiss visible super event and its audio");
            client.gui.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true));
            DialogCoordinator.receive(DialogPayloads.Show.of(event.issued(UUID.randomUUID().toString(), 0), true));
            if (client.gui.screen() instanceof DialogStack) throw new AssertionError("Pause menu must defer super event");
            if (!dev.hoi.client.audio.AudioSuperEvent.active()) throw new AssertionError("Deferred popup must still start global music immediately");
            dev.hoi.client.audio.AudioUiSounds.receive(AudioPayloads.Cue.STOP);
            client.gui.setScreen(null);
        });
        context.waitTicks(3);
        context.runOnClient(client -> {
            if (client.gui.screen() != null || dev.hoi.client.audio.AudioSuperEvent.active())
                throw new AssertionError("Stopped deferred super event must not reopen on the next tick");
        });
        context.getInput().resizeWindow(1600, 1000); context.waitTicks(3);
    }
}
