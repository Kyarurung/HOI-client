package dev.hoi.client.screen.focus;

import com.google.gson.Gson;
import dev.hoi.protocol.focus.FocusPayloads;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class FocusDetailTest {
    private FocusDetailTest() {}
    public static void run(ClientGameTestContext context) {
        FocusInlaysTest.run(context);
        sourceScenes(context);
        FocusPayloads.View source;
        try (var input=FocusDetailTest.class.getResourceAsStream("/hoi/focus/KOR.json")) {
            if(input==null)throw new AssertionError("Missing source focus tree");
            source=new Gson().fromJson(new String(input.readAllBytes(),StandardCharsets.UTF_8),FocusPayloads.View.class);
        } catch(java.io.IOException failure){throw new AssertionError(failure);}
        for(int[] size:List.of(new int[]{2560,1440})) {
            context.getInput().resizeWindow(size[0],size[1]);context.waitTicks(2);
            for(boolean done:new boolean[]{false,true}) {
                var tree=done?completed(source,"KOR_discussion_of_covid_response_measures","KOR_hardline_response_measures"):source;
                context.setScreen(() -> new FocusScreen(tree,request -> {}));
                context.runOnClient(client -> {
                    var screen=(FocusScreen)client.gui.screen();
                    var left=source.nodes().stream().filter(node -> node.id().equals("KOR_mitigation_response_measures")).findFirst().orElseThrow();
                    var right=source.nodes().get(left.exclusive().getFirst());
                    var drag=new net.minecraft.client.input.MouseButtonEvent(5,200,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_MIDDLE,0));
                    check(screen.mouseClicked(drag,false),"Original focus tree must accept panning for the exclusive-link comparison");
                    screen.mouseDragged(drag,screen.width/2.0-screen.panX()-(left.x()+right.x())*24*screen.zoomLevel(),120-screen.panY()-Math.min(left.y(),right.y())*72.5*screen.zoomLevel());screen.mouseReleased(drag);
                });
                context.getInput().setCursorPos(0,0);context.waitTicks(2);
                links(context.takeScreenshot("hoi-focus-exclusive-"+(done?"completed":"source")+"-tree-"+size[0]+"-gui2"),done);
            }
            for(String id:List.of("KOR_discussion_of_covid_response_measures","KOR_mitigation_response_measures",
                    "KOR_a_new_decade_of_the_twentyonest_century","KOR_proud_k_quarantine",
                    "KOR_successful_vaccine_development","KOR_start_of_vaccine_research",
                    "KOR_school_closure_order","KOR_conducting_epidemiological_investigation")) {
                context.setScreen(() -> new FocusScreen(id));
                context.runOnClient(client -> {
                    var screen=(FocusScreen)client.gui.screen();
                    screen.update(FocusPayloads.Response.of(screen.token(),source));
                    check(screen.selectedId().equals(id),"Source tree selection must preserve the actual focus ID");
                    check(screen.sourceDetailText().isEmpty(),"Tree-only capture must not invent missing server detail");
                });
                context.getInput().setCursorPos(0,0);context.waitTicks(2);
                context.takeScreenshot("hoi-focus-detail-tree-only-"+id+"-"+size[0]+"-gui2");
            }
            var node=source.nodes().stream().filter(value->value.id().equals("KOR_declaration_of_emergency_quarantine_order")).findFirst().orElseThrow();
            var requirements=new ArrayList<FocusPayloads.DetailLine>();
            requirements.add(new FocusPayloads.DetailLine("§H다음의 선행 중점 모두 필요:§!",0,FocusPayloads.Assessment.UNMET,"test-fixture/scroll",true));
            for(var focus:source.nodes())if(!focus.id().equals(node.id()))requirements.add(new FocusPayloads.DetailLine("§R- "+focus.name()+"§!",1,FocusPayloads.Assessment.UNMET,focus.id(),true));
            var rewards=List.of("§Y불만도§!가 §R+15.0%§! 만큼 변화합니다.","£duration_modifier_texticon  §H감염 단계 악화§! 임무에 §H30§!일 추가","£decision_modifier_texticon  결정 해금: §H집단감염 아파트 단지 격리봉쇄§!","£decision_modifier_texticon  결정 해금: §H전국 휴교령 한 달 연장§!","£decision_modifier_texticon  결정 해금: §H5인 이상 집합금지 연장§!","£decision_modifier_texticon  결정 해금: §H감염자 자택격리§!","£decision_modifier_texticon  결정 해금: §H집중관리병원 추가증설§!","£decision_modifier_texticon  결정 해금: §H국내 제약회사 지원 확대§!","£decision_modifier_texticon  결정 해금: §H일본과 백신공동연구§!","£decision_modifier_texticon  결정 해금: §H중국과 코로나19 유전적 서열 공유§!","£decision_modifier_texticon  결정 해금: §H임상실험 참가자 모집§!","£decision_modifier_texticon  결정 해금: §H코로나 재난지원금 추가 지급§!","£decision_modifier_texticon  결정 해금: §H대국민 심리상담 지원 확대§!","£decision_modifier_texticon  결정 해금: §H사회적 거리두기 완화§!","   \n","£event_modifier_texticon  '§Y정형행동§!' 사건 발생").stream().map(value->new FocusPayloads.DetailLine(value,0,FocusPayloads.Assessment.NOT_EVALUATED,"test-fixture/scroll",true)).toList();
            var detail=new FocusPayloads.Detail(node.id(),"관리자 나리!!!!! 나를 두고 어디 간거시-오!!!!!","관리자 나리!!!!! 나를 두고 어디 간거시-오!!!!! 관리자 나리!!!!!\n".repeat(20).stripTrailing(),336,0,0,0,0,"test-fixture/scroll",1,requirements,rewards,false,"",false);
            var screen=context.computeOnClient(client -> new DetailScreen(node,detail));
            context.setScreen(() -> screen);context.waitTicks(2);
            context.runOnClient(client -> {
                check(client.getWindow().getGuiScale()==2,"Detail regression requires actual GUI2");
                int total=screen.panel.scroll();
                var requirementArea=screen.panel.requirements();
                screen.panel.scroll(requirementArea.x()+1,requirementArea.y()+1,-3);
                check(screen.panel.scroll()==total,"Requirement wheel must leave description/effect offsets unchanged");
                screen.panel.reset();
                var description=screen.panel.description();
                double x=description.x()+description.width()+4;
                check(screen.panel.press(x,description.y()+10),"Original scrollbar track must accept left pointer input");
                check(screen.panel.drag(description.y()+description.height()-10),"Held thumb must follow the pointer");
                check(screen.panel.scroll()>0,"Dragging the description thumb must expose overflow");
                int offset=screen.panel.scroll();screen.panel.release();
                check(!screen.panel.drag(description.y()+10) && screen.panel.scroll()==offset,"Released scrollbar must stop moving");
                screen.panel.reset();
                var rewardArea=screen.panel.rewards();
                check(screen.panel.press(rewardArea.x()+rewardArea.width()+4,rewardArea.y()+rewardArea.height()-2),"Original down arrow must accept input");
                check(screen.panel.scroll()>0,"Effect down arrow must move only the effect section");
                screen.panel.reset();
                var bounds=screen.panel.bounds();
                check(bounds.x()>=0 && bounds.y()>=0 && bounds.x()+bounds.width()<=screen.width && bounds.y()+bounds.height()<=screen.height,"Compact detail must remain within the viewport");
            });
            context.getInput().setCursorPos(0,0);context.waitTicks(2);
            context.takeScreenshot("hoi-focus-detail-synthetic-scroll-"+size[0]+"-gui2");
        }
        context.setScreen(() -> null);context.getInput().resizeWindow(1600,1000);context.waitTicks(2);
    }
    private static void sourceScenes(ClientGameTestContext context) {
        String directory=System.getenv("HOI_FOCUS_PREVIEW");
        if(directory==null || directory.isBlank())return;
        var path=Path.of(directory);
        var gson=new Gson();
        try {
            var view=gson.fromJson(Files.readString(path.resolve("kor-oil-shock-view.json"),StandardCharsets.UTF_8),FocusPayloads.View.class);
            var details=com.google.gson.JsonParser.parseString(Files.readString(path.resolve("kor-oil-shock-details.json"),StandardCharsets.UTF_8)).getAsJsonObject();
            var scenes=List.of(
                    new String[]{"20261028003540_1","KOR_sending_contact_tracing_and_quarantine_text_messages"},
                    new String[]{"20261028003541_1","KOR_school_closure_order"},
                    new String[]{"20261028003542_1","KOR_strengthening_international_cooperation"},
                    new String[]{"20261028003543_1","KOR_start_of_vaccine_research"},
                    new String[]{"20261028003545_1","KOR_support_for_mask_production_companies"},
                    new String[]{"20261028003546_1","KOR_covid_disaster_relief_funds"},
                    new String[]{"20261028003547_1","KOR_successful_vaccine_development"},
                    new String[]{"20261028003548_1","KOR_proud_k_quarantine"},
                    new String[]{"20261028003551_1","KOR_citizens_please_be_reassured"},
                    new String[]{"20261028003553_1","KOR_partial_entry_ban"},
                    new String[]{"20261028003554_1","KOR_police_force_strengthening"},
                    new String[]{"20261028003555_1","KOR_complete_entry_ban"},
                    new String[]{"20261028003558_1","KOR_implementation_of_nighttime_curfew"},
                    new String[]{"20261028003559_1","KOR_intensive_care_hospitals"},
                    new String[]{"20261028003600_1","KOR_declaration_of_emergency_quarantine_order"},
                    new String[]{"20261014201913_1","KOR_discussion_of_covid_response_measures"},
                    new String[]{"20261014201915_1","KOR_mitigation_response_measures"},
                    new String[]{"20261014201916_1","KOR_a_new_decade_of_the_twentyonest_century"},
                    new String[]{"20261014201918_1","KOR_fourth_oil_shock"},
                    new String[]{"20261014201919_1","KOR_the_coming_economic_crisis"},
                    new String[]{"20261014201922_1","KOR_diversification_of_oil_imports"},
                    new String[]{"20261014201923_1","KOR_diversification_of_oil_imports"},
                    new String[]{"20261014201925_1","KOR_green_new_deal"},
                    new String[]{"20261014201927_1","KOR_follow_up_measures_fake"},
                    new String[]{"20261014201930_1","KOR_proud_k_quarantine"},
                    new String[]{"20261014201932_1","KOR_successful_vaccine_development"},
                    new String[]{"20261014201935_1","KOR_start_of_vaccine_research"},
                    new String[]{"20261014201936_1","KOR_school_closure_order"},
                    new String[]{"20261014201938_1","KOR_conducting_epidemiological_investigation"},
                    new String[]{"20261014201940_1","KOR_a_battleground_of_great_powers"},
                    new String[]{"20261014201945_1","KOR_cooperative_vaccine_development"});
            for(int[] size:List.of(new int[]{2560,1440})) {
                context.getInput().resizeWindow(size[0],size[1]);context.waitTicks(2);
                for(var scene:scenes) {
                    check(details.has(scene[1]),"Missing authoritative focus detail: "+scene[1]);
                    var detail=gson.fromJson(details.get(scene[1]),FocusPayloads.Detail.class);
                    var snapshot=new FocusPayloads.View(view.country(),view.name(),view.tree(),view.session(),view.revision(),view.message(),view.hud(),view.nodes(),view.cancelable(),detail,null);
                    context.setScreen(() -> new FocusScreen(scene[1]));
                    context.runOnClient(client -> {
                        var screen=(FocusScreen)client.gui.screen();
                        screen.update(FocusPayloads.Response.of(screen.token(),snapshot));
                        check(screen.detailId().equals(scene[1]),"Source detail must reach the selected focus");
                        check(screen.sourceDetailText().equals(detail.description()+"\n"+String.join("\n",detail.requirements().stream().map(FocusPayloads.DetailLine::text).toList())+"\n"+String.join("\n",detail.rewards().stream().map(FocusPayloads.DetailLine::text).toList())),"Source text must remain unchanged");
                        check(client.getWindow().getGuiScale()==2,"Source focus scene requires actual GUI2");
                    });
                    context.getInput().setCursorPos(0,0);context.waitTicks(2);
                    if(scene[0].equals("20261014201923_1")) {
                        context.runOnClient(client -> {
                            var screen=(FocusScreen)client.gui.screen();
                            int[] bounds=screen.detailBounds();
                            screen.mouseScrolled(bounds[0]+30,bounds[1]+bounds[3]-15,0,-7);
                            check(screen.detailScroll()>0,"Scrolled reference must expose later authoritative rewards");
                        });
                        context.waitTicks(2);
                    }
                    context.takeScreenshot("hoi-focus-source-"+scene[0]+"-"+size[0]+"-gui2");
                }
                String id="KOR_securing_interests_in_the_middle_east";
                check(details.has(id),"Missing authoritative focus detail: "+id);
                var hover=new FocusPayloads.View(view.country(),view.name(),view.tree(),view.session(),view.revision(),view.message(),view.hud(),view.nodes(),view.cancelable(),gson.fromJson(details.get(id),FocusPayloads.Detail.class),null);
                var screen=context.computeOnClient(client -> new FocusScreen(hover,request -> {}));
                context.setScreen(() -> screen);
                int[] point=context.computeOnClient(client -> {
                    screen.update(FocusPayloads.Response.of(screen.token(),hover));
                    int[] node=screen.nodeBounds(id);int width=client.getWindow().getGuiScaledWidth(),height=client.getWindow().getGuiScaledHeight();
                    var press=new net.minecraft.client.input.MouseButtonEvent(width/2.,height-3,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT,0));
                    check(screen.mouseClicked(press,false)&&screen.mouseDragged(press,width/2.-node[0]-node[2]/2.,height/2.-node[1]-node[3]/2.),"The tree pans to the referenced focus");screen.mouseReleased(press);
                    node=screen.nodeBounds(id);return new int[]{node[0]+node[2]/2,node[1]+node[3]/2};
                });
                context.getInput().setCursorPos(point[0]*2,point[1]*2);
                context.waitFor(client -> screen.hoverText().contains("클릭"));
                context.runOnClient(client -> {
                    String text=screen.hoverText();int at=-1;
                    for(String value:List.of("다음 중 하나가 참이어야 함:","요구 사항을 충족하지 못하면 이 중점은 취소됩니다.","§Y제3차 오일쇼크§! 변동치:","소비재 공장 변동치: §Y-10.0%§!",
                            "안정도: §G+5.00%§!","건설 속도: §G+5.00%§!","사업 가치 변동치: §G+5.0%§!","월간 빈곤율 개선: §G+1.0%§!")) {
                        int next=text.indexOf(value,at+1);
                        check(next>at,"Original 20261202114115_1 shows "+value+" in its original place and order: "+text);
                        at=next;
                    }
                });
                context.takeScreenshot("hoi-focus-source-hover-20261202114115_1-"+size[0]+"-gui2");
                indianTree(context,path,size[0]);
            }
        } catch(java.io.IOException failure){throw new java.io.UncheckedIOException(failure);}
    }
    private static void indianTree(ClientGameTestContext context,Path path,int width) throws java.io.IOException {
        var view=new Gson().fromJson(Files.readString(path.resolve("raj-war-view.json"),StandardCharsets.UTF_8),FocusPayloads.View.class);
        var details=com.google.gson.JsonParser.parseString(Files.readString(path.resolve("raj-war-details.json"),StandardCharsets.UTF_8)).getAsJsonObject();
        check(view.country().equals("RAJ")&&view.nodes().size()==details.size(),"Every Indian focus needs its authoritative detail");
        context.setScreen(() -> new FocusScreen(view,request -> {}));context.getInput().setCursorPos(0,0);context.waitTicks(2);
        context.takeScreenshot("hoi-focus-india-tree-"+width+"-gui2");
        for(var node:view.nodes()) {
            var detail=new Gson().fromJson(details.get(node.id()),FocusPayloads.Detail.class);
            context.setScreen(() -> new FocusScreen(node.id()));
            context.runOnClient(client -> {
                var screen=(FocusScreen)client.gui.screen();
                screen.update(FocusPayloads.Response.of(screen.token(),new FocusPayloads.View(view.country(),view.name(),view.tree(),view.session(),view.revision(),view.message(),view.hud(),view.nodes(),view.cancelable(),detail,null)));
                check(screen.detailId().equals(node.id())&&detail.rewards().isEmpty()==node.id().equals("RAJ_war_against_the_dragon"),"Every Indian focus but the first, whose original reward block is empty, must show its own rewards: "+node.id());
            });
            context.waitTicks(1);
            if(node.id().equals("RAJ_return_burma_to_india"))context.takeScreenshot("hoi-focus-india-detail-"+width+"-gui2");
        }
    }
    private static FocusPayloads.View completed(FocusPayloads.View source,String... ids) {
        var json=new Gson().toJsonTree(source).getAsJsonObject();
        for(var node:json.getAsJsonArray("nodes"))if(List.of(ids).contains(node.getAsJsonObject().get("id").getAsString()))node.getAsJsonObject().addProperty("status","완료");
        return new Gson().fromJson(json,FocusPayloads.View.class);
    }
    private static void links(Path photo,boolean done) {
        java.awt.image.BufferedImage image;
        try {image=javax.imageio.ImageIO.read(photo.toFile());}catch(java.io.IOException failure){throw new java.io.UncheckedIOException(failure);}
        int middle=image.getWidth()/2,link=count(image,middle-180,middle+180,257,265,done?0x428E4A:0x526880),mark=count(image,middle-90,middle+90,354,374,done?0x683739:0x52657B);
        check(link>300 && mark>100,"Focus links must be blue, green under a completed focus, and red between closed focuses: "+link+" "+mark);
    }
    private static int count(java.awt.image.BufferedImage image,int left,int right,int top,int bottom,int color) {
        int seen=0;
        for(int y=top;y<bottom;y++)for(int x=left;x<right;x++) {
            int a=image.getRGB(x,y);
            if(Math.abs((a>>16&255)-(color>>16&255))<12 && Math.abs((a>>8&255)-(color>>8&255))<12 && Math.abs((a&255)-(color&255))<12)seen++;
        }
        return seen;
    }
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    private static final class DetailScreen extends Screen {
        private final FocusDetail panel=new FocusDetail();
        private final FocusPayloads.Node node;
        private final FocusPayloads.Detail detail;
        private DetailScreen(FocusPayloads.Node node,FocusPayloads.Detail detail){super(net.minecraft.client.Minecraft.getInstance(),dev.hoi.client.ui.UiNativeFont.VCR02_14.font(),Component.literal("Synthetic focus detail scroll regression"));this.node=node;this.detail=detail;}
        @Override protected void init(){panel.layout(width,height,65);}
        @Override public void extractRenderState(GuiGraphicsExtractor graphics,int mouseX,int mouseY,float delta){graphics.fill(0,0,width,height,0xFF030804);graphics.nextStratum();panel.draw(graphics,font,node,detail,false,mouseX,mouseY);}
        @Override public void removed(){panel.closeResources();super.removed();}
    }
}
