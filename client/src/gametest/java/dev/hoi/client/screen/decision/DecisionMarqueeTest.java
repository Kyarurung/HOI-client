package dev.hoi.client.screen.decision;

import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.decision.DecisionPayloads;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.AbstractWidget;

public final class DecisionMarqueeTest {
    private DecisionMarqueeTest() {}
    public static void run(ClientGameTestContext game,CountryHud hud) {
        var names=List.of("§H협치:§! £GFX_KOR_DemocraticParty_texticon §P더불어민주당§!에게 거국적 협력을 요구","§H협치:§! £GFX_KOR_PPP_texticon §A국민의힘§!에게 거국적 협력을 요구");
        var rows=new ArrayList<DecisionPayloads.Row>();
        for(int index=0;index<2;index++)rows.add(new DecisionPayloads.Row("cost"+index+(index==1?"@c:POL":""),"category","비상시국","",names.get(index),"",index==0?"democracy":"GFX_decision_icon_KOR_coronavirus_death",25.0,0,"",index==0,"£command_power §W25§!","","READY",null,index==1?new DecisionPayloads.Target("country","POL","폴란드",""):null,List.of(),index==1,""));
        var view=new DecisionPayloads.View("KOR",UUID.randomUUID().toString(),1,"",0,2,hud,rows,List.of(new DecisionPayloads.Category("category","비상시국","","","","",false)),1);
        try {
            for(int width:new int[]{2560,1920,1280}) {
                game.getInput().resizeWindow(width,width*9/16);game.runOnClient(c->c.options.guiScale().set(2));
                var screen=game.computeOnClient(c->new DecisionScreen(view,r->{}));game.setScreen(()->screen);
                game.getInput().setCursorPos(width-4,width*9/16-4);game.waitTicks(3);
                int[] bounds=game.computeOnClient(c->{
                    try{var pane=DecisionScreen.class.getDeclaredField("pane");pane.setAccessible(true);if(pane.getInt(screen)!=275)throw new AssertionError("Decision width must match the original 550 pixels at GUI2");}
                    catch(ReflectiveOperationException error){throw new AssertionError(error);}
                    var text=new DecisionText();
                    if(text.component(names.getFirst()).getString().contains("£"))throw new AssertionError("Marquee text icons must use the keyword font");
                    try {
                        var asset=DecisionScreen.class.getDeclaredMethod("asset",String.class,String.class);asset.setAccessible(true);
                        if(dev.hoi.client.ui.UiAssets.imageHeight((String)asset.invoke(screen,"democracy","icon"),20)>0)throw new AssertionError("The missing source democracy sprite must not be invented");
                        if(dev.hoi.client.ui.UiAssets.imageHeight((String)asset.invoke(screen,rows.get(1).icon(),"icon"),20)<=0)throw new AssertionError("The image row requires its actual original sprite");
                    } catch(ReflectiveOperationException error){throw new AssertionError(error);}
                    var button=screen.children().stream().filter(w->w instanceof AbstractWidget b&&b.getMessage().getString().equals(text.component(names.getFirst()).getString())).map(AbstractWidget.class::cast).findFirst().orElseThrow();
                    return new int[]{33,button.getY(),60,button.getHeight(),150,220};
                });
                var first=ImageIO.read(game.takeScreenshot("hoi-decisions-marquee-a-"+width+"-gui2").toFile());
                int substituted=0;
                for(int y=(bounds[1]+4)*2;y<(bounds[1]+bounds[3]-4)*2;y++)for(int x=20;x<60;x++) {
                    int color=first.getRGB(x,y),red=color>>16&255,green=color>>8&255,blue=color&255;
                    if(green>red+8&&green>blue+8&&green>60)substituted++;
                }
                if(substituted>0)throw new AssertionError("A missing decision image must leave the source picture area empty instead of using the menu button: "+substituted);
                int gold=0,red=0;
                for(int y=bounds[1]*2;y<Math.min(first.getHeight(),(bounds[1]+bounds[3]*2+8)*2);y++)for(int x=240;x<440;x++) {
                    int rgb=first.getRGB(x,y)&0xFFFFFF;if(rgb==0xFFBD00)gold++;if(rgb==0xFF3232)red++;
                }
                if(gold<5||red<5)throw new AssertionError("Every custom-cost number must use original yellow or red despite an explicit white source span: "+gold+"/"+red);
                game.waitTicks(38);
                var second=ImageIO.read(game.takeScreenshot("hoi-decisions-marquee-b-"+width+"-gui2").toFile());
                int changed=0;
                for(int y=bounds[1]*2;y<(bounds[1]+bounds[3])*2;y++)for(int x=bounds[0]*2;x<(bounds[0]+bounds[2])*2;x++)if(first.getRGB(x,y)!=second.getRGB(x,y))changed++;
                if(changed<4)throw new AssertionError("Long decision names must move inside the fixed cell");
                int pictureChanged=0;
                for(int y=(bounds[1]+bounds[3]+4)*2;y<(bounds[1]+bounds[3]*2-4)*2;y++)for(int x=20;x<60;x++)if(first.getRGB(x,y)!=second.getRGB(x,y))pictureChanged++;
                if(pictureChanged>0)throw new AssertionError("The original row picture must stay fixed while only the name text moves: "+pictureChanged);
                int costChanged=0;
                for(int y=bounds[1]*2;y<(bounds[1]+bounds[3]*2)*2;y++)for(int x=bounds[4]*2;x<bounds[5]*2;x++)if(first.getRGB(x,y)!=second.getRGB(x,y))costChanged++;
                if(costChanged>0)throw new AssertionError("The cost icon and value must not move: "+costChanged);
                int[][] popups=game.computeOnClient(c->{screen.preferences.popup("minor",true);return java.util.stream.Stream.of("중요하지 않은 알림","사건 팝업","뉴스 팝업").map(label->screen.children().stream().filter(w->w instanceof AbstractWidget b&&b.getMessage().getString().equals(label)).map(AbstractWidget.class::cast).findFirst().orElseThrow()).map(b->new int[]{b.getX(),b.getY(),b.getHeight()}).toArray(int[][]::new);});
                game.waitTicks(2);
                var photos=new ArrayList<java.awt.image.BufferedImage>();
                for(int step=0;step<3;step++) {
                    if(step>0)game.waitTicks(25);
                    photos.add(ImageIO.read(game.takeScreenshot("hoi-decisions-popup-checkboxes-"+(step==0?"":"later-"+step+"-")+width+"-gui2").toFile()));
                }
                for(var photo:photos)for(var popup:popups){double box=middle(photo,(popup[0]+2)*2,(popup[0]+15)*2,popup[1]*2,(popup[1]+13)*2,200),label=middle(photo,(popup[0]+18)*2,(popup[0]+58)*2,popup[1]*2,(popup[1]+13)*2,150);if(Math.abs(box-label)>1.5)throw new AssertionError("Popup checkbox must be centred on its label: box "+box+" label "+label);}
                int touching=0,labelMoved=0,below=0;
                for(var photo:photos) {
                    for(int y=popups[0][1]*2;y<(popups[0][1]+popups[0][2])*2;y++)for(int x=popups[1][0]*2-2;x<popups[1][0]*2+4;x++)if(light(photo,x,y))touching++;
                    for(int y=(popups[0][1]+popups[0][2])*2;y<(popups[0][1]+popups[0][2]+10)*2;y++)for(int x=popups[0][0]*2;x<popups[1][0]*2;x++)if(light(photo,x,y))below++;
                }
                for(var photo:photos)for(int y=popups[0][1]*2;y<(popups[0][1]+popups[0][2])*2;y++)for(int x=(popups[0][0]+18)*2;x<popups[1][0]*2;x++)if(photos.getFirst().getRGB(x,y)!=photo.getRGB(x,y))labelMoved++;
                if(touching>0)throw new AssertionError("The minor popup label must end before the event popup checkbox: "+touching);
                if(below>0)throw new AssertionError("The minor popup label must stay on one line: "+below);
                if(labelMoved<4)throw new AssertionError("The minor popup label must scroll inside its cell: "+labelMoved);
                if(popups[0][2]!=popups[1][2])throw new AssertionError("The three popup checkboxes must share one row height: "+popups[0][2]+" "+popups[1][2]);
            }
        } catch(java.io.IOException error){throw new AssertionError(error);}
    }
    private static boolean light(java.awt.image.BufferedImage image,int x,int y) {
        int rgb=image.getRGB(x,y);return ((rgb>>16&255)+(rgb>>8&255)+(rgb&255))/3>=150;
    }
    private static double middle(java.awt.image.BufferedImage image,int x0,int x1,int y0,int y1,int minimum){
        int first=-1,last=-1;
        for(int y=y0;y<y1;y++)for(int x=x0;x<x1;x++){int rgb=image.getRGB(x,y);if(((rgb>>16&255)+(rgb>>8&255)+(rgb&255))/3>=minimum){if(first<0)first=y;last=y;break;}}
        if(first<0)throw new AssertionError("Missing checkbox or label pixels at "+x0+","+y0);
        return (first+last)/2.0;
    }
}
