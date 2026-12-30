package dev.hoi.client.screen.research;

import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.research.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

public final class ResearchSectionsTest {
    public static void run(ClientGameTestContext game) {
        try {
            var gson=new com.google.gson.Gson();
            var techs=List.of(gson.fromJson(Files.readString(Path.of(System.getenv("HOI_COMMANDER_PREVIEW"),"kor-research-sections.json")),ResearchView.Tech[].class));
            if(techs.get(0).remainingDays(0)!=210||techs.get(2).remainingDays(0)!=263)throw new AssertionError("Research days must use source floor values 210/263");
            var teams=gson.fromJson(Files.readString(Path.of(System.getenv("HOI_COMMANDER_PREVIEW"),"kor-research-design-team-before.json")),ResearchView.class);
            var shared=gson.fromJson(Files.readString(Path.of(System.getenv("HOI_COMMANDER_PREVIEW"),"pak-research-cards.json")),ResearchView.class);
            ResearchView base;
            try(var in=ResearchSectionsTest.class.getResourceAsStream("/tfr-research-view.json")){base=new ResearchPayloads.Response(new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8)).view();}
            var view=new ResearchView(base.session(),base.revision(),base.country(),base.countryName(),base.day(),base.date(),base.speed(),List.of(new ResearchView.Slot(0,"",0)),techs,"",base.hud(),base.benefits(),teams.designTeams(),teams.designTeamText());
            int scale=game.computeOnClient(c->c.options.guiScale().get());
            try {
                for(int[] size:List.of(new int[]{2560,1440},new int[]{1280,720})){
                    game.getInput().resizeWindow(size[0],size[1]);game.runOnClient(c->c.options.guiScale().set(2));
                    slotArtwork(game,teams,size[0]);
                    var requests=new ArrayList<ResearchPayloads.Request>();
                    var screen=game.computeOnClient(c->new ResearchScreen(view,requests::add));game.setScreen(()->screen);
                    int index=0;
                    for(var tech:techs){
                        game.runOnClient(c->{screen.showDetail(tech.id());if(tech.upgrades().isEmpty()&&tech.units().isEmpty())throw new AssertionError("Producer sections absent");});
                        game.getInput().setCursorPos(size[0]-10,size[1]-10);game.waitTicks(3);
                        var shown=javax.imageio.ImageIO.read(game.takeScreenshot("hoi-research-sections-"+index+"-"+size[0]+"-gui2").toFile());
                        if(size[0]==2560)unitCells(game,screen,view,tech,shown);
                        game.runOnClient(c->screen.mouseScrolled(screen.width/2.,screen.height/2.,0,-20));game.waitTicks(3);game.takeScreenshot("hoi-research-sections-bottom-"+index+"-"+size[0]+"-gui2");index++;
                    }
                    game.runOnClient(c->{screen.showDetail(techs.getFirst().id());var button=(net.minecraft.client.gui.components.AbstractWidget)screen.children().stream().filter(w->w instanceof net.minecraft.client.gui.components.AbstractWidget v&&v.getMessage().getString().equals("연구")).findFirst().orElseThrow();screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(button.getX()+button.getWidth()/2.,button.getY()+button.getHeight()/2.,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0)),false);});
                    var team=teams.designTeams().stream().filter(t->t.name().equals("SNT모티브")).findFirst().orElseThrow();
                    var row=game.computeOnClient(c->(net.minecraft.client.gui.components.AbstractWidget)screen.children().stream().filter(w->w instanceof net.minecraft.client.gui.components.AbstractWidget v&&v.getMessage().getString().equals(team.name())).findFirst().orElseThrow());
                    game.getInput().setCursorPos((row.getX()+100)*2,(row.getY()+10)*2);game.waitTicks(4);
                    game.runOnClient(c->{long days=screen.teamDays(techs.getFirst(),0);if(days!=192)throw new AssertionError("Expected floor hover 192: "+days);});
                    game.takeScreenshot("hoi-research-floor-hover-"+size[0]+"-gui2");
                    if(requests.stream().anyMatch(r->r.action()==ResearchPayloads.Action.START||r.action()==ResearchPayloads.Action.CANCEL))throw new AssertionError("Inspecting sections mutated research");
                    referenceShell(game,teams,size[0]);
                    equipmentCards(game,teams,size[0]);
                    navalTerrain(game,teams,size[0]);
                    modifierDigits(game,teams,size[0]);
                    lineEdges(game,teams,size[0]);
                    ResearchCardArtTest.run(game,teams,size[0]);
                    ResearchCardArtTest.genericNames(game,shared,size[0]);
                    unknownCategory(game,teams,size[0]);
                    truckInTheSupportTree(game,teams,size[0]);
                    iconTitleSlot(game,teams,size[0]);
                }
            }finally{game.setScreen(()->null);game.runOnClient(c->c.options.guiScale().set(scale));}
        }catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
    }
    private static void unitCells(ClientGameTestContext game,ResearchScreen screen,ResearchView view,ResearchView.Tech tech,java.awt.image.BufferedImage shown){
        int left=2*(int)field(screen,"panelX"),top=2*(int)field(screen,"panelY"),body=top+2*(int)field(screen,"detailHeader");
        String art=game.computeOnClient(c->dev.hoi.client.ui.UiAssets.technologyPath(view.country(),tech));
        boolean small=game.computeOnClient(c->!art.isEmpty()&&dev.hoi.client.ui.UiAssets.imageSize(art)[0]<=110);
        if(small&&!same(shown,picture(game,art),left+45,top+47,Integer.MAX_VALUE,null))throw new AssertionError("The technology picture keeps its natural size at the original place: "+tech.id());
        if(tech.upgrades().isEmpty()&&tech.units().isEmpty())return;
        boolean unlock=tech.upgrades().isEmpty();
        var unit=unlock?picture(game,"research/detail/gfx_unit_"+tech.units().getFirst().id()+"_icon_medium/frame_0"):picture(game,ResearchScreen.upgradeArt(tech.upgrades().getFirst().scopeId()));
        int x=left+(unlock?113:33),height=2*(int)field(screen,"panelH");
        var rows=java.util.stream.IntStream.range(body,top+height-unit.getHeight()-20).filter(y->same(shown,unit,x,y,Integer.MAX_VALUE,null)).toArray();
        if(rows.length!=1)throw new AssertionError("The unit picture is drawn once in its natural size "+tech.id()+": "+Arrays.toString(rows));
        int cell=rows[0]-(unlock?12:15);
        if(tech.id().endsWith("/tech_engineers2")&&cell!=top+254)throw new AssertionError("The first cell follows the original heading of 30 pixels: "+(cell-top));
        var terrains=unlock?tech.units().getFirst().terrain():tech.upgrades().getFirst().terrain();
        int first=unlock?cell+77+30*((tech.units().getFirst().stats().size()+1)/2)+30*tech.units().getFirst().battalions().size():cell+62+20*tech.upgrades().getFirst().lines().size();
        var frame=picture(game,"production/design/controls/adjuster_frame");
        for(int i=0;i<terrains.size();i++){
            int tx=left+68+82*(i%5),ty=first+70*(i/5);
            if(ty+67>top+height-20)break;
            if(!same(shown,picture(game,"production/design/adjusters/"+terrains.get(i).id()),tx+18,ty+11,30,frame))throw new AssertionError("Terrain "+terrains.get(i).id()+" of "+tech.id()+" keeps its original place");
        }
        var lines=unlock?tech.units().getFirst().stats().subList(0,1):tech.upgrades().getFirst().lines();
        for(int i=0;i<lines.size();i++){
            int from=unlock?left+58:left+103,to=unlock?left+270:left+455,center=unlock?cell+86:cell+61+20*i,ink=-1;
            for(int px=from;px<to+4;px++)for(int py=center-6;py<center+6;py++)if(bright(shown.getRGB(px,py)))ink=px;
            if(Math.abs(ink-(unlock?left+266:left+451))>3)throw new AssertionError("The value ends at the original column in "+tech.id()+": "+(ink-left));
        }
        if(terrains.isEmpty()||first+67>top+height-20)return;
        game.getInput().setCursorPos(left+68+40,first+30);game.waitTicks(2);
        if(!((String)field(screen,"cellTooltip")).startsWith(terrains.getFirst().name()))throw new AssertionError("The terrain cell names its terrain: "+field(screen,"cellTooltip"));
        game.getInput().setCursorPos(left+68+80,first+30);game.waitTicks(2);
        if(!((String)field(screen,"cellTooltip")).isEmpty())throw new AssertionError("No terrain between two cells: "+field(screen,"cellTooltip"));
        game.getInput().setCursorPos(shown.getWidth()-10,shown.getHeight()-10);game.waitTicks(2);
    }
    private static void equipmentCards(ClientGameTestContext game,ResearchView view,int width)throws java.io.IOException{
        for(var id:List.of("basic_light_tank_chassis","improved_small_airframe","airdrop_mines_bba","advanced_ship_hull_light")){
            var tech=view.technology("hoi:tfr/technology/"+id);
            var screen=game.computeOnClient(c->new ResearchScreen(view,request->{}));game.setScreen(()->screen);
            game.runOnClient(c->screen.showDetail(tech.id()));game.getInput().setCursorPos(width-10,20);game.waitTicks(3);
            var shown=javax.imageio.ImageIO.read(game.takeScreenshot("hoi-research-cards-"+id+"-"+width+"-gui2").toFile());
            var cards=game.computeOnClient(c->ResearchDetails.cards(tech,view.country()));
            if(cards.isEmpty())throw new AssertionError("The detail window has equipment cards: "+id);
            int left=2*(int)field(screen,"panelX"),body=2*((int)field(screen,"panelY")+(int)field(screen,"detailHeader")+2),bottom=2*((int)field(screen,"panelY")+(int)field(screen,"panelH")-10);
            int top=body,module=0;
            for(int i=0;i<cards.size();i++){
                var card=cards.get(i);var art=picture(game,card.texture());
                int x=left+(int)Math.floor(273.5-art.getWidth()/2.),y=top+(int)Math.floor(34.5-art.getHeight()/2.);
                if(card.carrier())art.createGraphics().drawImage(picture(game,"commander/commands/airwing_carrier_icon/frame_0"),left+190-x,top-y,null);
                if(y+art.getHeight()<=bottom&&card.missions().size()<4&&!same(shown,art,x,y,Integer.MAX_VALUE,null))throw new AssertionError("The picture of "+card.id()+" keeps its natural size in the centre of its card");
                for(int row=0;row<card.stats().size();row++){
                    int cell=left+58+224*(row%2),center=top+110+30*(row/2),ink=-1;
                    if(center+8>bottom)break;
                    for(int px=cell+100;px<cell+216;px++)for(int py=center-6;py<center+6;py++)if(bright(shown.getRGB(px,py)))ink=px;
                    if(Math.abs(ink-(cell+208))>3)throw new AssertionError("The value of "+card.stats().get(row)+" ends at the original column: "+(ink-cell));
                }
                if(!card.kind().equals("장비")&&module==0&&y+art.getHeight()<=bottom){
                    module=1;hover(game,screen,left+273,top+34,"§H"+card.name()+"§!\n"+card.note()+dev.hoi.protocol.ProtocolTooltip.DELAYED+"\n\n"+card.description());
                    game.waitTicks(28);game.takeScreenshot("hoi-research-cards-"+id+"-module-tooltip-"+width+"-gui2");
                    if(!card.missions().isEmpty()){hover(game,screen,left+60,top+70,"§e");if(((String)field(screen,"cellTooltip")).contains("\n\n"))throw new AssertionError("The mission picture shows its name and values without a description: "+field(screen,"cellTooltip"));game.takeScreenshot("hoi-research-cards-"+id+"-mission-tooltip-"+width+"-gui2");}
                }
                boolean last=i+1==cards.size()||!cards.get(i+1).kind().equals(card.kind());
                top+=135+15*card.stats().size()+(last?50:0);
            }
            var first=cards.getFirst();
            if(!first.kind().equals("장비"))continue;
            hover(game,screen,left+273,body+34,"§H"+first.name()+"§!");
            if(!first.resources().isEmpty())hover(game,screen,left+60,body+16,ResearchDetails.resourceTooltip());
            hover(game,screen,left+100,body+110,first.stats().getFirst().get(2));
            hover(game,screen,left+274,body+110,"");
        }
    }
    private static void hover(ClientGameTestContext game,ResearchScreen screen,int x,int y,String expected){
        game.getInput().setCursorPos(x,y);game.waitTicks(2);var shown=(String)field(screen,"cellTooltip");
        if(expected.isEmpty()?!shown.isEmpty():!shown.startsWith(expected))throw new AssertionError("Expected the tooltip "+expected+" but saw "+shown);
    }
    private static boolean bright(int rgb){return Math.max(rgb>>16&255,Math.max(rgb>>8&255,rgb&255))>130;}
    private static boolean same(java.awt.image.BufferedImage shown,java.awt.image.BufferedImage art,int x,int y,int rows,java.awt.image.BufferedImage cover){
        for(int py=0;py<Math.min(rows,art.getHeight());py++)for(int px=0;px<art.getWidth();px++){
            int wanted=art.getRGB(px,py);
            if(wanted>>>24!=255||cover!=null&&(px+11>=cover.getWidth()||cover.getRGB(px+11,py+6)>>>24!=0))continue;
            int seen=shown.getRGB(x+px,y+py);
            for(int shift=0;shift<24;shift+=8)if(Math.abs((wanted>>shift&255)-(seen>>shift&255))>3)return false;
        }
        return true;
    }
    private static java.awt.image.BufferedImage picture(ClientGameTestContext game,String path){
        return game.computeOnClient(c->{
            try(var in=c.getResourceManager().getResource(net.minecraft.resources.Identifier.parse("hoi:textures/gui/"+path+".png")).orElseThrow(()->new AssertionError("Missing picture "+path)).open()){return javax.imageio.ImageIO.read(in);}
            catch(java.io.IOException error){throw new java.io.UncheckedIOException(error);}
        });
    }
    private static void unknownCategory(ClientGameTestContext game,ResearchView view,int width){
        game.runOnClient(c->{
            for(var scope:List.of("category_special_forces","category_helicopter"))if(!ResearchScreen.upgradeArt(scope).equals("research/detail/gfx_unit_category_unknown/frame_0"))throw new AssertionError("A source category without its own sprite must use GFX_unit_category_unknown: "+scope);
            if(!ResearchScreen.upgradeArt("category_all_infantry").equals("research/detail/gfx_unit_category_all_infantry/frame_0")||!ResearchScreen.upgradeArt("engineer").equals("research/detail/gfx_unit_engineer_icon_medium/frame_0"))throw new AssertionError("Categories and units with source sprites must keep them");
        });
        for(var id:List.of("hoi:tfr/technology/tech_special_forces","hoi:tfr/technology/tech_improved_gps")){
            var scope=id.endsWith("gps")?"category_helicopter":"category_special_forces";
            if(view.technology(id).upgrades().stream().noneMatch(u->u.scopeId().equals(scope)))throw new AssertionError("Authoritative "+id+" must upgrade "+scope);
            var screen=game.computeOnClient(c->new ResearchScreen(view,request->{}));game.setScreen(()->screen);
            game.runOnClient(c->screen.showDetail(id));game.getInput().setCursorPos(width-10,10);game.waitTicks(3);
            game.takeScreenshot("hoi-research-unknown-"+scope+"-"+width+"-gui2");
        }
    }
    private static void truckInTheSupportTree(ClientGameTestContext game,ResearchView view,int width){
        String truck="hoi:tfr/technology/motorised_infantry";
        var screen=game.computeOnClient(c->new ResearchScreen(view,request->{}));game.setScreen(()->screen);
        game.runOnClient(c->{screen.showDetail("hoi:tfr/technology/tech_support");screen.keyPressed(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE,0,0));});game.waitTicks(2);
        game.runOnClient(c->{
            var card=((ResearchLayout)field(screen,"layout")).nodes().stream().filter(n->n.tech().id().equals(truck)).findFirst().orElseThrow();
            double x=card.x()+card.width()/2.-(double)field(screen,"scrollX"),y=(int)field(screen,"treeTop")+card.y()+card.height()/2.-(double)field(screen,"scrollY");
            var event=new net.minecraft.client.input.MouseButtonEvent(x,y,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0));
            screen.mouseClicked(event,false);screen.mouseReleased(event);
        });
        game.waitTicks(2);
        if(!field(screen,"category").equals("SUPPORT")||!truck.equals(field(screen,"detail")))throw new AssertionError("The truck card opens without leaving the support tree: "+field(screen,"category")+" "+field(screen,"detail"));
        game.getInput().setCursorPos(width-10,10);game.waitTicks(2);
        game.takeScreenshot("hoi-research-support-truck-"+width+"-gui2");
    }
    private static void iconTitleSlot(ClientGameTestContext game,ResearchView view,int width){
        String id="hoi:tfr/technology/tech_special_forces";
        var slots=new ArrayList<>(view.slots());slots.set(0,new ResearchView.Slot(0,id,0));
        var assigned=new ResearchView(view.session(),view.revision(),view.country(),view.countryName(),view.day(),view.date(),view.speed(),List.copyOf(slots),view.technologies(),view.message(),view.hud(),view.benefits(),view.designTeams(),view.designTeamText());
        var screen=game.computeOnClient(c->new ResearchScreen(assigned,request->{}));game.setScreen(()->screen);
        game.getInput().setCursorPos(width-10,10);game.waitTicks(3);
        game.runOnClient(c->{var name=dev.hoi.client.ui.tooltip.TooltipKeywordIcons.plain(assigned.technology(id).name());if(name.contains("£")||screen.children().stream().noneMatch(w->w instanceof ResearchSlotButton b&&b.getMessage().getString().equals(name)))throw new AssertionError("The slot must name the source technology without its icon token: "+name);});
        game.takeScreenshot("hoi-research-slot-icon-title-"+width+"-gui2");
    }
    private static Object field(ResearchScreen screen,String name){try{var field=ResearchScreen.class.getDeclaredField(name);field.setAccessible(true);return field.get(screen);}catch(ReflectiveOperationException error){throw new AssertionError(error);}}
    private static void scroll(ResearchScreen screen,double x,double y){try{for(var name:List.of("scrollX","scrollY")){var field=ResearchScreen.class.getDeclaredField(name);field.setAccessible(true);field.setDouble(screen,name.equals("scrollX")?x:y);}}catch(ReflectiveOperationException error){throw new AssertionError(error);}}
    private static void lineEdges(ClientGameTestContext game,ResearchView view,int width)throws java.io.IOException{
        var screen=game.computeOnClient(c->new ResearchScreen(view,request->{}));game.setScreen(()->screen);game.waitTicks(3);
        game.runOnClient(c->{screen.showDetail(view.technologies().getFirst().id());screen.keyPressed(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE,0,0));});game.waitTicks(2);
        String[] labels={"보병","지상 & 항공 지원","기갑","포","해군","해군 지원 장비","공군","공학","산업"};
        int checked=0;
        for(int tab=0;tab<labels.length;tab++){
            String label=labels[tab];
            game.runOnClient(c->{var button=screen.children().stream().filter(w->w instanceof ResearchTabButton b&&b.getMessage().getString().equals(label)).map(ResearchTabButton.class::cast).findFirst().orElseThrow();var event=new net.minecraft.client.input.MouseButtonEvent(button.getX()+button.getWidth()/2.,button.getY()+button.getHeight()/2.,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0));screen.mouseClicked(event,false);screen.mouseReleased(event);});
            game.waitTicks(2);
            var pages=game.computeOnClient(c->{
                var layout=(ResearchLayout)field(screen,"layout");int top=(int)field(screen,"treeTop"),bottom=(int)field(screen,"treeBottom");
                double maxX=ResearchLayout.clampScroll(Double.MAX_VALUE,layout.width(),screen.width),maxY=ResearchLayout.clampScroll(Double.MAX_VALUE,layout.height(),bottom-top),stepX=screen.width*.75,stepY=(bottom-top)*.75;
                var result=new ArrayList<double[]>();for(double y=0;;y=Math.min(maxY,y+stepY)){for(double x=0;;x=Math.min(maxX,x+stepX)){result.add(new double[]{x,y});if(x>=maxX)break;}if(y>=maxY)break;}
                return result;
            });
            for(int index=0;index<pages.size();index++){
                double[] page=pages.get(index);
                game.runOnClient(c->scroll(screen,page[0],page[1]));
                game.getInput().setCursorPos(width-10,10);game.waitTicks(2);
                var image=javax.imageio.ImageIO.read(game.takeScreenshot("hoi-research-line-edges-"+tab+"-"+index+"-"+width+"-gui2").toFile());
                String where=label+" "+index;
                checked+=game.computeOnClient(c->edges(screen,image,where));
            }
        }
        if(checked<200)throw new AssertionError("Research line edge check sampled too few line positions: "+checked);
        game.setScreen(()->null);
    }
    private static int edges(ResearchScreen screen,java.awt.image.BufferedImage image,String where){
        int gui=(int)Math.round(net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale()),thick=ResearchTreeLines.drawnThickness,size=thick*gui;
        if(size<8)return 0;
        var layout=(ResearchLayout)field(screen,"layout");int top=(int)field(screen,"treeTop"),bottom=(int)field(screen,"treeBottom");double sx=(double)field(screen,"scrollX"),sy=(double)field(screen,"scrollY");
        var font=net.minecraft.client.Minecraft.getInstance().font;var covers=new ArrayList<java.awt.Rectangle>();
        for(var n:layout.nodes())covers.add(new java.awt.Rectangle((int)(n.x()-sx)-thick,(int)(top+n.y()-sy)-thick,n.width()+2*thick,n.height()+2*thick));
        @SuppressWarnings("unchecked") var labels=(List<ResearchTreeLabels.ResearchLabel>)field(screen,"referenceLabels");
        for(var l:labels)covers.add(new java.awt.Rectangle((int)(l.x()-sx)-thick,(int)(top+l.y()-sy)-thick,Math.max(l.width(),font.width(l.text()))+2*thick,Math.max(l.height(),font.lineHeight)+2*thick));
        if(ResearchSourceLayout.applies(layout)){
            int reach=(int)Math.round(24*ResearchSourceLayout.scale(layout));
            for(var choice:ResearchSourceLayout.choices(layout))covers.add(new java.awt.Rectangle((int)(choice.x()-sx)-reach,(int)(top+choice.y()-sy)-reach,2*reach,2*reach));
            for(var group:ResearchSourceLayout.groups(layout))if(!group.caption().isEmpty())covers.add(new java.awt.Rectangle((int)(group.x()+group.width()-sx),(int)(top+group.y()+group.height()/2-sy)-30,100,60));
        }
        var segments=ResearchTreeLines.drawn.stream().flatMap(p->p.segments().stream()).toList();int checked=0;
        for(var s:segments){
            boolean horizontal=s.y1()==s.y2();if(!horizontal&&s.x1()!=s.x2())continue;
            int low=horizontal?Math.min(s.x1(),s.x2()):Math.min(s.y1(),s.y2()),high=horizontal?Math.max(s.x1(),s.x2()):Math.max(s.y1(),s.y2()),across=(horizontal?s.y1():s.x1())-thick/2;
            for(double f:new double[]{.2,.4,.6,.8}){
                int along=(int)Math.round(low+(high-low)*f),x=horizontal?along:s.x1(),y=horizontal?s.y1():along;
                if(along-low<2*thick||high-along<2*thick||y<top+2*thick||y>bottom-2*thick||x<2*thick||x>screen.width-2*thick||covers.stream().anyMatch(r->r.contains(x,y)))continue;
                if(segments.stream().anyMatch(o->o!=s&&!(horizontal?o.y1()==o.y2()&&o.y1()==s.y1():o.x1()==o.x2()&&o.x1()==s.x1())&&x>=Math.min(o.x1(),o.x2())-2*thick&&x<=Math.max(o.x1(),o.x2())+2*thick&&y>=Math.min(o.y1(),o.y2())-2*thick&&y<=Math.max(o.y1(),o.y2())+2*thick))continue;
                int[] texel=ResearchTreeLines.texels(size),rows={-1,-1,-1,-1},lum=new int[4];
                for(int r=0;r<size;r++){if(texel[r]<=1)rows[0]=r;if((texel[r]==2||texel[r]==3)&&rows[1]<0)rows[1]=r;if(texel[r]==12||texel[r]==13)rows[2]=r;if(texel[r]>=14&&rows[3]<0)rows[3]=r;}
                for(int i=0;i<4;i++){int rgb=horizontal?image.getRGB(along*gui,across*gui+rows[i]):image.getRGB(across*gui+rows[i],along*gui);lum[i]=((rgb>>16&255)+(rgb>>8&255)+(rgb&255))/3;}
                boolean border=lum[1]>50&&lum[2]>50,shadow=!horizontal||lum[0]<lum[1]-15&&lum[3]<lum[2]-15;
                if(!border||!shadow)throw new AssertionError("Research line edge lost in "+where+" at "+x+","+y+(horizontal?" horizontal":" vertical")+" thickness "+size+": "+Arrays.toString(lum));
                checked++;
            }
        }
        return checked;
    }
    private static void slotArtwork(ClientGameTestContext game,ResearchView view,int width) {
        var ids=List.of("hoi:tfr/technology/mechanised_infantry3","hoi:tfr/technology/motorised_infantry2","hoi:tfr/technology/artillery1");
        var slots=java.util.stream.IntStream.range(0,ids.size()).mapToObj(i->new ResearchView.Slot(i,ids.get(i),0)).toList();
        var projected=new ResearchView(view.session(),view.revision(),view.country(),view.countryName(),view.day(),view.date(),view.speed(),slots,view.technologies(),view.message(),view.hud(),view.benefits(),view.designTeams(),view.designTeamText());
        var requests=new ArrayList<ResearchPayloads.Request>();
        game.setScreen(()->new ResearchScreen(projected,requests::add));
        game.getInput().setCursorPos(width-2,80);game.waitTicks(3);
        game.takeScreenshot("hoi-research-native-slot-art-projection-"+width+"-gui2");
        var teamIds=List.of("KOR_kia_manufacturer","KOR_kia_manufacturer","KOR_lig_defense_aerospace_organization");
        var assigned=java.util.stream.IntStream.range(0,ids.size()).mapToObj(i->{
            String team=view.designTeams().stream().filter(t->t.id().equals(teamIds.get(i))&&t.technologies().contains(ids.get(i))).map(ResearchView.DesignTeam::id).findFirst().orElseThrow(()->new AssertionError("Source input must allow "+teamIds.get(i)+" for "+ids.get(i)));
            return new ResearchView.Slot(i,ids.get(i),0,team);
        }).toList();
        if(!assigned.getFirst().designTeam().equals("KOR_kia_manufacturer")||!assigned.get(1).designTeam().equals("KOR_kia_manufacturer")||!assigned.get(2).designTeam().equals("KOR_lig_defense_aerospace_organization"))throw new AssertionError("Display projection requires the issued KIA/KIA/LIG choices");
        game.runOnClient(c->{
            var tech=view.technology(ids.getFirst());
            if(!dev.hoi.client.ui.UiAssets.technologyPath(view.country(),tech).equals("technology/country/kor/tfr/technology/mechanised_infantry3"))throw new AssertionError("K-21 must use its national research artwork");
            if(!dev.hoi.client.ui.UiAssets.technologyPath("USA",tech).equals("technology/tfr/technology/mechanised_infantry3"))throw new AssertionError("Korean artwork cannot replace another country's common artwork");
        });
        var withTeams=new ResearchView(view.session(),view.revision(),view.country(),view.countryName(),view.day(),view.date(),view.speed(),assigned,view.technologies(),view.message(),view.hud(),view.benefits(),view.designTeams(),view.designTeamText());
        game.setScreen(()->new ResearchScreen(withTeams,requests::add));game.getInput().setCursorPos(width-2,80);game.waitTicks(3);
        game.takeScreenshot("hoi-research-native-slot-art-teams-projection-"+width+"-gui2");
        if(requests.stream().anyMatch(r->r.action()==ResearchPayloads.Action.START||r.action()==ResearchPayloads.Action.CANCEL))throw new AssertionError("Source artwork inspection cannot issue a research mutation");
    }
    private static void navalTerrain(ClientGameTestContext game,ResearchView view,int width) {
        var source=dev.hoi.client.screen.industry.IndustryScreenChecks.tankFixture("branch-ready-ship_hull_light_1-fixture.json").tankDesigner();
        var terrains=game.computeOnClient(c->source.adjustments().stream().map(a->new ResearchView.TerrainValue(a.id(),dev.hoi.client.ui.industry.IndustryEquipmentDesigns.adjusterName(a.id()),a.movement(),a.attack(),a.defense())).toList());
        if(terrains.size()!=3||terrains.stream().anyMatch(t->!t.id().startsWith("water_")))throw new AssertionError("Naval icon projection requires three authoritative sea adjustments");
        var gson=new com.google.gson.Gson();
        var json=gson.toJsonTree(view.technology("hoi:tfr/technology/basic_light_shell")).getAsJsonObject();
        json.add("upgrades",gson.toJsonTree(List.of(new ResearchView.Upgrade("",List.of(),terrains,""))));
        var tech=gson.fromJson(json,ResearchView.Tech.class);
        var projected=new ResearchView(view.session(),view.revision(),view.country(),view.countryName(),view.day(),view.date(),view.speed(),List.of(new ResearchView.Slot(0,"",0)),List.of(tech),view.message(),view.hud(),view.benefits(),view.designTeams(),view.designTeamText());
        var requests=new ArrayList<ResearchPayloads.Request>();
        var screen=game.computeOnClient(c->new ResearchScreen(projected,requests::add));
        game.setScreen(()->screen);game.runOnClient(c->screen.showDetail(tech.id()));
        game.getInput().setCursorPos(width-10,10);game.waitTicks(3);
        game.takeScreenshot("hoi-research-naval-icons-projection-"+width+"-gui2");
        if(!requests.isEmpty())throw new AssertionError("Inspecting naval icons must not mutate research");
    }
    private static void referenceShell(ClientGameTestContext game,ResearchView view,int width)throws java.io.IOException{
        var tech=view.technology("hoi:tfr/technology/basic_light_shell");
        var team=view.designTeams().stream().filter(t->t.id().equals("KOR_hj_shipbuilding_organization")).findFirst().orElseThrow();
        int index=team.technologies().indexOf(tech.id());
        if(tech.status()!=ResearchView.Status.AVAILABLE||index<0||team.funds().get(index)!=250||team.dailyCost()!=.05||tech.upgrades().isEmpty())throw new AssertionError("Original shell/HJ reference requires the authoritative technology and its 250-fund offer");
        var groups=ResearchScreen.upgradeGroups(tech.upgrades());
        if(groups.size()!=1||groups.getFirst().size()!=6||groups.getFirst().getFirst().lines().size()!=2)throw new AssertionError("Original shell must show six ship icons above two shared effect lines");
        var first=tech.upgrades().getFirst();
        var category=new ResearchView.Upgrade(first.scope(),first.lines(),first.terrain(),"category_all_infantry");
        var distinct=new ResearchView.Upgrade(first.scope(),List.of(new ResearchView.StatLine("different","+1.0%")),first.terrain(),first.scopeId());
        if(ResearchScreen.upgradeGroups(List.of(first,category,first,distinct,first)).size()!=5)throw new AssertionError("Category, unequal and nonadjacent research effects must remain separate");
        var requests=new ArrayList<ResearchPayloads.Request>();
        var screen=game.computeOnClient(c->new ResearchScreen(view,requests::add));game.setScreen(()->screen);
        game.runOnClient(c->screen.showDetail(tech.id()));game.getInput().setCursorPos(width-10,10);game.waitTicks(3);
        game.takeScreenshot("hoi-research-reference-shell-detail-"+width+"-gui2");
        game.runOnClient(c->{
            String expected=view.designTeamText().get("available_title")+"\n"+String.join("\n",view.designTeams().stream().filter(t->t.technologies().contains(tech.id())).map(t->view.designTeamText().get("available_item").replace("$NAME$",t.name())).toList());
            if(!screen.availableTeamsTooltip(tech.id()).equals(expected)||!screen.availableTeamsTooltip("hoi:unknown").isEmpty())throw new AssertionError("Flask tooltip must preserve only the matching source organization list");
            var close=screen.children().stream().filter(w->w instanceof net.minecraft.client.gui.components.AbstractWidget b&&b.visible&&b.active&&b.getMessage().getString().equals("×")&&screen.overDetailWindows(b.getX()+b.getWidth()/2.,b.getY()+b.getHeight()/2.)).map(net.minecraft.client.gui.components.AbstractWidget.class::cast).findFirst().orElseThrow();
            if(screen.children().stream().noneMatch(w->w instanceof net.minecraft.client.gui.components.AbstractWidget b&&b.visible&&b.active&&b.getMessage().getString().equals("×")&&!screen.overDetailWindows(b.getX()+b.getWidth()/2.,b.getY()+b.getHeight()/2.)))throw new AssertionError("The research screen close button must stay drawn and clickable while the detail is open");
            screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(close.getX()+2,close.getY()+2,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0)),false);
        });
        var icon=game.computeOnClient(c->{
            try{
                var layoutField=ResearchScreen.class.getDeclaredField("layout");layoutField.setAccessible(true);
                var layout=(ResearchLayout)layoutField.get(screen);var node=layout.nodes().stream().filter(n->n.tech().id().equals(tech.id())).findFirst().orElseThrow();
                var sx=ResearchScreen.class.getDeclaredField("scrollX");sx.setAccessible(true);var sy=ResearchScreen.class.getDeclaredField("scrollY");sy.setAccessible(true);var top=ResearchScreen.class.getDeclaredField("treeTop");top.setAccessible(true);
                return new int[]{(int)(node.x()-sx.getDouble(screen)),(int)(top.getInt(screen)+node.y()+node.height()-Math.round(10*node.scale())-sy.getDouble(screen)),Math.max(1,(int)Math.round(10*node.scale()))};
            }catch(ReflectiveOperationException e){throw new AssertionError(e);}
        });
        game.getInput().setCursorPos(width-10,10);game.waitTicks(3);
        var tree=javax.imageio.ImageIO.read(game.takeScreenshot("hoi-research-reference-shell-tree-"+width+"-gui2").toFile());
        game.runOnClient(c->{
            if(screen.children().stream().anyMatch(w->w instanceof net.minecraft.client.gui.components.AbstractWidget b&&b.visible&&List.of("잠김","연구 가능","진행 중","완료").contains(b.getMessage().getString())))throw new AssertionError("Research tree must not add status legend controls");
            try{var bottom=ResearchScreen.class.getDeclaredField("treeBottom");bottom.setAccessible(true);if(bottom.getInt(screen)!=screen.height-6)throw new AssertionError("Research tree must use the fullscreen frame interior");}
            catch(ReflectiveOperationException error){throw new AssertionError(error);}
        });
        int purple=0;for(int y=icon[1]*2;y<(icon[1]+icon[2])*2;y++)for(int x=icon[0]*2;x<(icon[0]+icon[2])*2;x++){int rgb=tree.getRGB(x,y),r=rgb>>16&255,g=rgb>>8&255,b=rgb&255;if(b>g+20&&r>g+10)purple++;}
        if(purple<3)throw new AssertionError("Matching organization flask is missing from rendered technology");
        game.getInput().setCursorPos((icon[0]+icon[2]/2)*2,(icon[1]+icon[2]/2)*2);game.waitTicks(3);
        game.takeScreenshot("hoi-research-reference-shell-flask-tooltip-"+width+"-gui2");
        game.runOnClient(c->{
            var event=new net.minecraft.client.input.MouseButtonEvent(icon[0]+icon[2]/2.,icon[1]+icon[2]/2.,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0));screen.mouseClicked(event,false);screen.mouseReleased(event);
            if(!requests.isEmpty())throw new AssertionError("Flask click must open the technology without assigning or starting research");
        });
        game.runOnClient(c->{
            var button=screen.children().stream().filter(w->w instanceof net.minecraft.client.gui.components.AbstractWidget b&&b.getMessage().getString().equals("연구")).map(net.minecraft.client.gui.components.AbstractWidget.class::cast).findFirst().orElseThrow();
            var event=new net.minecraft.client.input.MouseButtonEvent(button.getX()+button.getWidth()/2d,button.getY()+button.getHeight()/2d,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0));screen.mouseClicked(event,false);screen.mouseReleased(event);
        });
        game.waitTicks(3);var teams=javax.imageio.ImageIO.read(game.takeScreenshot("hoi-research-reference-shell-teams-"+width+"-gui2").toFile());
        game.runOnClient(c->{
            var row=screen.children().stream().filter(w->w instanceof net.minecraft.client.gui.components.AbstractWidget b&&b.visible&&b.getMessage().getString().equals(team.name())).map(net.minecraft.client.gui.components.AbstractWidget.class::cast).findFirst().orElseThrow();
            var details=screen.children().stream().filter(w->w instanceof net.minecraft.client.gui.components.AbstractWidget b&&b.visible&&b.active&&b.getMessage().getString().equals("세부 사항")).map(net.minecraft.client.gui.components.AbstractWidget.class::cast).findFirst().orElseThrow();
            var empty=screen.children().stream().filter(w->w instanceof net.minecraft.client.gui.components.AbstractWidget b&&b.visible&&b.active&&b.getMessage().getString().equals(Tooltips.officerText(view.designTeamText().get("empty")).getString())).map(net.minecraft.client.gui.components.AbstractWidget.class::cast).findFirst().orElseThrow();
            var size=sortButton(screen,"규모");var name=sortButton(screen,"이름");var cost=sortButton(screen,"비용");
            if(row.getWidth()!=260||row.getHeight()!=50||empty.getWidth()!=260||empty.getHeight()!=50||row.getX()!=empty.getX()||row.getY()!=empty.getY()+50)throw new AssertionError("Organization entries must use the original 520x100 entry and 100 px pitch");
            if(details.getX()!=row.getX()+200||details.getY()!=row.getY()+25||details.getWidth()!=46||details.getHeight()!=16)throw new AssertionError("Details button must use the original x400/y50 90x31 slot");
            if(c.font.width(details.getMessage())>details.getWidth()-6)throw new AssertionError("Details label must fit its button without clipping");
            if(size.getX()-8+275>screen.width-27)throw new AssertionError("Organization list must not cover the research close button");
            if(size.getX()!=empty.getX()||name.getX()!=size.getX()+15||cost.getX()!=name.getX()+42||size.getY()!=name.getY()||cost.getY()!=name.getY()||empty.getY()-size.getY()!=24)throw new AssertionError("Size, name and cost sort buttons must keep the original sorting_options row");
        });
        int titleWhite=0,titleYellow=0;
        var close=game.computeOnClient(c->screen.children().stream().filter(w->w instanceof dev.hoi.client.ui.UiMenuButton b&&b.visible&&b.active&&b.getMessage().getString().equals("×")&&b.getWidth()==16).map(net.minecraft.client.gui.components.AbstractWidget.class::cast).findFirst().orElseThrow());
        for(int y=(close.getY()+3)*2;y<(close.getY()+15)*2;y++)for(int x=(close.getX()-200)*2;x<(close.getX()-60)*2;x++){int rgb=teams.getRGB(x,y),r=rgb>>16&255,g=rgb>>8&255,b=rgb&255;if(r>200&&g>200&&b>200)titleWhite++;if(r>200&&g>150&&b<90)titleYellow++;}
        if(titleWhite<20||titleYellow>0)throw new AssertionError("The list title must use the white INDUSTRIAL_ORG_LIST_WINDOW_TITLE text: "+titleWhite+"/"+titleYellow);
        int step=0;java.awt.image.BufferedImage previous=teams;
        for(String label:List.of("이름","이름","비용","규모","규모")){
            var sort=game.computeOnClient(c->sortButton(screen,label));
            game.runOnClient(c->{var event=new net.minecraft.client.input.MouseButtonEvent(sort.getX()+sort.getWidth()/2d,sort.getY()+sort.getHeight()/2d,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0));screen.mouseClicked(event,false);screen.mouseReleased(event);});
            game.getInput().setCursorPos(width-10,10);game.waitTicks(3);
            var shot=javax.imageio.ImageIO.read(game.takeScreenshot("hoi-research-reference-shell-teams-sort-"+(++step)+"-"+width+"-gui2").toFile());
            var name=game.computeOnClient(c->sortButton(screen,"이름"));var cost=game.computeOnClient(c->sortButton(screen,"비용"));var size=game.computeOnClient(c->sortButton(screen,"규모"));
            if(label.equals("규모")){
                if(arrowPixels(shot,name)>0||arrowPixels(shot,cost)>0||changedPixels(previous,shot,size)<5)throw new AssertionError("Original size sort frames must mark the size sort: "+step);
            }else{
                var active=label.equals("이름")?name:cost;var idle=label.equals("이름")?cost:name;
                if(arrowPixels(shot,active)<5||arrowPixels(shot,idle)>0)throw new AssertionError("Original sort button frames must mark only the active sort: "+label+" "+step);
            }
            previous=shot;
        }
        if(!requests.isEmpty())throw new AssertionError("Sorting organizations must not send research requests");
        var row=game.computeOnClient(c->screen.children().stream().filter(w->w instanceof net.minecraft.client.gui.components.AbstractWidget b&&b.getMessage().getString().equals(team.name())).map(net.minecraft.client.gui.components.AbstractWidget.class::cast).findFirst().orElseThrow());
        game.getInput().setCursorPos((row.getX()+row.getWidth()/2)*2,(row.getY()+row.getHeight()/2)*2);game.waitTicks(4);
        game.runOnClient(c->{if(screen.teamDays(tech,0)!=Math.max(1,(long)Math.floor((tech.baseDays()-tech.progress())/team.rates().get(index))))throw new AssertionError("Shell hover must use the matching HJ research rate");});
        game.takeScreenshot("hoi-research-reference-shell-hj-tooltip-"+width+"-gui2");
        if(!requests.isEmpty())throw new AssertionError("Inspecting the original shell and HJ offer must not start research");
    }
    private static dev.hoi.client.ui.UiMenuButton sortButton(ResearchScreen screen,String label){return screen.children().stream().filter(w->w instanceof dev.hoi.client.ui.UiMenuButton b&&b.visible&&b.active&&b.getMessage().getString().equals(label)).map(dev.hoi.client.ui.UiMenuButton.class::cast).findFirst().orElseThrow();}
    private static int changedPixels(java.awt.image.BufferedImage before,java.awt.image.BufferedImage after,net.minecraft.client.gui.components.AbstractWidget button){
        int count=0;for(int y=button.getY()*2;y<(button.getY()+button.getHeight())*2;y++)for(int x=button.getX()*2;x<(button.getX()+button.getWidth())*2;x++){int a=before.getRGB(x,y),b=after.getRGB(x,y);if(Math.max(Math.abs((a>>16&255)-(b>>16&255)),Math.max(Math.abs((a>>8&255)-(b>>8&255)),Math.abs((a&255)-(b&255))))>40)count++;}
        return count;
    }
    private static int arrowPixels(java.awt.image.BufferedImage image,net.minecraft.client.gui.components.AbstractWidget button){
        int count=0;for(int y=button.getY()*2;y<(button.getY()+button.getHeight())*2;y++)for(int x=button.getX()*2;x<(button.getX()+button.getWidth())*2;x++){int rgb=image.getRGB(x,y),r=rgb>>16&255,g=rgb>>8&255,b=rgb&255;if(r>140&&g>90&&b<110&&r-b>60)count++;}
        return count;
    }
    private static void modifierDigits(ClientGameTestContext game,ResearchView view,int width) {
        var tech=view.technologies().stream().filter(t->t.modifiers().stream().anyMatch(m->m.tooltip().replaceAll("§(?:#[0-9a-fA-F]{6}|.)","").endsWith("+6.50%"))).findFirst().orElseThrow(()->new AssertionError("The server research view keeps a two-digit modifier"));
        ResearchInteractionTest.hover(game,view,tech.id(),width,"modifier-digits");
        var rows=game.computeOnClient(c->((ResearchScreen)c.gui.screen()).hoverLines(tech).stream().map(row->{var text=new StringBuilder();row.accept((index,style,code)->{text.appendCodePoint(code);return true;});return text.toString();}).toList());
        if(rows.stream().noneMatch(row->row.endsWith("+6.50%")))throw new AssertionError("Tree tooltips keep the server modifier digits: "+rows);
    }
}
