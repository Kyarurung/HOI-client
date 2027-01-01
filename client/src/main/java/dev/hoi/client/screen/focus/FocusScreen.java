package dev.hoi.client.screen.focus;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.HoiClient;
import dev.hoi.client.ui.*;
import dev.hoi.protocol.country.*;
import dev.hoi.protocol.focus.*;
import dev.hoi.client.ui.hud.*;
import dev.hoi.client.ui.tooltip.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import java.util.*;
import java.util.function.Consumer;

public final class FocusScreen extends Screen {
    private static final int NODE_W=84,NODE_H=72,X_PITCH=48,SOURCE_GRID_X=25,SOURCE_NAME_W=167;
    private static final double SHINE_DISTANCE=.03;
    private static final float Y_PITCH=72.5f;
    private final String token=UUID.randomUUID().toString();
    private final Consumer<FocusPayloads.Request> sender;
    private final boolean fixture;
    private final String target;
    private final Screen parent;
    private final FocusDetail detailPanel=new FocusDetail();
    private final FocusLinks links=new FocusLinks();
    private FocusPayloads.View view;
    private FocusPayloads.Detail detail;
    private final Map<String,FocusPayloads.Detail> hoverDetails=new HashMap<>();
    private final UiSpriteMotion.Wave shineWave=new UiSpriteMotion.Wave();
    private String shineTarget="";
    private long shineSince;
    private String hoverTarget="",hoverQuery="",hoverText="";
    private EditBox search;
    private UiMenuButton searchClear;
    private Button detailClose,detailStart;
    private String query="",selected="",completionTarget="";
    private float zoom=1,panX,panY;
    private boolean centered,panning,draggingDetail,detailDirty,extended;
    private int top,ticks=999,pendingTicks;
    private FocusPayloads.Request pending,queryRequest,recoveryRequest;
    public FocusScreen(){this(null,ClientPlayNetworking::send,false,"",null);}
    public FocusScreen(Screen parent,String target){this(null,ClientPlayNetworking::send,false,target.equals(ClientCampaignHud.country())?"":target,parent);}
    public FocusScreen(String completedFocus){this();completionTarget=completedFocus;}
    public FocusScreen(FocusPayloads.View view,Consumer<FocusPayloads.Request> sender){this(view,sender,true,"",null);}
    FocusScreen(FocusPayloads.View view,Consumer<FocusPayloads.Request> sender,String target,Screen parent){this(view,sender,true,target,parent);}
    private FocusScreen(FocusPayloads.View view,Consumer<FocusPayloads.Request> sender,boolean fixture,String target,Screen parent){super(Component.literal("중점 계통도"));this.view=view;this.sender=sender;this.fixture=fixture;this.target=target;this.parent=parent;extended=view!=null && (view.ack()!=null || view.detail()!=null);}
    public String token(){return token;}
    public String target(){return target;}
    public static void resourcesReloaded(){FocusInlays.clear();}
    String searchText(){return query;}
    float zoomLevel(){return zoom;}
    float panX(){return panX;}
    float panY(){return panY;}
    String selectedId(){return selected;}
    boolean pendingAction(){return pending!=null;}
    String detailId(){return detail==null?"":detail.id();}
    int detailScroll(){return detailPanel.scroll();}
    int[] detailBounds(){return selected.isEmpty()?null:detailPanel.bounds().array();}
    int[] requirementBounds(){return selected.isEmpty()?null:detailPanel.requirements().array();}
    String sourceDetailText(){if(detail==null)return "";return detail.description()+"\n"+String.join("\n",detail.requirements().stream().map(FocusPayloads.DetailLine::text).toList())+"\n"+String.join("\n",detail.rewards().stream().map(FocusPayloads.DetailLine::text).toList());}
    int[] nodeBounds(String id){var n=view==null?null:view.nodes().stream().filter(value -> value.id().equals(id)).findFirst().orElse(null);return n==null?null:new int[]{(int)(x(n)-NODE_W*zoom/2),(int)y(n),(int)(NODE_W*zoom),(int)(NODE_H*zoom)};}
    public void update(FocusPayloads.Response packet) {
        if(!packet.token().equals(token))return;
        if(packet.json().isEmpty()){minecraft.gui.setScreen(null);return;}
        var next=packet.view();
        if(view!=null && !view.country().equals(next.country()) || !target.isEmpty() && !next.country().equals(target)){minecraft.gui.setScreen(null);return;}
        boolean acknowledged=matches(pending,next.ack()),recovered=matches(recoveryRequest,next.ack());
        if(view!=null && view.session().equals(next.session()) && next.revision()<view.revision()) {
            if(acknowledged){pending=null;recoveryRequest=null;rebuildWidgets();}
            return;
        }
        boolean newSession=view!=null && !view.session().equals(next.session());
        if(newSession && extended && !acknowledged && !matches(queryRequest,next.ack()))return;
        boolean treeChanged=view==null || !view.tree().equals(next.tree());
        if(treeChanged){centered=false;clearSelection();detailPanel.resetTree();pending=null;recoveryRequest=null;}
        if(acknowledged || recovered || pending!=null && !extended && (newSession || next.revision()>pending.revision())){pending=null;recoveryRequest=null;}
        if(newSession){queryRequest=null;recoveryRequest=null;}
        extended|=next.ack()!=null || next.detail()!=null;
        if(view==null || newSession || next.revision()!=view.revision()){hoverDetails.clear();hoverQuery="";}
        if(next.detail()!=null){hoverDetails.put(next.detail().id(),next.detail());hoverQuery="";}
        view=next;
        if(!completionTarget.isEmpty()){
            selected=completionTarget;completionTarget="";detailDirty=true;
        }
        if(!selected.isEmpty() && selectedNode()==null){clearSelection();pending=null;recoveryRequest=null;}
        if(pending!=null && !pending.id().isEmpty() && next.nodes().stream().noneMatch(n -> n.id().equals(pending.id()))){pending=null;recoveryRequest=null;}
        if(!selected.isEmpty() && next.detail()!=null && next.detail().id().equals(selected)){detail=next.detail();detailDirty=false;}
        else if(selected.isEmpty())detail=null;
        rebuildWidgets();
    }
    private static boolean matches(FocusPayloads.Request request,FocusPayloads.Ack ack){return request!=null && ack!=null && request.action()==ack.action() && request.session().equals(ack.session()) && request.revision()==ack.revision() && request.id().equals(ack.id());}
    private void clearSelection(){selected="";detail=null;detailDirty=false;panning=false;draggingDetail=false;detailPanel.reset();}
    private void select(String id){if(!selected.equals(id)){selected=id;detail=hoverDetails.get(id);detailDirty=extended && !id.isEmpty() && detail==null;detailPanel.reset();}panning=false;rebuildWidgets();queryDetail();}
    private void queryDetail(){if((detailDirty || extended && !selected.isEmpty() && detail==null && ticks>=40) && pending==null && ticks>=20)request(FocusPayloads.Action.REFRESH,selected);}
    private void request(FocusPayloads.Action action,String id) {
        if(!fixture && !ClientPlayNetworking.canSend(FocusPayloads.Request.TYPE))return;
        boolean mutation=action==FocusPayloads.Action.START || action==FocusPayloads.Action.CANCEL;
        if(mutation && pending!=null)return;
        var packet=new FocusPayloads.Request(action,token,view==null?"":view.session(),view==null?0:view.revision(),id,target);
        if(mutation){pending=packet;pendingTicks=0;}
        else {queryRequest=packet;detailDirty=false;if(pending!=null && pendingTicks>=120)recoveryRequest=packet;}
        ticks=0;sender.accept(packet);
    }
    @Override public void tick(){ticks++;if(pending!=null)pendingTicks++;queryDetail();if(view!=null && pending==null && !detailDirty && !hoverTarget.isEmpty() && !hoverDetails.containsKey(hoverTarget) && ticks>=20 && (!hoverQuery.equals(hoverTarget)||ticks>=120)){hoverQuery=hoverTarget;request(FocusPayloads.Action.REFRESH,hoverTarget);}if((!fixture || pending!=null) && ticks>=120)request(view==null?FocusPayloads.Action.OPEN:FocusPayloads.Action.REFRESH,refreshTarget());}
    @Override protected void rebuildWidgets() {
        var focused=getFocused();
        super.rebuildWidgets();
        if(focused!=null && children().contains(focused))setFocused(focused);
    }
    @Override protected void init() {
        detailClose=null;detailStart=null;
        top=HudMenuBar.height(width)+29;
        HudMenuBar.buttons(width,view==null?"":target.isEmpty()?view.country():ClientCampaignHud.country(),null,HoiClient::openMenu,HudMenuBar.height(width)).forEach(this::addRenderableWidget);
        float unit=HudMenuBar.windowTop(width)/78f,windowTop=HudMenuBar.windowTop(width),center=width-114*unit,middle=windowTop+28.5f*unit;
        int closeLeft=Math.round(width-48*unit),closeTop=Math.round(windowTop+13*unit);
        addRenderableWidget(new UiMenuButton("×",closeLeft,closeTop,Math.round(width-16*unit)-closeLeft,Math.round(windowTop+46*unit)-closeTop,this::onClose)
                .caption("").background("menu/close").art(width-48*unit,windowTop+13*unit,32*unit,33*unit).sound("ui.close"));
        int split=Math.round(center+17.5f*unit),artTop=Math.round(middle-17.5f*unit),artBottom=Math.round(middle+17.5f*unit),minusLeft=Math.round(center-21*unit);
        var zoomTip=Tooltips.createOfficer(UiCommandLabels.text("FOCUS_ZOOM_SLIDER_TOOLTIP","클릭하거나 §G마우스 휠§!을 사용하여 중점 계통도를 확대/축소"));
        var zoomIn=new UiMenuButton("+",split,artTop,Math.round(center+56*unit)-split,artBottom-artTop,() -> zoom(1.15,width/2.0,(height+top)/2.0)).caption("").background("none");
        var zoomOut=new UiMenuButton("−",minusLeft,artTop,split-minusLeft,artBottom-artTop,() -> zoom(1/1.15,width/2.0,(height+top)/2.0)).caption("").background("none");
        zoomIn.setTooltip(zoomTip);zoomOut.setTooltip(zoomTip);
        addRenderableWidget(zoomIn);addRenderableWidget(zoomOut);
        if(search==null) {
            search=new EditBox(font,0,0,1,font.lineHeight,Component.literal("중점 검색"));
            search.setMaxLength(128);search.setHint(Component.literal(UiCommandLabels.text("FOCUS_SEARCH_TYPE_TEXT","입력하여 검색")).withStyle(net.minecraft.ChatFormatting.WHITE));search.setValue(query);search.setResponder(s -> query=s);
        }
        search.setBordered(false);search.setPosition(Math.round(width-306*unit),Math.round(middle-font.lineHeight/2f));search.setWidth(Math.round(150*unit));addRenderableWidget(search);
        searchClear=new UiMenuButton("검색 지우기",Math.round(width-171*unit),Math.round(windowTop+20*unit),Math.round(18*unit),Math.round(18*unit),() -> search.setValue("")).caption("").background("focus/clear_text");
        searchClear.setTooltip(null);searchClear.visible=!query.isEmpty();addRenderableWidget(searchClear);
        if(view!=null && !centered)centerTree();
        if(!selected.isEmpty()) {
            var n=selectedNode();
            detailPanel.layout(width,height,top);
            detailClose=addRenderableWidget(detailPanel.button(true,() -> {clearSelection();rebuildWidgets();}));
            boolean cancel=n.status().equals("진행 중");
            detailStart=detailPanel.button(false,() -> {request(cancel?FocusPayloads.Action.CANCEL:FocusPayloads.Action.START,n.id());rebuildWidgets();});
            detailStart.setMessage(Component.literal(cancel?"중점 취소":"중점 시작"));
            detailStart.setTooltip(Tooltips.createOfficer(cancel?view.cancelTooltip():view.startTooltip()));
            detailStart.visible=target.isEmpty();
            detailStart.active=target.isEmpty() && pending==null && (cancel?view.cancelable():n.enabled() && (!extended || detail!=null && detail.executable()));
            addRenderableWidget(detailStart);
        }
    }
    private void centerTree() {
        if(view.nodes().isEmpty()){panX=width/2f;panY=top+8;centered=true;return;}
        double minX=view.nodes().stream().mapToDouble(n -> n.x()*X_PITCH).min().orElse(0),maxX=view.nodes().stream().mapToDouble(n -> n.x()*X_PITCH).max().orElse(0);
        double minY=view.nodes().stream().mapToDouble(n -> n.y()*Y_PITCH).min().orElse(0);
        zoom=1;
        panX=(float)(width/2.0-(minX+maxX)*zoom/2);panY=(float)(top+8-minY*zoom);centered=true;
    }
    private float x(FocusPayloads.Node n){return (float)(panX+n.x()*X_PITCH*zoom);}
    private float y(FocusPayloads.Node n){return (float)(panY+n.y()*Y_PITCH*zoom);}
    private FocusPayloads.Node at(double mx,double my) {
        if(view==null || my<top || my>=height-5)return null;
        for(var n:view.nodes())if(mx>=x(n)-NODE_W*zoom/2 && mx<x(n)+NODE_W*zoom/2 && my>=y(n) && my<y(n)+NODE_H*zoom)return n;return null;
    }
    private FocusPayloads.Node selectedNode(){return view==null?null:view.nodes().stream().filter(n -> n.id().equals(selected)).findFirst().orElse(null);}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta) {
        g.nextStratum();
        HudMenuBar.drawBackground(g,width,view==null?CountryHud.UNKNOWN:view.hud(),0);
        g.nextStratum();
        UiAssets.tiledNineSlice(g,"research/source/gfx_tiled_plain_bg2/frame_0",0,HudMenuBar.height(width),width,height-HudMenuBar.height(width),64,.5);
        UiAssets.tiledNineSlice(g,"doctrine/gfx_tiled_bg",0,top-5,width,height-top+5,64,.5);
        UiAssets.tiledNineSlice(g,"commander/commands/tiled_window_1b_border/frame_0",0,top-5,width,height-top+5,64,.5);
        g.nextStratum();
        float unit=HudMenuBar.windowTop(width)/78f,titleX=42*unit;
        UiText.marquee(g,font,Tooltips.officerText((view==null?"":view.name()+" ")+"중점 계통도",true).getVisualOrderText(),titleX,(HudMenuBar.height(width)+top-3)/2f-9,Math.max(30,width-356*unit-titleX),2,UiMenuStyle.TEXT,true,-1);
        drawHeaderArt(g);
        if(searchClear!=null)searchClear.visible=!query.isEmpty();
        g.enableScissor(4,top,width-4,height-5);
        if(view!=null) {
            FocusInlays.draw(g,view.inlays(),panX+inlayShift(view.nodes())*zoom,panY+3*zoom,zoom);
            links.draw(g,view.nodes(),panX,panY,zoom,width,top,height);
            for(var n:view.nodes())drawNode(g,n);
            g.nextStratum();
            for(var n:view.nodes())drawLabel(g,n);
        }
        g.disableScissor();
        boolean overDetail=!selected.isEmpty() && detailPanel.bounds().contains(mx,my);
        for(var child:children())if(child instanceof net.minecraft.client.gui.components.Renderable widget && child!=detailClose && child!=detailStart)widget.extractRenderState(g,overDetail?-1:mx,overDetail?-1:my,delta);
        g.nextStratum();
        if(!selected.isEmpty()) {
            dev.hoi.client.ui.UiWindowFade.draw("focus/detail",500,g,()->{
                detailPanel.draw(g,font,selectedNode(),detail,extended && detail==null,mx,my);
                detailClose.extractRenderState(g,mx,my,delta);detailStart.extractRenderState(g,mx,my,delta);
            });
        }
        hoverTarget="";hoverText="";
        if(!widgetAt(mx,my) && (selected.isEmpty() || !detailPanel.bounds().contains(mx,my))) {var node=at(mx,my);if(node!=null){hoverTarget=node.id();hoverText=TooltipDelay.visible(token+"/"+node.id()+(hoverDetails.containsKey(node.id())?"/detail":""),hoverTooltip(node));var pictured=detailPanel.pictured(hoverText);if(pictured!=null)pictured.tooltip(g,font,hoverText,mx,my,width,height,0);else g.setTooltipForNextFrame(font,Tooltips.tooltipLines(font,hoverText,width),mx,my);}}
        if(!hoverTarget.equals(shineTarget)){shineTarget=hoverTarget;shineSince=UiGlow.clock();}
        HudMenuBar.drawTooltip(g,width,view==null?CountryHud.UNKNOWN:view.hud(),my<HudMenuBar.height(width)?mx:-1,my,0);
    }
    String hoverTooltip(FocusPayloads.Node node) {
        var result=new StringBuilder("§Y").append(node.name()).append("§!");
        var source=hoverDetails.get(node.id());
        if(source!=null) {
            String status=node.status().equals("완료")?UiCommandLabels.text("FOCUS_STATUS_COMPLETED_TOOLTIP","§G완료됨§!"):node.remaining()>0?UiCommandLabels.text("FOCUS_STATUS_INPROGRESS_TOOLTIP","완료 시간: $DAYS|0H$일 ($LEFT|0H$일 남음)"):UiCommandLabels.text("FOCUS_STATUS_TOOLTIP","완료 시간: $DAYS|0H$일");
            result.append("\n\n").append(status.replace("$DAYS|0H$","§H"+FocusDetail.days(source.durationHours())+"§!").replace("$LEFT|0H$","§H"+FocusDetail.daysLeft(node.remaining())+"§!"));
            if(!source.requirements().isEmpty())result.append('\n');
            for(var row:source.requirements())result.append('\n').append(" ".repeat(row.depth()*2)).append(row.text());
            if(!source.rewards().isEmpty()) {
                result.append("\n\n").append(UiCommandLabels.text("FOCUS_REWARD_TOOLTIP","§H효과§!:"));
                for(var row:source.rewards())result.append('\n').append(" ".repeat(row.depth()*2)).append(row.text());
            }
        }
        String click=UiCommandLabels.text("CLICK_DETAILS_CLICK","§G클릭§!하여 세부 사항 보기");
        if(!selected.isEmpty())click+="\n"+UiCommandLabels.text("CLICK_DETAILS_CTRL","§GCtrl+클릭§!하여 다른 창을 열어 놓은 채로 세부 사항 보기");
        return dev.hoi.protocol.ProtocolTooltip.delayed(result.toString(),"\n§!"+UiCommandLabels.text("SEPARATION_LINE","--------------\n").stripTrailing()+"\n",click);
    }
    String hoverText(){return hoverText;}
    String refreshTarget(){return !completionTarget.isEmpty()?completionTarget:selected.isEmpty()?hoverTarget:selected;}
    private void drawNode(GuiGraphicsExtractor g,FocusPayloads.Node n) {
        if(hidden(n))return;
        float left=x(n)-NODE_W*zoom/2,upper=y(n);
        g.pose().pushMatrix();g.pose().translate(left,upper);g.pose().scale(zoom);
        String state=n.status().equals("완료")?"completed":n.enabled()||n.status().equals("진행 중")||n.status().equals("선택 가능")?"available":"unavailable";
        boolean match=searched(n);int tint=match?0xFFFFFFFF:0xFF4D4D4D;
        if(n.status().equals("진행 중"))UiGlow.draw(g,"focus/running","agency/ui/glow",6.75f,8,70.5f,57.5f);
        if(match && !query.isBlank())UiGlow.draw(g,"focus/highlight","focus/highlight",6.75f,8,70.5f,57.5f);
        UiAssets.drawTinted(g,"focus/"+state,0,48,NODE_W,25,tint);
        if(state.equals("completed") || n.status().equals("진행 중"))UiSpriteMotion.draw(g,state.equals("completed")?UiSpriteMotion.COMPLETED:UiSpriteMotion.FOCUS_CURRENT,"focus/"+state,0,48,NODE_W,25);
        long shine=!match || !state.equals("available") || n.status().equals("진행 중")?-1:n.id().equals(shineTarget) && UiGlow.clock()-shineSince<UiSpriteMotion.SHINE_TIME?UiGlow.clock()-shineSince:shineWave.shown((n.x()+n.y())*SHINE_DISTANCE);
        String art=n.icon().matches("[A-Za-z0-9_]+")?"politics/art/"+n.icon().toLowerCase(Locale.ROOT):"";
        boolean drawn=!art.isEmpty() && picture(g,art,tint,shine);
        if(!drawn && !art.isEmpty() && !n.icon().startsWith("GFX_"))drawn=picture(g,"politics/art/gfx_"+n.icon().toLowerCase(Locale.ROOT),tint,shine);
        if(!drawn)picture(g,"politics/empty/focus",tint,shine);
        g.pose().popMatrix();
    }
    private static boolean picture(GuiGraphicsExtractor g,String art,int tint,long shine) {
        int[] size=UiAssets.imageSize(art);
        g.pose().pushMatrix();g.pose().translate(NODE_W/2f,38);g.pose().scale(.5f);
        boolean drawn=UiAssets.drawTinted(g,art,-size[0]/2,-size[1]/2,size[0],size[1],tint);
        if(drawn)UiSpriteMotion.draw(g,UiSpriteMotion.SHINE,art,-size[0]/2,-size[1]/2,size[0],size[1],shine);
        g.pose().popMatrix();
        return drawn;
    }
    private boolean hidden(FocusPayloads.Node n) {
        float x=x(n),y=y(n);
        return x-NODE_W*zoom>width || x+NODE_W*zoom<0 || y-NODE_H*zoom>height || y+NODE_H*zoom<top;
    }
    static float inlayShift(List<FocusPayloads.Node> nodes) {return nodes.isEmpty()?0:(float)(nodes.stream().mapToDouble(FocusPayloads.Node::x).min().orElseThrow()*X_PITCH)-NODE_W/2f-SOURCE_GRID_X;}
    static int sourceWidth(String name) {return name.codePoints().map(point -> point<0x1100?7:14).sum();}
    private boolean searched(FocusPayloads.Node n) {return query.isBlank() || n.name().toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT));}
    private void drawLabel(GuiGraphicsExtractor g,FocusPayloads.Node n) {
        if(hidden(n))return;
        boolean match=searched(n);
        double guiScale=minecraft.getWindow().getGuiScale();
        boolean small=Math.round(zoom*guiScale)<guiScale;
        int pixel=(int)Math.max(guiScale,Math.round(zoom*guiScale));
        float textScale=(float)(pixel/guiScale);
        var name=Tooltips.officerText(n.name());
        var lines=new ArrayList<>(small?List.of(name.getVisualOrderText()):Tooltips.split(font,name,sourceWidth(name.getString())>SOURCE_NAME_W?Math.max(1,(int)(NODE_W*zoom/textScale)):Integer.MAX_VALUE));
        if(lines.size()>2) {
            var rest=new ArrayList<net.minecraft.util.FormattedCharSequence>();
            for(var line:lines.subList(1,lines.size())) {if(!rest.isEmpty())rest.add(net.minecraft.util.FormattedCharSequence.forward(" ",net.minecraft.network.chat.Style.EMPTY));rest.add(line);}
            lines=new ArrayList<>(List.of(lines.getFirst(),net.minecraft.util.FormattedCharSequence.composite(rest)));
        }
        int count=lines.size();
        int pitch=Math.clamp((int)(18*zoom*guiScale)-2-7*pixel,8*pixel,9*pixel);
        int baseline=(int)Math.round((y(n)+62*zoom)*guiScale-(font.lineHeight*pixel+(count-1)*pitch)/2.0);
        for(int i=0;i<count;i++) {
            float lineWidth=Math.min(font.width(lines.get(i))*textScale,NODE_W*zoom);
            float tx=(float)(Math.round((x(n)-lineWidth/2)*guiScale)/guiScale);
            float ty=(float)((baseline+i*pitch)/guiScale);
            UiText.marquee(g,font,lines.get(i),tx,ty,lineWidth,textScale,match?0xFFF0ECDD:0xFF70706A,false,-1);
        }
    }
    private void drawHeaderArt(GuiGraphicsExtractor g) {
        float unit=HudMenuBar.windowTop(width)/78f,windowTop=HudMenuBar.windowTop(width),center=width-114*unit,middle=windowTop+28.5f*unit;
        UiAssets.drawExact(g,"focus/find_editbox",width-346*unit,windowTop+9*unit,200*unit,39*unit);
        zoomHalf(g,"focus/zoom_in",center+14*unit,middle-17.5f*unit,unit,8,28,8,27,31,3);
        zoomHalf(g,"focus/zoom_out",center-21*unit,middle-17.5f*unit,unit,13,32,14,22,34,-3);
    }
    private static void zoomHalf(GuiGraphicsExtractor g,String art,float x,float y,float unit,int left,int right,int upper,int lower,int column,int shift) {
        if(UiAssets.imageSize(art)[0]!=42)return;
        var id=net.minecraft.resources.Identifier.parse("hoi:textures/gui/"+art+".png");
        g.pose().pushMatrix();g.pose().translate(x,y);g.pose().scale(unit);
        g.blit(id,0,0,42,35,0,1,0,1);
        g.blit(id,left,upper,right,lower,column/42f,(column+1)/42f,upper/35f,lower/35f);
        g.blit(id,left+shift,upper,right+shift,lower,left/42f,right/42f,upper/35f,lower/35f);
        g.pose().popMatrix();
    }
    private void zoom(double factor,double mx,double my) {
        float next=(float)Math.clamp(zoom*factor,.35,1.8);float ratio=next/zoom;panX=(float)(mx-(mx-panX)*ratio);panY=(float)(my-(my-panY)*ratio);zoom=next;
    }
    @Override public boolean mouseClicked(MouseButtonEvent event,boolean twice) {
        panning=false;draggingDetail=false;detailPanel.release();
        if(!selected.isEmpty() && detailPanel.bounds().contains(event.x(),event.y())) {
            for(var button:List.of(detailClose,detailStart))if(Tooltips.contains(button,event.x(),event.y())){if(button.mouseClicked(event,twice) && children().contains(button))setFocused(button);return true;}
            if(event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && detailPanel.press(event.x(),event.y()))return true;
            draggingDetail=event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && detailPanel.header(event.x(),event.y());return true;
        }
        if(super.mouseClicked(event,twice))return true;
        if(widgetAt(event.x(),event.y()))return true;
        if(event.y()<top)return false;
        var n=at(event.x(),event.y());
        if(event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && n!=null){setFocused(null);select(n.id());return true;}
        if(event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT || event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT || event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_MIDDLE){panning=true;return true;}
        return super.mouseClicked(event,twice);
    }
    private boolean widgetAt(double x,double y){for(var child:children())if(child instanceof net.minecraft.client.gui.components.AbstractWidget widget && Tooltips.contains(widget,x,y))return true;return false;}
    @Override public boolean mouseDragged(MouseButtonEvent event,double dx,double dy) {if(!selected.isEmpty() && detailPanel.drag(event.y()))return true;if(draggingDetail){detailPanel.move(dx,dy,width,height,top);rebuildWidgets();return true;}if(panning){panX+=(float)dx;panY+=(float)dy;return true;}return super.mouseDragged(event,dx,dy);}
    @Override public boolean mouseReleased(MouseButtonEvent event){panning=false;draggingDetail=false;detailPanel.release();return super.mouseReleased(event);}
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){if(!selected.isEmpty() && detailPanel.scroll(x,y,vertical))return true;if(y>=top){zoom(Math.pow(1.1,vertical),x,y);return true;}return super.mouseScrolled(x,y,horizontal,vertical);}
    @Override public boolean keyPressed(KeyEvent event){if(event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE && !selected.isEmpty()){clearSelection();rebuildWidgets();return true;}if(event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_PAGEUP || event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_PAGEDOWN){zoom(event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_PAGEUP?1.15:1/1.15,width/2.0,(height+top)/2.0);return true;}if(!selected.isEmpty() && getFocused()!=search && (event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER)){if(detailStart.active)detailStart.onPress(event);return true;}return super.keyPressed(event);}
    @Override public void onClose(){if(parent==null)super.onClose();else dev.hoi.client.screen.dialog.DialogCoordinator.setContent(parent);}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void removed(){detailPanel.release();detailPanel.closeResources();super.removed();}
}
