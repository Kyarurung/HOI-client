package dev.hoi.client.screen.industry;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ui.*;
import dev.hoi.protocol.dialog.DialogView;
import dev.hoi.client.screen.commander.CommanderConfirmation;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.screen.dialog.DialogScreen;
import dev.hoi.client.ui.country.*;
import dev.hoi.client.ui.hud.HudVisibility;
import dev.hoi.client.ui.tooltip.*;
import java.util.*;
import java.util.function.BiConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;

public final class IndustryOrganization extends DialogScreen {
    private final Screen parent;
    private IndustryOrganization detailBackdrop;
    private final Map<String,AbstractWidget> buttons=new LinkedHashMap<>();
    private final Map<String,DialogView.Tile> nodes=new LinkedHashMap<>();
    private int left,top,pane,panelHeight,scroll,sideScroll,queueScroll;
    private int queueX(){return width/2-125;}
    private int queueHeight(){return Math.min(360,height-12);}
    private int queueY(){return Math.clamp(height/2-125,6,height-queueHeight()-6);}
    private int queueRow(int index){return queueY()+72+index*27-queueScroll;}
    private int popupX(){return (width-240)/2;}
    private int popupY(){return (height-161)/2;}
    private int policyRow(int index){return top+55+index*50-scroll;}
    private int treeTop(){return top+38;}
    private int treeBottom(){return top+panelHeight-5;}
    private List<net.minecraft.util.FormattedCharSequence> popupLines=List.of();
    private int popupScroll;
    private boolean pending,queueOpen;
    private int draggingScroll=-1;
    private String confirmation="",dragToken="",moveToken="";
    private int moveTarget=-1,movePrevious=-1,tooltipScroll;
    private String hoveredText="";
    private Tooltips.ScrolledTooltip tooltipBounds;
    public IndustryOrganization(DialogView view,Screen parent){this(view,parent,DialogCoordinator::choose);}
    IndustryOrganization(DialogView view,Screen parent,BiConsumer<DialogView,String> send){super(view,send);this.parent=parent;}
    public Screen parent(){return parent;}
    @Override public Screen backdrop(){return (policies()||queueOpen)&&detailBackdrop!=null?detailBackdrop:parent;}
    @Override public boolean covers(double x,double y){
        return (queueOpen?x>=queueX()&&x<queueX()+248&&y>=queueY()&&y<queueY()+queueHeight():x>=left&&x<left+pane&&y>=top&&y<top+panelHeight)
                ||!confirmation.isEmpty()&&x>=popupX()&&x<popupX()+240&&y>=popupY()&&y<popupY()+161;
    }
    public void dismiss(){DialogCoordinator.setContent(parent);}
    AbstractWidget control(String id){return buttons.get(id);}
    public static String art(String name){return "mio/ui/gfx_"+name+"/frame_0";}
    static String equipmentIcon(String token){return art(token.startsWith("mio_cat_")?token:"military_industrial_organization_"+token);}
    private void icon(GuiGraphicsExtractor g,String path,int x,int y,int w,int h){if(!UiAssets.draw(g,path,x,y,w,h)&&path.startsWith("mio/country/")){String[] parts=path.split("/",4);if(parts.length==4)UiAssets.draw(g,"mio/ui/"+parts[3],x,y,w,h);}}
    private boolean policies(){return view().image().equals("organization/policies");}
    private boolean offered(String id){return view().choices().stream().anyMatch(c->c.id().equals(id));}
    private DialogView.Tile tile(String section){return view().tiles().stream().filter(t->t.section().equals(section)).findFirst().orElse(null);}
    private List<DialogView.Tile> tiles(String prefix){return view().tiles().stream().filter(t->t.section().startsWith(prefix)).toList();}
    private List<DialogView.Tile> queued(){return tiles("trait/").stream().filter(t->!t.value().isEmpty()).sorted(Comparator.comparingInt(t->Integer.parseInt(t.value()))).toList();}
    private void button(String id,String label,int x,int y,int w,int h,boolean enabled,Runnable action){
        var b=new UiMenuButton(label,x,y,w,h,action);b.setTooltip(null);b.active=enabled;buttons.put(id,b);addRenderableWidget(b);
    }
    private void clipped(String id,String label,int x,int y,int w,int h,int from,int to,boolean enabled,Runnable action){
        int start=Math.max(from,y),end=Math.min(to,y+h);
        if(end>start)button(id,label,x,start,w,end-start,enabled,action);
    }
    private void send(String id){
        if(pending||view().token().isEmpty()||!offered(id))return;
        pending=true;buttons.values().forEach(b->b.active=false);super.choose(id);
    }
    private void confirm(String id){if(!pending&&offered(id)){confirmation=id;popupScroll=0;rebuildWidgets();}}
    private void advanceMove(){
        if(moveToken.isEmpty())return;
        var order=queued();int from=-1;for(int i=0;i<order.size();i++)if(order.get(i).section().equals("trait/"+moveToken))from=i;
        if(from<0||from==moveTarget||from==movePrevious){moveToken="";return;}
        String id=(from>moveTarget?"up/":"down/")+moveToken;
        if(offered(id)){movePrevious=from;send(id);}else moveToken="";
    }
    @Override public void update(DialogView next){
        if(!next.token().equals(view().token())||next.revision()<view().revision()||pending&&next.revision()==view().revision())return;
        boolean changed=!next.image().equals(view().image());
        if(changed&&next.image().equals("organization/policies"))cacheDetail();
        pending=false;confirmation="";
        if(changed){scroll=0;queueOpen=false;moveToken="";}
        super.update(next);advanceMove();
    }
    private void cacheDetail(){detailBackdrop=new IndustryOrganization(view(),parent,(v,id)->{});detailBackdrop.scroll=scroll;detailBackdrop.sideScroll=sideScroll;detailBackdrop.init(width,height);}
    @Override protected void init(){
        build();
        if(confirmation.isEmpty())return;
        clearWidgets();
        int x=popupX(),y=popupY();
        popupLines=CommanderConfirmation.split(TooltipKeywordIcons.decorateLines(Tooltips.officerText(view().choices().stream().filter(c->c.id().equals(confirmation)).findFirst().orElseThrow().tooltip()),false),215);
        button("cancel-confirm",UiCommandLabels.text("CANCEL","취소"),x+45,y+125,74,18,true,()->{confirmation="";rebuildWidgets();});
        ((UiMenuButton)buttons.get("cancel-confirm")).background(art("button_148x34")).sound("ui.close");
        button("ok-confirm","OK",x+130,y+125,74,18,!pending,()->{String id=confirmation;confirmation="";send(id);rebuildWidgets();});
        ((UiMenuButton)buttons.get("ok-confirm")).background(art("button_148x34"));
    }
    private void build(){
        buttons.clear();nodes.clear();pane=Math.min(policies()?275:640,width-12);panelHeight=Math.min(policies()?250:360,height-12);left=(width-pane)/2;top=(height-panelHeight)/2;
        for(var t:tiles("trait/"))if(t.traitNode()!=null)nodes.put(t.section().substring(6),t);
        if(queueOpen){
            int x=queueX(),y=queueY();button("close-queue","×",x+228,y,19,19,true,()->{queueOpen=false;rebuildWidgets();});((UiMenuButton)buttons.get("close-queue")).caption("").background("menu/close").art(x+229.5f,y+2,16,16.5f).sound("ui.close");
            var order=queued();queueScroll=Math.clamp(queueScroll,0,Math.max(0,order.size()*27-(queueHeight()-78)));
            for(int i=0;i<order.size();i++){
                var t=order.get(i);String token=t.section().substring(6);int row=queueRow(i),end=y+queueHeight()-6;
                clipped("unqueue/"+token,"×",x+214,row+4,19,19,y+72,end,!pending&&offered("unqueue/"+token),()->send("unqueue/"+token));
                if(buttons.get("unqueue/"+token) instanceof UiMenuButton remove)remove.caption("").background("menu/close").art(x+215,row+5.5f,16,16.5f);
                clipped("queue-row/"+token,t.name(),x+10,row,204,27,y+72,end,false,()->{});
            }
            return;
        }
        button("close","×",left+pane-22,top+2,18,18,true,this::onClose);((UiMenuButton)buttons.get("close")).caption("").background("menu/close").art(left+pane-(policies()?18:19),top+2,16,16.5f).sound("ui.close");
        if(policies())buttons.put("back",buttons.get("close"));
        if(policies()){
            var rows=tiles("policy/");scroll=Math.clamp(scroll,0,scrollbar(0).maximum());
            for(int i=0;i<rows.size();i++){
                var t=rows.get(i);String id="attach/"+t.section().substring(7);
                clipped(id,t.name(),left+5,policyRow(i),260,50,top+55,top+panelHeight-8,!pending&&offered(id),()->confirm(id));
                if(buttons.containsKey(id))buttons.get(id).setTooltip(Tooltips.createOfficer(t.detail()));
            }
            return;
        }
        button("queue","특성 대기열"+(queued().isEmpty()?"":" ("+queued().size()+")"),left+20,top+85,111,18,true,()->{cacheDetail();queueOpen=true;rebuildWidgets();});((UiMenuButton)buttons.get("queue")).background(art("button_221x34"));
        button("policies","정책",left+10,top+panelHeight-50,134,40,!pending&&offered("policies"),()->send("policies"));
        ((UiMenuButton)buttons.get("policies")).background(art("mio_policy_slot_button"));
        if(tile("policy")!=null&&!tile("policy").name().isEmpty())((UiMenuButton)buttons.get("policies")).captionedByScreen();
        buttons.get("policies").setTooltip(Tooltips.createOfficer(Optional.ofNullable(tile("policy")).map(DialogView.Tile::detail).orElse("")));
        var traits=tiles("trait/");int maxRow=traits.stream().map(DialogView.Tile::traitNode).filter(Objects::nonNull).mapToInt(DialogView.TraitNode::row).max().orElse(0);
        scroll=Math.clamp(scroll,0,Math.max(0,maxRow*56+96-(panelHeight-30)));
        for(var t:traits){if(t.traitNode()==null)continue;String token=t.section().substring(6);nodes.put(token,t);clipped(t.section(),t.name(),nodeX(t),nodeY(t),32,40,treeTop(),treeBottom(),false,()->{});if(buttons.containsKey(t.section()))buttons.get(t.section()).setTooltip(Tooltips.createOfficer(t.detail()));}
    }
    private void funds(GuiGraphicsExtractor g,DialogView.Tile summary){
        g.pose().pushMatrix();g.pose().translate(left+64.5f,top+53);g.pose().scale(.5f);
        UiAssets.draw(g,art("leader_exp_bg"),0,0,171,11);
        UiAssets.draw(g,art("leader_exp_fg_mid_background"),0,-1,171,11);
        if(summary.gauge()!=null){
            int progress=(int)Math.round(171*Math.clamp(summary.gauge().fraction(),0,1));
            if(progress>0)g.blit(net.minecraft.resources.Identifier.parse("hoi:textures/gui/"+art("leader_exp_fg_mid_fill")+".png"),0,-1,progress,10,0,progress/171f,0,1);
            UiAssets.draw(g,art("leader_exp_fg_begin"),0,0,3,11);
            UiAssets.draw(g,art("leader_exp_fg_end"),Math.min(168,progress),0,3,11);
        }
        g.pose().popMatrix();
    }
    private int nodeX(DialogView.Tile t){return left+170+t.traitNode().column()*44;}
    private int nodeY(DialogView.Tile t){return top+56+t.traitNode().row()*56-scroll;}
    private void text(GuiGraphicsExtractor g,String value,int x,int y,int w,int h,int color){text(g,UiNativeFont.VCR02_14,value,x,y,w,h,color);}
    private static void text(GuiGraphicsExtractor g,UiNativeFont face,String value,int x,int y,int w,int h,int color){UiText.leftSingleLine(g,face.font(),TooltipKeywordIcons.decorateLines(Tooltips.officerText(value),false),x,y,w,h,color);}
    private boolean over(DialogView.Tile t,int mx,int my){int x=nodeX(t),y=nodeY(t);return mx>=x&&mx<x+32&&my>=Math.max(treeTop(),y)&&my<Math.min(treeBottom(),y+40);}
    private void queueFrame(GuiGraphicsExtractor g,DialogView.Tile t,int x,int y){
        String token=t.section().substring(6);int position=Integer.parseInt(t.value());
        int first=queued().stream().filter(q->q.traitNode().assignable()).mapToInt(q->Integer.parseInt(q.value())).findFirst().orElse(Integer.MAX_VALUE);
        boolean barred=nodes.entrySet().stream().anyMatch(e->e.getValue().traitNode().owned()&&(t.traitNode().exclusive().contains(e.getKey())||e.getValue().traitNode().exclusive().contains(token)));
        if(position<=first||barred)UiAssets.draw(g,"mio/ui/gfx_topbar_alert_bg/frame_"+(position==first&&!barred?3:1),x,y,13,13);
        else for(int side:new int[]{0,10})g.blit(net.minecraft.resources.Identifier.parse("hoi:textures/gui/mio/ui/gfx_topbar_alert_bg/frame_3.png"),x+side,y,x+side+3,y+13,16.5f/17,16.5f/17,0,1);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        HudVisibility.behind(g,this,mx,my,delta);
        int popupMouseX=mx,popupMouseY=my;if(!confirmation.isEmpty()){mx=-1;my=-1;}
        String hovered="";int tipX=mx,tipY=my;boolean traitTooltip=false;
        var frame=new UiMenuStyle.Frame(left,top,.5f);
        if(!queueOpen){frame.tile(g,art("tiled_plain_bg"),0,0,pane*2,panelHeight*2,64,UiMenuStyle.TILE);
        if(policies()){frame.tile(g,art("tiled_plain_bg"),0,0,pane*2,100,64,UiMenuStyle.TILE);frame.tile(g,art("tiled_window2_1b_border"),0,100,pane*2,panelHeight*2-100,64,UiMenuStyle.TILE);UiNativeFont.HOI_36HEADER.draw(g,Tooltips.officerText(view().title()),left+10,top+12.6,pane-20,0xFFFFFFFF,0);}else UiNativeFont.VCR02_26.draw(g,Tooltips.officerText(view().subtitle()),left+10,top+15.6,230,0xFFFFFFFF,-1);
        hovered=!policies()&&mx>=left+160&&mx<left+pane-6&&my>=top+26&&my<top+panelHeight-6?view().body():"";
        if(policies()){
            UiText.centered(g,UiNativeFont.HOI_18MBS.font(),view().subtitle(),left+10,top+26,pane-20,16,UiMenuStyle.TEXT,false);var rows=tiles("policy/");g.enableScissor(left+5,top+55,left+265,top+panelHeight-8);
            for(int i=0;i<rows.size();i++){
                var t=rows.get(i);int y=policyRow(i);boolean offered=offered("attach/"+t.section().substring(7))||t.overlay().equals("current");
                var row=new UiMenuStyle.Frame(left+5,y,.5f);row.art(g,art("mio_entry_bg"),0,0,offered);
                String icon=t.icon();if(UiAssets.imageSize(icon)[0]==0&&icon.startsWith("mio/country/"))icon="mio/ui/"+icon.split("/",4)[3];
                row.art(g,icon,15,25,offered);
                text(g,UiNativeFont.HOI_20BS,t.name(),left+59,y+16,pane-125,18,t.overlay().equals("current")?0xFF80DD80:UiMenuStyle.TEXT);text(g,UiNativeFont.HOI_18MBS,"£GFX_pol_power_icon §Y"+t.value(),left+213,y+16,50,18,UiMenuStyle.ACCENT);
                if(mx>=left+5&&mx<left+265&&my>=Math.max(top+55,y)&&my<Math.min(top+panelHeight-8,y+50))hovered=t.detail();
            }
            g.disableScissor();scrollbar(0).draw(g,scroll);
        }else{
            frame.tile(g,art("tiled_plain_bg"),5,50,310,100,64,UiMenuStyle.TILE);
            frame.tile(g,art("tiled_window2_1b_border"),5,150,310,panelHeight*2-160,64,UiMenuStyle.TILE);var summary=tile("summary");if(summary!=null){UiAssets.draw(g,summary.icon(),left+10,top+33,32,30);UiAssets.drawExact(g,art("land_battle_leader_skill_bg"),left+43,top+38,17.5f,25);UiText.level(g,UiNativeFont.VCR02_18,Tooltips.officerText(summary.value()),left+43,top+41,17,UiMenuStyle.TEXT);var points=tile("points");if(points!=null)text(g,points.name(),left+65,top+38,86,10,UiMenuStyle.TEXT);funds(g,summary);if(summary.gauge()!=null&&mx>=left+64&&mx<left+150&&my>=top+50&&my<top+63)hovered=summary.gauge().tooltip();else if(points!=null&&mx>=left+64&&mx<left+150&&my>=top+38&&my<top+48)hovered=points.detail();else if(mx>=left+43&&mx<left+61&&my>=top+38&&my<top+63)hovered=summary.detail();}
            int sideTop=top+108,sideBottom=top+panelHeight-50;
            int content=sideContentHeight(),visible=sideBottom-sideTop;
            sideScroll=Math.clamp(sideScroll,0,Math.max(0,content-visible));
            g.enableScissor(left+8,sideTop,left+154,sideBottom);int y=sideTop-sideScroll;
            UiText.centered(g,UiNativeFont.VCR02_16.font(),Tooltips.officerText("속성",true),left+12,y,135,16,UiMenuStyle.TEXT,false);y+=19;
            for(var t:tiles("attribute/")){String value=t.section().endsWith("assign_cost")?"£GFX_pol_power_icon "+t.value()+"/일":t.value();text(g,t.name()+": "+(t.icon().equals("good")?"§G":"§Y")+value,left+12,y,137,14,UiMenuStyle.TEXT);if(mx>=left+8&&mx<left+154&&my>=Math.max(sideTop,y)&&my<Math.min(sideBottom,y+14))hovered=t.detail();y+=15;}
            UiText.centered(g,UiNativeFont.VCR02_16.font(),Tooltips.officerText("장비 혜택",true),left+12,y,135,16,UiMenuStyle.TEXT,false);y+=18;var type=tile("type");if(type!=null){UiText.left(g,font,type.name(),left+12,y,135,typeHeight()-3,0xFFFFAA00);y+=typeHeight();}
            for(var t:tiles("equipment/")){UiAssets.draw(g,equipmentIcon(t.section().substring(10)),left+12,y+5,23,23);text(g,t.name(),left+38,y,110,14,UiMenuStyle.TEXT);var counts=t.value().split("/",-1);if(counts.length==2){UiAssets.draw(g,art("design_team_icon"),left+39,y+17,10,10);text(g,UiNativeFont.VCR02_18,counts[0],left+52,y+16,30,12,UiMenuStyle.TEXT);UiAssets.draw(g,art("industrial_manufacturer_icon"),left+83,y+17,10,10);text(g,UiNativeFont.VCR02_18,counts[1],left+96,y+16,30,12,UiMenuStyle.TEXT);}if(mx>=left+8&&mx<left+154&&my>=Math.max(sideTop,y)&&my<Math.min(sideBottom,y+37))hovered=t.detail();y+=37;}
            g.disableScissor();if(content>visible)scrollbar(1).draw(g,sideScroll);g.enableScissor(left+160,top+25,left+pane-5,top+panelHeight-5);
                frame.art(g,art("mio_details_background"),320,50);
                UiAssets.tiledNineSlice(g,art("mio_header_transparent"),left+160,top+25,pane-166,22,16,.5);
                for(var t:tiles("header/")){int x=left+186+(int)(Double.parseDouble(t.value())*44);UiText.centeredSingleLine(g,font,Tooltips.officerText(t.name(),true),x-80,top+30,160,12,UiMenuStyle.TEXT);}
                g.enableScissor(left+160,treeTop(),left+pane-5,treeBottom());
                var lines=new HashMap<String,DialogView.TraitNode>();String target="";for(var entry:nodes.entrySet()){lines.put(entry.getKey(),entry.getValue().traitNode());if(over(entry.getValue(),mx,my))target=entry.getKey();}
                g.pose().pushMatrix();g.pose().translate(left+163,top+47-scroll);g.pose().scale(.5f);UiTraitLines.MANUFACTURER.draw(g,lines,target);g.pose().popMatrix();
                for(var entry:nodes.entrySet()){
                    var first=entry.getValue();var node=first.traitNode();
                    var second=nodes.entrySet().stream().filter(e->{var n=e.getValue().traitNode();return n.row()==node.row()&&n.column()>node.column()&&(node.exclusive().contains(e.getKey())||n.exclusive().contains(entry.getKey()));})
                            .map(Map.Entry::getValue).min(Comparator.comparingInt(t->t.traitNode().column())).orElse(null);
                    if(second==null)continue;
                    int x=nodeX(first)+30,end=nodeX(second)+2,linkY=nodeY(first)+6;
                    g.blit(net.minecraft.resources.Identifier.parse("hoi:textures/gui/"+art("focus_exclusive_line1")+".png"),x+8,linkY+5,end-8,linkY+11,0,1,0,1);
                    UiAssets.draw(g,"mio/ui/gfx_focus_link_exclusive/frame_1",x,linkY,16,16);
                    UiAssets.draw(g,"mio/ui/gfx_focus_link_exclusive/frame_2",end-16,linkY,16,16);
                    UiAssets.draw(g,art("focus_link_exclusive"),(x+end)/2-8,linkY,16,16);
                }
                for(var t:nodes.values()){int x=nodeX(t),y1=nodeY(t);int state=t.traitNode().owned()?0:t.traitNode().available()?1:2;String sprite=t.traitNode().kind().equals("mio_special")?"country_spefific_org_trait_button":"industrial_org_trait_button";UiAssets.draw(g,"mio/ui/gfx_"+sprite+"/frame_"+state,x,y1,32,40);int[] icon=UiAssets.imageSize(t.icon());if(icon[0]>0)UiAssets.drawCentered(g,t.icon(),x+16,y1+16,Math.min(22f/icon[0],24f/icon[1]),0xFFFFFFFF);var bonuses=t.traitNode().bonuses();int bonusWidth=Math.min(25,bonuses.size()*10);for(int i=0;i<bonuses.size();i++){String bonus=bonuses.get(i);int bonusX=CountryFlagStack.left(i,bonuses.size(),x+16-bonusWidth/2,bonusWidth,10);String image=switch(bonus){case "equipment"->"design_team_icon";case "production"->"industrial_manufacturer_icon";default->"organization_modifier_icon";};UiAssets.draw(g,art(image),bonusX,y1+27,10,12);}if(!t.value().isEmpty()){queueFrame(g,t,x+24,y1+22);UiText.centered(g,font,t.value(),x+24,y1+22,13,13,UiMenuStyle.TEXT,false);}if(over(t,mx,my)){hovered=t.detail();traitTooltip=true;}}
            g.disableScissor();g.disableScissor();
        }
        for(var entry:buttons.entrySet())if(!entry.getKey().startsWith("trait/")&&!entry.getKey().startsWith("attach/")&&!entry.getKey().endsWith("-confirm"))((net.minecraft.client.gui.components.Renderable)entry.getValue()).extractRenderState(g,mx,my,delta);
        if(!policies()&&tile("policy")!=null&&!tile("policy").name().isEmpty()){var policy=tile("policy");icon(g,policy.icon(),left+15,top+panelHeight-44,28,28);text(g,UiNativeFont.VCR02_18,policy.name(),left+48,top+panelHeight-45,93,16,UiMenuStyle.BUTTON);text(g,policy.value(),left+48,top+panelHeight-29,93,14,UiMenuStyle.ACCENT);}
        }
        if(queueOpen){
            int x=queueX(),y=queueY();g.nextStratum();frame=new UiMenuStyle.Frame(x,y,.5f);
            frame.tile(g,art("tiled_plain_bg"),0,0,495,queueHeight()*2,64,UiMenuStyle.TILE);frame.tile(g,art("tiled_plain_bg"),0,0,495,140,64,UiMenuStyle.TILE);
            frame.tile(g,art("tiled_window2_1b_border"),0,135,495,queueHeight()*2-136,64,UiMenuStyle.TILE);
            UiNativeFont.VCR02_26.draw(g,net.minecraft.network.chat.Component.literal("특성 대기열"),x,y+12.6,248,0xFFFFFFFF,0);
            UiText.rows(g,font,Tooltips.sourceLines(font,"이 제조사가 특성 점수를 가지고 있다면, 이 대기열의 사용 가능한 첫 특성이 획득 완료됩니다.\n특성을 §GShift + 클릭§!하여 §Y이 대기열에 추가§!\n§G끌어 놓기§!로 §Y대기열 순서 변경§!",238),x,y+22,248,UiMenuStyle.TEXT,0);
            hovered="";
            var order=queued();g.enableScissor(x,y+72,x+248,y+queueHeight()-6);
            for(int i=0;i<order.size();i++){
                var t=order.get(i);String token=t.section().substring(6);var b=buttons.get("queue-row/"+token);if(b==null)continue;
                int row=queueRow(i);UiAssets.draw(g,t.icon(),x+25,row+4,23,23);queueFrame(g,t,x+14,row+8);
                UiText.centered(g,UiNativeFont.HOI_16MBS.font(),t.value(),x+14,row+8,14,13,UiMenuStyle.TEXT,false);
                text(g,UiNativeFont.HOI_20BS,t.name(),x+58,row+7,154,16,UiMenuStyle.TEXT);if(Tooltips.contains(b,mx,my))hovered=t.detail();
                if(buttons.get("unqueue/"+token) instanceof UiMenuButton remove)remove.extractRenderState(g,mx,my,delta);
            }
            g.disableScissor();buttons.get("close-queue").extractRenderState(g,mx,my,delta);
        }
        if(queueOpen&&scrollbar(2).maximum()>0)scrollbar(2).draw(g,queueScroll);
        if(!confirmation.isEmpty()){
            g.nextStratum();
            dev.hoi.client.ui.UiWindowFade.draw("industry/trait",200,g,()->{
                CommanderConfirmation.drawWindow(g,UiNativeFont.HOI_24HEADER,popupX(),popupY(),240,161,view().choices().stream().filter(c->c.id().equals(confirmation)).findFirst().orElseThrow().label(),popupLines,popupScroll);scrollbar(3).draw(g,popupScroll);
                for(String id:List.of("cancel-confirm","ok-confirm"))buttons.get(id).extractRenderState(g,popupMouseX,popupMouseY,delta);
            });
        }
        if(!hovered.equals(hoveredText)){hoveredText=hovered;tooltipScroll=0;}
        tooltipBounds=hovered.isEmpty()?null:Tooltips.drawSourceScrollable(g,hovered,tipX,tipY,width,height,tooltipScroll,traitTooltip);
    }
    private int typeHeight(){var type=tile("type");return type==null?0:Math.max(19,font.split(net.minecraft.network.chat.Component.literal(type.name()),135).size()*(int)Math.ceil(UiNativeFont.line(font))+3);}
    private int sideContentHeight(){return tiles("attribute/").size()*15+tiles("equipment/").size()*37+38+typeHeight();}
    private UiScrollBar scrollbar(int area){
        return switch(area){
            case 1->new UiScrollBar(left+148,top+92,top+panelHeight-42,panelHeight-158,sideContentHeight());
            case 2->new UiScrollBar(queueX()+237,queueY()+70,queueY()+queueHeight()-5,queueHeight()-78,queued().size()*27);
            case 3->new UiScrollBar(popupX()+227,popupY()+37,popupY()+125,72,CommanderConfirmation.height(popupLines));
            default->new UiScrollBar(left+pane-10,top+55,top+panelHeight-8,panelHeight-63,tiles("policy/").size()*50);
        };
    }
    private void scrollTo(int area,int next){if(area==1)sideScroll=next;else if(area==2)queueScroll=next;else if(area==3)popupScroll=next;else scroll=next;rebuildWidgets();}
    @Override public boolean mouseDragged(MouseButtonEvent event,double dx,double dy){if(draggingScroll>=0){scrollTo(draggingScroll,scrollbar(draggingScroll).offset(event.y()));return true;}return super.mouseDragged(event,dx,dy);}
    @Override public boolean mouseClicked(MouseButtonEvent event,boolean twice){
        int area=!confirmation.isEmpty()?3:queueOpen?2:policies()?0:1;var bar=scrollbar(area);
        if(event.button()==InputConstants.MOUSE_BUTTON_LEFT&&bar.contains(event.x(),event.y())){int current=area==1?sideScroll:area==2?queueScroll:area==3?popupScroll:scroll;if(bar.arrow(event.y()))scrollTo(area,bar.step(event.y(),current,30));else{draggingScroll=area;scrollTo(area,bar.offset(event.y()));}return true;}
        if(event.button()==InputConstants.MOUSE_BUTTON_LEFT&&!pending&&confirmation.isEmpty()){
            if(queueOpen){for(var t:queued()){var b=buttons.get("queue-row/"+t.section().substring(6));if(b!=null&&Tooltips.contains(b,event.x(),event.y())){dragToken=t.section().substring(6);return true;}}}
            else for(var t:nodes.values()){var b=buttons.get(t.section());if(b==null||!Tooltips.contains(b,event.x(),event.y()))continue;String token=t.section().substring(6);if((event.modifiers()&InputConstants.MOD_SHIFT)!=0)send((t.value().isEmpty()?"queue/":"unqueue/")+token);else confirm("unlock/"+token);dev.hoi.client.audio.AudioUiSounds.play("ui.click");return true;}
        }
        return super.mouseClicked(event,twice);
    }
    @Override public boolean mouseReleased(MouseButtonEvent event){if(draggingScroll>=0){draggingScroll=-1;return true;}if(!dragToken.isEmpty()){if(event.button()==InputConstants.MOUSE_BUTTON_LEFT){moveToken=dragToken;movePrevious=-1;moveTarget=Math.clamp((int)(event.y()-(queueY()+72)+queueScroll)/27,0,Math.max(0,queued().size()-1));advanceMove();}dragToken="";return true;}return super.mouseReleased(event);}
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){if(tooltipBounds!=null&&tooltipBounds.maxScroll()>0&&(InputConstants.isKeyDown(InputConstants.KEY_LSHIFT)||tooltipBounds.contains(x,y))){tooltipScroll=Math.clamp(tooltipScroll-(int)(vertical*33),0,tooltipBounds.maxScroll());return true;}if(!confirmation.isEmpty()){popupScroll=Math.clamp(popupScroll-(int)(vertical*30),0,scrollbar(3).maximum());return true;}if(queueOpen){queueScroll-=(int)(vertical*27);}else if(!policies()&&x<left+158){sideScroll=Math.clamp(sideScroll-(int)(vertical*30),0,Math.max(0,sideContentHeight()-(panelHeight-158)));}else scroll-=(int)(vertical*28);rebuildWidgets();return true;}
    @Override public void onClose(){if(!confirmation.isEmpty()){confirmation="";rebuildWidgets();return;}if(queueOpen){queueOpen=false;rebuildWidgets();return;}if(policies()&&offered("back")){send("back");return;}super.choose("");dismiss();}
}
