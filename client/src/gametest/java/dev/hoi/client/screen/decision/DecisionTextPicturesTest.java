package dev.hoi.client.screen.decision;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.screen.dialog.DialogScreen;
import dev.hoi.client.screen.focus.FocusScreen;
import dev.hoi.client.screen.industry.IndustryScreen;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.decision.DecisionDetailPayloads;
import dev.hoi.protocol.decision.DecisionPanelView;
import dev.hoi.protocol.decision.DecisionPayloads;
import dev.hoi.protocol.dialog.DialogView;
import dev.hoi.protocol.focus.FocusPayloads;
import dev.hoi.protocol.industry.IndustryPayloads;
import dev.hoi.protocol.menu.MenuTab;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.renderer.state.gui.GuiRenderState;

public final class DecisionTextPicturesTest {
    private static final String DEFENCE="CHI_prepare_coastal_defences_in_taibei",RUSSIA="FRA_influence_in_exrussia",PAST="PRC_ressonance_from_the_past";
    private static final String KOREAN_WAR="\n\n\n\n£GFX_PRC_korean_war_banner\n\n\n\n\n\n                      §R또 시작이군...§!";
    private DecisionTextPicturesTest() {}
    public static void run(ClientGameTestContext context,CountryHud hud) {
        var missing=new ArrayList<String>();
        try {
            context.getInput().resizeWindow(2560,1440);
            context.runOnClient(client->client.options.guiScale().set(2));
            layout(context);
            decision(context,hud);picture(context,"decision","keywords/source/chi_taibei_defence",missing);
            category(context,hud);picture(context,"category","politics/art/gfx_fra_exrussia_cat",470/504.0,missing);
            event(context);picture(context,"event","keywords/source/usb_victory_all",missing);
            economy(context);picture(context,"panel","politics/art/gfx_zzz_capitalism_banner",missing);
            focus(context,hud,KOREAN_WAR);picture(context,"focus","keywords/source/prc_korean_war_banner",missing);
            open(context);picture(context,"focus-window","keywords/source/prc_korean_war_banner",missing);
            focus(context,hud,"또 시작이군...\n".repeat(30)+KOREAN_WAR);open(context);hover(context,390,400,1);context.getInput().scroll(-100);
            hover(context,1200,600,3);picture(context,"focus-window-end","keywords/source/prc_korean_war_banner",missing);
        } catch(IOException failure) {throw new UncheckedIOException(failure);}
        finally {context.setScreen(()->null);context.getInput().resizeWindow(1600,1000);context.waitTicks(3);}
        if(!missing.isEmpty())throw new AssertionError("Every place must draw the original picture of its text: "+missing);
    }
    private static void layout(ClientGameTestContext context) {
        context.runOnClient(client->{
            var first=new DecisionText();var read=first.load(client.getResourceManager());
            UiAssets.clear();
            var again=first.load(client.getResourceManager());
            if(read==null||again==null||again==read)throw new AssertionError("A pack reload must read the picture list again");
            var text=new DecisionText();
            if(text.load(client.getResourceManager())!=again)throw new AssertionError("Every window must share one read of the picture list");
            var box=text.tooltip(new GuiGraphicsExtractor(client,new GuiRenderState(),0,0),client.font,"£GFX_ZZZ_capitalism_banner\n"+"자본주의는 사기업과 수많은 사업체들이 정부의 간섭 없이\n".repeat(24),0,0,640,360,0);
            if(box.maxScroll()>0||box.width()<=150)throw new AssertionError("A picture tooltip taller than the window must use the full width: "+box);
            if(!text.pictured(KOREAN_WAR)||text.pictured("£GFX_army_mainstream_texticon \n주류"))throw new AssertionError("Only pictures that a font page cannot hold leave the text rows");
        });
    }
    private static void decision(ClientGameTestContext context,CountryHud hud) {
        String session=UUID.randomUUID().toString(),name="§3타이베이§!에 해안방어시설 구축 £GFX_CHI_taibei_texticon ",description=" \n\n\n\n£CHI_taibei_defence\n\n\n\n ";
        var row=new DecisionPayloads.Row(DEFENCE,"CHI_test_of_will","의지의 시험","",name,description,"",25.0,0,"",true,"","","READY",null);
        var view=new DecisionPayloads.View("CHI",session,1,"",0,1,hud,List.of(row),List.of(new DecisionPayloads.Category("CHI_test_of_will","의지의 시험","","","","",true)),1);
        var detail=new DecisionDetailPayloads.View("CHI",session,1,DEFENCE,name,description,"tfr/common/decisions/TFR_decisions_CHI.txt",1,List.of(),"",true,"",0);
        context.setScreen(()->new DecisionScreen(view,request->{}));context.waitTicks(3);
        int[] box=context.computeOnClient(client->{
            var screen=(DecisionScreen)client.gui.screen();int[] found=DecisionNamelessTest.reach(screen,DEFENCE);
            DecisionNamelessTest.detail(screen,DEFENCE,new Gson().toJsonTree(detail).getAsJsonObject());return found;
        });
        hover(context,box[0]+box[2]/2.0,box[1]+box[3]/2.0,3);
    }
    private static void category(ClientGameTestContext context,CountryHud hud) {
        var category=new DecisionPayloads.Category(RUSSIA,"구 러시아 내 우리의 지분","\n\n\n\n\n£GFX_FRA_exrussia_cat\n\n\n\n\n\n\n\n","","","",true);
        var view=new DecisionPayloads.View("FRA",UUID.randomUUID().toString(),1,"",0,0,hud,List.of(),List.of(category),1);
        context.setScreen(()->new DecisionScreen(view,request->{}));
        hover(context,640,500,3);
    }
    private static void event(ClientGameTestContext context) {
        var choice=new DialogView.Choice("usb.104.a","시대의 신질서","§C그리고 승리의 개가 속에서 성조기는 휘날릴지니\n자유로운 이들의 땅, 용기 있는 자들의 고향에서§!\n\n\n\n\n£GFX_USB_Victory_All\n\n\n\n\n\n\n"
                +"§Y더 알아보기:§!\n§g새로운 재건-구 반란구 속 이야기들§!\n\n§g'어머니 대지를 찬양하라!' 기후운동가들이 승리를 축하하는 방법§!\n\n§g불안정 지역에서 LGBTQ+ 아동들을 지키기 위한 방법§!\n");
        var view=new DialogView(UUID.randomUUID().toString(),1,DialogView.Kind.EVENT,"이른 새벽 여명","","우리는 신앙, 이념, 정당에 상관없이 다시 함께 모여 포옹하고 웃을 수 있습니다.\n우리는 모두 다시 한 번 미국인이며, 다시 사랑하는 법을 배워야 합니다.",
                "","","",List.of(),List.of(choice));
        context.setScreen(()->new DialogScreen(view,(shown,id)->{}));context.waitTicks(3);
        double[] at=context.computeOnClient(client->centre(client.gui.screen(),choice.label()));
        hover(context,at[0],at[1],3);
    }
    private static void economy(ClientGameTestContext context) throws IOException {
        var directory=Path.of(Objects.requireNonNull(System.getenv("HOI_DECISION_PREVIEW")));
        var panel=new Gson().fromJson(JsonParser.parseString(Files.readString(directory.resolve("decision-economy-panel.json"))).getAsJsonObject().get("panel"),DecisionPanelView.class);
        String fixture;
        try(var input=new InputStreamReader(Objects.requireNonNull(DecisionTextPicturesTest.class.getResourceAsStream("/industry-fixture.json")),StandardCharsets.UTF_8)) {fixture=JsonParser.parseReader(input).toString();}
        var view=new IndustryPayloads.Response(fixture).view().withEconomyPanel(panel);
        context.setScreen(()->new IndustryScreen(MenuTab.TRADE,view.session(),view,request->{}));context.waitTicks(3);
        double[] at=context.computeOnClient(client->centre(client.gui.screen(),"경제와 무역 화면 간 전환"));
        context.runOnClient(client->press(client.gui.screen(),at[0],at[1]));context.waitTicks(3);
        double[] icon=context.computeOnClient(client->{var frame=(UiMenuStyle.Frame)call(client.gui.screen(),"tradeFrame");return new double[]{frame.x(534),frame.y(451)};});
        hover(context,icon[0],icon[1],25);
    }
    private static void focus(ClientGameTestContext context,CountryHud hud,String reward) {
        var node=new FocusPayloads.Node(PAST,"과거의 울림","","GFX_focus_PRC_ressonance_from_the_past",0,0,List.of(),List.of(),"선택 가능",0,true);
        var detail=new FocusPayloads.Detail(PAST,node.name(),"국제주의의 외침이 그 어느 때보다 크게 울려 퍼집니다. 한반도에서 다시 한번 혁명의 열기가 타오르자 인민해방군이 다시 압록강을 건넙니다.",487,0,0,0,0,"tfr/common/national_focus/TFR_national_focus_PRC.txt",2164,
                List.of(),List.of(new FocusPayloads.DetailLine(reward,0,FocusPayloads.Assessment.NOT_EVALUATED,"PRC_korean_war_picture_tt",true)),true,"",true);
        var view=new FocusPayloads.View("PRC","중화인민공화국","PRC",UUID.randomUUID().toString(),1,"",hud,List.of(node),false,detail,null);
        context.setScreen(()->new FocusScreen(view,request->{}));
        context.runOnClient(client->{var screen=(FocusScreen)client.gui.screen();screen.update(FocusPayloads.Response.of(screen.token(),view));});context.waitTicks(3);
        int[] box=context.computeOnClient(client->(int[])call(client.gui.screen(),"nodeBounds",PAST));
        hover(context,box[0]+box[2]/2.0,box[1]+box[3]/2.0,25);
    }
    private static void open(ClientGameTestContext context) {
        context.runOnClient(client->{int[] box=(int[])call(client.gui.screen(),"nodeBounds",PAST);press(client.gui.screen(),box[0]+box[2]/2.0,box[1]+box[3]/2.0);});
        hover(context,1200,600,3);
    }
    private static void picture(ClientGameTestContext context,String place,String path,List<String> missing) throws IOException {picture(context,place,path,1,missing);}
    private static void picture(ClientGameTestContext context,String place,String path,double scale,List<String> missing) throws IOException {
        var shot=DecisionRowAlignmentTest.image(context.takeScreenshot("hoi-text-picture-"+place+"-gui2"));
        var art=context.computeOnClient(client->DecisionRowAlignmentTest.resource(client,path));
        double difference=drawn(shot,art,scale);
        if(difference>16)missing.add(place+" "+path+" "+difference);
    }
    private static double drawn(BufferedImage screen,BufferedImage art,double scale) {
        int columns=16,rows=8,samples=columns*rows,width=(int)Math.round(art.getWidth()*scale),height=scale==1?(art.getHeight()+1)/2*2:(int)Math.round(art.getHeight()*scale);
        int[] xs=new int[samples],ys=new int[samples],colors=new int[samples];
        for(int i=0;i<samples;i++) {
            xs[i]=2+(width-5)*(i%columns)/(columns-1);ys[i]=2+(height-5)*(i/columns)/(rows-1);
            colors[i]=art.getRGB((2*xs[i]+1)*art.getWidth()/(2*width),(2*ys[i]+1)*art.getHeight()/(2*height));
        }
        long least=Long.MAX_VALUE;
        for(int top=0;top+height<=screen.getHeight();top++)for(int left=0;left+width<=screen.getWidth();left++) {
            long total=0;
            for(int i=0;i<samples&&total<least;i++)if(colors[i]>>>24>=240)total+=DecisionRowAlignmentTest.difference(screen.getRGB(left+xs[i],top+ys[i]),colors[i]);
            least=Math.min(least,total);
        }
        return least/(double)samples;
    }
    private static void hover(ClientGameTestContext context,double x,double y,int ticks) {
        context.getInput().setCursorPos(x*2,y*2);context.waitTicks(ticks);
    }
    private static double[] centre(Screen screen,String label) {
        var button=screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).filter(value->value.getMessage().getString().equals(label)).findFirst().orElseThrow();
        return new double[]{button.getX()+button.getWidth()/2.0,button.getY()+button.getHeight()/2.0};
    }
    private static void press(Screen screen,double x,double y) {
        var click=new MouseButtonEvent(x,y,new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0));
        screen.mouseClicked(click,false);screen.mouseReleased(click);
    }
    private static Object call(Object target,String name,String... values) {
        try {
            var method=target.getClass().getDeclaredMethod(name,values.length==0?new Class<?>[0]:new Class<?>[]{String.class});method.setAccessible(true);
            return method.invoke(target,(Object[])values);
        } catch(ReflectiveOperationException failure) {throw new AssertionError(failure);}
    }
}
