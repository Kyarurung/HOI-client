package dev.hoi.client.screen.decision;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.decision.DecisionPayloads;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Vector2f;

final class DecisionMarketNamesTest {
    private record Market(String fixture,String category,int decisions) {}
    private record Drawn(String text,float x,float y,float right,int color,int[] cell) {}
    private static final int EDGE=0xFF000000;
    private static final List<Market> MARKETS=List.of(new Market("pak-nukes","small_arms_market",6),new Market("pak-nukes","vic_market",10),
            new Market("prk-black-market","Small_arms_market_black",11));
    private DecisionMarketNamesTest() {}
    static void run(ClientGameTestContext context) {
        try {
            var requests=new ArrayList<DecisionPayloads.Request>();
            for(int[] size:List.of(new int[]{2560,1440},new int[]{1280,720})) {
                context.getInput().resizeWindow(size[0],size[1]);
                context.runOnClient(client->client.options.guiScale().set(2));
                for(var market:MARKETS) {
                    DecisionNamelessTest.open(context,pages(market),requests,rows(market).getLast().id());
                    DecisionScreenSourceTest.screenshot(context,"hoi-decisions-market-names-"+market.category().toLowerCase(Locale.ROOT)+"-"+size[0]+"x"+size[1]+"-gui2",size);
                }
            }
            for(var market:MARKETS) {
                var rows=rows(market);
                if(rows.size()!=market.decisions())throw new AssertionError("Every decision of a market belongs to its source fixture: "+market+" "+rows.size());
                DecisionNamelessTest.open(context,pages(market),requests,rows.getFirst().id());
                context.runOnClient(client->{for(var row:rows)name(client,(DecisionScreen)client.gui.screen(),row,true);});
            }
            var strike=rows(new Market("pak-nukes","PAK_nukes_cat",0)).stream().filter(row->!row.name().isEmpty()).findFirst().orElseThrow();
            DecisionNamelessTest.open(context,pages(MARKETS.getFirst()),requests,strike.id());
            context.runOnClient(client->name(client,(DecisionScreen)client.gui.screen(),strike,false));
            var active=rows(new Market("prc-active","",0)).stream().filter(row->row.remainingHours()>0).findFirst().orElseThrow();
            DecisionNamelessTest.open(context,pages(new Market("prc-active","",0)),requests,active.id());
            context.runOnClient(client->{
                if(letters(client,(DecisionScreen)client.gui.screen(),active).stream().noneMatch(text->text.text().equals((active.remainingHours()+23)/24+"일")))throw new AssertionError("The remaining days of a decision must be drawn: "+active);
                var drawn=new ArrayList<Drawn>();
                UiText.text(recorder(client,drawn),client.font,Component.literal("최후의 저항 @CHI"),0,0,-1);
                String label=drawn.getFirst().text(),focus=Tooltips.officerText("@PRC@PRK §Y조선의 운명§! @UK2").getString();
                if(!label.matches("최후의 저항 [\\ue000-\\uf8ff]")||!focus.matches("[\\ue000-\\uf8ff]{2} 조선의 운명 @UK2"))throw new AssertionError("A country mark must become its flag on every common text path: "+label+" / "+focus);
            });
        } catch(IOException failure) {throw new UncheckedIOException(failure);}
        finally {context.setScreen(()->null);context.getInput().resizeWindow(1600,1000);context.waitTicks(3);}
    }
    @SuppressWarnings("unchecked")
    private static void name(Minecraft client,DecisionScreen screen,DecisionPayloads.Row row,boolean banner) {
        var texts=letters(client,screen,row).stream().filter(text->text.cell()!=null).toList();int[] box=DecisionNamelessTest.reach(screen,row.id());
        var frame=(UiMenuStyle.Frame)DecisionNamelessTest.value(screen,"frame");
        int picture=UiAssets.imageSize(DecisionScreen.asset((Map<String,String>)DecisionNamelessTest.value(screen,"assets"),row.icon(),"icon"))[0];
        if(banner!=picture>512)throw new AssertionError("Unexpected picture width: "+row.id()+" "+picture);
        int left=frame.ix(14+(banner?55:Math.max(55,32+picture/2.0)));
        var name=texts.stream().filter(text->Math.abs(text.cell()[0]-left)<=1).toList();
        String expected=((DecisionText)DecisionNamelessTest.value(screen,"text")).component(row.name()).getString();
        String shown=plain(name.stream().map(Drawn::text).collect(Collectors.joining()));
        if(shown.isBlank()||!shown.equals(plain(expected)))throw new AssertionError("A decision must show its name at the source place of its row: "+row.id()+" '"+shown+"' of '"+row.name()+"' in "+texts);
        if(expected.contains("@")||row.name().contains("@")==expected.equals(plain(expected)))throw new AssertionError("The country mark of a name must be a flag: "+row.id()+" '"+expected+"'");
        int[] cell=name.getFirst().cell();
        if(name.stream().noneMatch(text->text.right()>cell[0]&&text.x()<cell[2]))throw new AssertionError("The name lies outside its cell: "+row.id()+" "+name);
        if(cell[2]>box[0]+box[2]||texts.stream().filter(text->!name.contains(text)).anyMatch(text->text.x()<cell[2]))
            throw new AssertionError("The name must end before the cost: "+row.id()+" "+cell[2]+" "+texts);
    }
    private static List<Drawn> letters(Minecraft client,DecisionScreen screen,DecisionPayloads.Row row) {
        int[] box=DecisionNamelessTest.reach(screen,row.id());var drawn=new ArrayList<Drawn>();
        screen.extractRenderState(recorder(client,drawn),-1,-1,0);
        var texts=drawn.stream().filter(text->text.right()>box[0]&&text.x()<box[0]+box[2]&&text.y()>=box[1]&&text.y()<box[1]+box[3]).toList();
        var letters=texts.stream().filter(text->text.color()!=EDGE).toList();float pixel=1f/client.getWindow().getGuiScale();
        for(var letter:letters)if(!plain(letter.text()).isBlank()&&texts.stream().filter(text->text.color()==EDGE&&text.text().equals(letter.text())&&Math.max(Math.abs(text.x()-letter.x()),Math.abs(text.y()-letter.y()))==pixel).count()!=8)
            throw new AssertionError("The letters of a decision row need the black edge of their source font: "+row.id()+" "+letter+" in "+texts);
        return letters;
    }
    private static String plain(String text) {return text.replaceAll("[\\ue000-\\uf8ff]","");}
    private static GuiGraphicsExtractor recorder(Minecraft client,List<Drawn> drawn) {
        var cells=new ArrayDeque<int[]>();
        return new GuiGraphicsExtractor(client,new GuiRenderState(),-1,-1) {
            @Override public void enableScissor(int left,int top,int right,int bottom) {super.enableScissor(left,top,right,bottom);cells.push(new int[]{left,top,right,bottom});}
            @Override public void disableScissor() {super.disableScissor();cells.pop();}
            @Override public void text(Font font,FormattedCharSequence line,int x,int y,int color,boolean shadow) {
                var value=new StringBuilder();line.accept((index,style,point)->{value.appendCodePoint(point);return true;});
                var place=pose().transformPosition(new Vector2f(x,y));
                drawn.add(new Drawn(value.toString(),place.x,place.y,place.x+font.width(line),color,cells.peek()));
                super.text(font,line,x,y,color,shadow);
            }
        };
    }
    private static JsonArray pages(Market market) throws IOException {
        return JsonParser.parseString(Files.readString(Path.of(Objects.requireNonNull(System.getenv("HOI_DECISION_PREVIEW")),market.fixture()+"-pages.json"))).getAsJsonArray();
    }
    private static List<DecisionPayloads.Row> rows(Market market) throws IOException {
        var rows=new ArrayList<DecisionPayloads.Row>();
        for(var page:pages(market))for(var row:new DecisionPayloads.Response("00000000-0000-0000-0000-000000000000",page.toString()).view().rows())if(market.category().isEmpty()||row.category().equals(market.category()))rows.add(row);
        return rows;
    }
}
