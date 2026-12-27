package dev.hoi.client.screen.map;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.HoiClient;
import dev.hoi.client.input.InputMapInfo;
import dev.hoi.client.input.InputSidebarMovement;
import dev.hoi.client.map.MapWindowInput;
import dev.hoi.client.map.commander.CommanderOrders;
import dev.hoi.client.map.commander.CommanderPlanDraft;
import dev.hoi.client.map.commander.CommanderPlanOverlay;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.screen.army.ArmyLandPlanGesture;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class MapCursor extends Screen implements InputSidebarMovement.InputMovementScreen {
    private int hudScroll;
    private String country;
    private String dragDimension="";
    private boolean selecting,windowActive=true;
    private final ArmyLandPlanGesture commandGesture=new ArmyLandPlanGesture();
    private String commandContext="",commandPlan="";
    private boolean commandLine;
    private int commandButton;
    private double startX,startY,endX,endY;
    private boolean dragged() {return Math.hypot(endX-startX,endY-startY)>=new dev.hoi.client.ui.UiUnits(width,height).size(3);}
    public MapCursor() { super(Component.literal("지도")); }
    @Override protected void init() {
        dev.hoi.client.map.commander.CommanderHud.cancelDrag();dev.hoi.client.map.commander.CommanderShipHud.refresh();dev.hoi.client.map.commander.CommanderAirWingHud.refresh();dev.hoi.client.screen.commander.CommanderDivisionHud.refresh();dev.hoi.client.map.commander.CommanderCombatLogHud.refresh();
        selecting=false;commandGesture.clear();commandContext="";
        country = ClientCampaignHud.country();
        HudMenuBar.buttons(width, country, null, HoiClient::openMenu).forEach(this::addRenderableWidget);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        if(selecting&&dragged()) {
            int left=(int)Math.min(startX,endX),right=(int)Math.max(startX,endX);
            int top=(int)Math.min(startY,endY),bottom=(int)Math.max(startY,endY);
            graphics.fill(left,top,right,top+1,0xFFFFFFFF);
            graphics.fill(left,bottom-1,right,bottom,0xFFFFFFFF);
            graphics.fill(left,top,left+1,bottom,0xFFFFFFFF);
            graphics.fill(right-1,top,right,bottom,0xFFFFFFFF);
        }
        HudMenuBar.draw(graphics, width, ClientCampaignHud.hud(), mouseX, mouseY, hudScroll);
        for (var child : children()) if (child instanceof Renderable renderable)
            renderable.extractRenderState(graphics, mouseX, mouseY, delta);
    }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (MapWindowInput.click(event, twice)) return true;
        if (super.mouseClicked(event, twice)) return true;
        if(event.y()<HudMenuBar.height(width)||minecraft.level==null)return false;
        if(dev.hoi.client.map.commander.CommanderHud.pressAt(event.x(),event.y(),event.button(),twice))return true;
        if(dev.hoi.client.map.naval.NavalInvasionOverlay.click(event.x(),event.y(),event.button()))return true;
        if(!CommanderOrders.targetTool()&&dev.hoi.client.map.commander.CommanderBattleMarkers.click(event.x(),event.y(),event.button()))return true;
        boolean right=event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT;
        if(right||event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT&&(CommanderOrders.pointMode()||CommanderOrders.editsPoint())){
            if(CommanderOrders.targetTool()&&!CommanderOrders.ready())return true;
            boolean draws=CommanderOrders.drawsPlanLine(),picks=CommanderOrders.pending().equals("LAND/EDIT_PLAN");commandPlan=CommanderPlanOverlay.hovered();if(picks)CommanderPlanOverlay.edit(commandPlan);
            commandButton=event.button();commandContext=CommanderOrders.gestureContext();commandLine=draws||picks&&right&&!commandPlan.isEmpty();
            return commandGesture.begin(minecraft,event.x(),event.y(),width,height,!CommanderOrders.targetTool(),commandLine,draws&&right);
        }
        if(event.button()!=com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT)return false;
        selecting=true;
        startX=endX=event.x();startY=endY=event.y();
        dragDimension=minecraft.level.dimension().identifier().toString();
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent event,double dx,double dy) {
        if (MapWindowInput.drag(event, dx, dy)) return true;
        if(event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT&&dev.hoi.client.map.commander.CommanderHud.dragAt(event.x(),event.y()))return true;
        if(commandGesture.active()&&event.button()==commandButton){if(commandLine)commandGesture.sample(minecraft,Math.clamp(event.x(),0,width),Math.clamp(event.y(),HudMenuBar.height(width),height),width,height,false);return true;}
        if(!selecting||event.button()!=com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT)return super.mouseDragged(event,dx,dy);
        endX=Math.clamp(event.x(),0,width);endY=Math.clamp(event.y(),HudMenuBar.height(width),height);
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (MapWindowInput.release(event)) return true;
        if(dev.hoi.client.map.commander.CommanderHud.releaseAt(event.x(),event.button()))return true;
        if(commandGesture.active()&&event.button()==commandButton){
            if(!commandContext.equals(CommanderOrders.gestureContext())){commandGesture.clear();return true;}
            commandGesture.sample(minecraft,Math.clamp(event.x(),0,width),Math.clamp(event.y(),HudMenuBar.height(width),height),width,height,true);var rays=commandGesture.rays(minecraft);
            if(CommanderOrders.pending().equals("LAND/EDIT_PLAN")&&!rays.isEmpty()&&!(commandLine&&commandGesture.moved()))rays=List.of(rays.getLast());
            CommanderOrders.map(rays,commandButton==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,commandPlan);commandGesture.clear();return true;
        }
        if(!selecting||event.button()!=com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT)return super.mouseReleased(event);
        mouseDragged(event,0,0);selecting=false;
        if(minecraft.level==null||!dragDimension.equals(minecraft.level.dimension().identifier().toString()))return true;
        if(dragged())dev.hoi.client.map.commander.CommanderUnitHud.selectArea(startX,startY,endX,endY);
        else if(CommanderOrders.clicksBorder()){var ray=CommanderPlanDraft.ray(event.x(),event.y(),width,height);if(ray!=null&&!CommanderPlanOverlay.hovered().isEmpty())CommanderOrders.map(List.of(ray),false,CommanderPlanOverlay.hovered());}
        else InputMapInfo.clickAt(minecraft,event.x(),event.y(),width,height,InputMapInfo.modifiers(event));
        return true;
    }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (MapWindowInput.scroll(x, y, horizontal, vertical)) return true;
        if(dev.hoi.client.map.commander.CommanderHud.scrollAt(x,y,vertical))return true;
        if (y < HudMenuBar.STATS_HEIGHT) {
            hudScroll = HudMenuBar.scroll(width, ClientCampaignHud.hud(), hudScroll, horizontal, vertical);
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }
    @Override public void tick() {
        CommanderPlanDraft.tick();
        if(windowActive&&!minecraft.isWindowActive()){selecting=false;commandGesture.clear();dev.hoi.client.map.commander.CommanderHud.cancelDrag();CommanderOrders.cancelTarget();}windowActive=minecraft.isWindowActive();
        if(commandGesture.active()&&!commandContext.equals(CommanderOrders.gestureContext()))commandGesture.clear();
        if(selecting&&(minecraft.level==null||!dragDimension.equals(minecraft.level.dimension().identifier().toString())))selecting=false;
        if (!ClientCampaignHud.visible()) onClose();
        else if (!java.util.Objects.equals(country, ClientCampaignHud.country())) rebuildWidgets();
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean allowsMovement() { return dev.hoi.client.map.agency.AgencyRaidHud.allowsMovement(); }
    @Override public int unitHudLeft() { return 0; }
    public boolean selecting() { return selecting; }
    public void edit(net.minecraft.client.gui.components.EditBox box) { addWidget(box); setFocused(box); }
    public void release(net.minecraft.client.gui.components.EditBox box) { if (getFocused() == box) setFocused(null); removeWidget(box); }
    @Override public boolean keyPressed(KeyEvent event) { if(event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_TAB&&CommanderPlanDraft.cycle())return true;if(dev.hoi.client.map.commander.CommanderInsigniaWindow.keyPressed(event)||dev.hoi.client.screen.commander.CommanderDivisionHud.keyPressed(event))return true;if(event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_RETURN&&CommanderOrders.confirmDraft())return true;if(event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE){if(dev.hoi.client.map.agency.AgencyRaidHud.closePanel())return true;dev.hoi.client.map.commander.CommanderHud.cancelDrag();commandGesture.clear();if(CommanderOrders.escape()||dev.hoi.client.map.commander.CommanderHud.closeSelection())return true;}return InputSidebarMovement.consumes(minecraft, event) || super.keyPressed(event); }
    @Override public boolean keyReleased(KeyEvent event) { return InputSidebarMovement.consumes(minecraft, event) || super.keyReleased(event); }
    @Override public void removed() { dev.hoi.client.map.commander.CommanderHud.cancelDrag(); CommanderOrders.cancelTarget();selecting=false;commandGesture.clear();InputSidebarMovement.release(minecraft); }
}
