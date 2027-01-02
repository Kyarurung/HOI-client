package dev.hoi.client.map.scene;

import dev.hoi.protocol.commander.CommanderHudPayloads.AirArrowKind;
import dev.hoi.protocol.map.MapAtlasScene;
import dev.hoi.protocol.map.MapAtlasVisibility;
import dev.hoi.protocol.map.MapAtlasScene.Material;
import dev.hoi.protocol.map.MapModePayloads;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.data.AtlasIds;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.*;
import dev.hoi.client.map.scene.SceneMesh.SceneTile;
import dev.hoi.client.map.MapEffectRender;
import dev.hoi.client.map.MapNight;
import dev.hoi.client.map.agency.AgencyHud;
import dev.hoi.client.map.agency.AgencyNetworks;
import dev.hoi.client.map.air.AirArrowOverlay;
import dev.hoi.client.map.air.AirRangeOverlay;
import dev.hoi.client.map.commander.CommanderAlliedPlans;
import dev.hoi.client.map.commander.CommanderPanels;
import dev.hoi.client.map.commander.CommanderPlanOverlay;
import dev.hoi.client.map.naval.NavalInvasionOverlay;
import dev.hoi.client.map.agency.AgencyRaidHud;
import dev.hoi.client.screen.raid.RaidScreen;

public final class SceneRenderer {
    private static final RenderStateDataKey<SceneRenderFrame> FRAME = RenderStateDataKey.create(() -> "hoi:atlas_scene");
    private static final SceneAssembler ASSEMBLER = new SceneAssembler();
    private static SceneMesh active, deployment, layer, plans, band;
    private static List<MapAtlasScene.Box> demilitarized=List.of(),decision=List.of(),selection=List.of();
    private static String planCountry="";
    private static List<dev.hoi.protocol.commander.CommanderHudPayloads.AirArrow> air=List.of();
    private static List<dev.hoi.protocol.commander.CommanderHudPayloads.PlanPresentation> presentations=List.of();
    private static final SceneAssembler PLANS=new SceneAssembler();
    private static final SceneAssembler DEPLOYMENT = new SceneAssembler();
    private static final SceneAssembler LAYER = new SceneAssembler();
    private static ItemStackRenderState city;
    private static final Map<Material,Identifier> STRIPES=new EnumMap<>(Material.class);
    private static final Set<Material> LINES = EnumSet.of(Material.BLACK, Material.GRAY, Material.RED);
    private static Map<Material, TextureAtlasSprite> sprites;
    private static TextureAtlasSprite white;
    private static int visibleTiles, examinedTiles;
    private static final Map<Material, Identifier> TEXTURES = Map.ofEntries(
            Map.entry(Material.BLACK, Identifier.parse("minecraft:block/black_concrete")), Map.entry(Material.RED, Identifier.parse("minecraft:block/red_concrete")),
            Map.entry(Material.WATER, Identifier.parse("minecraft:block/water_still")), Map.entry(Material.FOREST, Identifier.parse("minecraft:block/oak_sapling")),
            Map.entry(Material.JUNGLE, Identifier.parse("minecraft:block/jungle_sapling")), Map.entry(Material.MARSH, Identifier.parse("minecraft:block/mud")),
            Map.entry(Material.DESERT, Identifier.parse("minecraft:block/sand")),
            Map.entry(Material.NAVY_RIVER, Identifier.parse("minecraft:block/gray_concrete")),
            Map.entry(Material.AIR_RIVER, Identifier.parse("minecraft:block/light_gray_concrete")),
            Map.entry(Material.GRAY, Identifier.parse("minecraft:block/gray_concrete")));
    private record SceneRenderFrame(List<SceneTile> tiles, Map<Material, TextureAtlasSprite> sprites, ItemStackRenderState city,AirRangeOverlay.Frame ranges,List<AirArrowOverlay.Mesh> air,List<SceneTile> networks,List<NavalInvasionOverlay.Mesh> invasions,List<dev.hoi.client.map.air.AirParadropOverlay.Mesh> paradrops,List<CommanderPlanOverlay.Mesh> plans) {}
    public static boolean arrived() { var level = Minecraft.getInstance().level; return active != null && level != null && active.dimension().equals(level.dimension().identifier().toString()); }
    public static void register() {
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents.CHUNK_LOAD.register((world,chunk)->{AirRangeOverlay.invalidate(chunk.getPos());AgencyNetworks.invalidate();CommanderPlanOverlay.invalidate();});
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents.CHUNK_UNLOAD.register((world,chunk)->{AirRangeOverlay.invalidate(chunk.getPos());AgencyNetworks.invalidate();CommanderPlanOverlay.invalidate();});
        MapAtlasScene.registerPayloadTypes();
        ClientPlayNetworking.registerGlobalReceiver(MapAtlasScene.Page.TYPE, (page, context) -> {
            if (receive(page)) ClientPlayNetworking.send(new MapAtlasScene.Ready(page.scene()));
        });
        dev.hoi.protocol.industry.IndustryPayloads.registerPayloadTypes();
        ClientPlayNetworking.registerGlobalReceiver(dev.hoi.protocol.industry.IndustryPayloads.DeploymentOverlay.TYPE, (packet, context) -> {
            if (!(context.client().gui.screen() instanceof dev.hoi.client.screen.industry.IndustryScreen screen) || !screen.acceptsDeploymentOverlay(packet.session(), packet.revision())) return;
            var boxes = DEPLOYMENT.accept(packet.page());
            if (boxes != null) deployment = SceneMesh.build(packet.page().dimension(), boxes);
        });
        MapModePayloads.registerPayloadTypes();
        ClientPlayNetworking.registerGlobalReceiver(MapModePayloads.Stripes.TYPE,(packet,context)->receiveStripes(packet.page()));
        dev.hoi.protocol.commander.CommanderHudPayloads.registerPayloadTypes();
        ClientPlayNetworking.registerGlobalReceiver(dev.hoi.protocol.commander.CommanderHudPayloads.PlanOverlay.TYPE,(packet,context)->{
            receivePlans(packet.country(),packet.page(),packet.movement(),packet.air(),packet.plans());
        });
        ClientPlayNetworking.registerGlobalReceiver(dev.hoi.protocol.commander.CommanderHudPayloads.AlliedOverlay.TYPE,(packet,context)->CommanderAlliedPlans.accept(packet));
        LevelExtractionEvents.END_EXTRACTION.register(context -> {
            if(!planCountry.equals(dev.hoi.client.ClientCampaignHud.country()))clearPlans();
            var scene = active;
            String dimension = context.level().dimension().identifier().toString();
            var ranges=AirRangeOverlay.extract(context.level(),CommanderPanels.airRanges(),dev.hoi.client.map.air.AirRadarHover.circles(dimension));
            var networks = AgencyNetworks.extract();
            var agency = AgencyHud.highlight();
            var raidSources = dev.hoi.client.screen.dialog.DialogCoordinator.contentScreen() instanceof RaidScreen raid && raid.showingSources()
                    ? raid.sources() : AgencyRaidHud.sources();
            var peaceAreas = dev.hoi.client.screen.peace.PeaceScreen.areas();
            var raidMeshes = peaceAreas != null ? peaceAreas.meshes() : raidSources == null ? Map.<String, SceneMesh>of() : raidSources.meshes();
            java.util.function.ToIntFunction<String> raidColor = peaceAreas != null ? peaceAreas::color : raidSources == null ? state -> 0 : raidSources::color;
            var invasions=NavalInvasionOverlay.extract();NavalInvasionOverlay.project(invasions);
            var paradrops=dev.hoi.client.map.air.AirParadropOverlay.extract();dev.hoi.client.map.air.AirParadropOverlay.project(paradrops);
            var planMeshes=CommanderPlanOverlay.extract(plans!=null&&dimension.equals(plans.dimension())?presentations:List.of(),CommanderAlliedPlans.plans(dimension),context.levelState().cameraRenderState.pos,context.levelState().cameraRenderState.cullFrustum::isVisible);
            if(!(dev.hoi.client.screen.dialog.DialogCoordinator.contentScreen() instanceof dev.hoi.client.screen.decision.DecisionScreen screen)
                    || !screen.mapDimension().equals(dimension))decision(List.of());
            var bands=band(dimension);
            if (!(Minecraft.getInstance().gui.screen() instanceof dev.hoi.client.screen.industry.IndustryScreen screen) || !screen.selectingDeployment()) clearDeployment();
            if ((scene == null || !dimension.equals(scene.dimension())) && (deployment == null || !dimension.equals(deployment.dimension())) && (layer == null || !dimension.equals(layer.dimension())) && (plans == null || !dimension.equals(plans.dimension())) && bands.tiles().isEmpty() && agency==null && ranges.outline().isEmpty() && networks.isEmpty() && invasions.isEmpty() && paradrops.isEmpty() && planMeshes.isEmpty() && raidMeshes.isEmpty()) {
                visibleTiles=0;context.levelState().setData(FRAME, null); return;
            }
            var camera = context.levelState().cameraRenderState;
            var tiles = new ArrayList<SceneTile>();examinedTiles=0;
            if (scene != null && dimension.equals(scene.dimension())) examinedTiles+=scene.collect(camera.pos, tiles);
            if (deployment != null && dimension.equals(deployment.dimension())) examinedTiles+=deployment.collect(camera.pos, tiles);
            if (layer != null && dimension.equals(layer.dimension())) examinedTiles+=layer.collect(camera.pos, tiles);
            if(plans!=null&&dimension.equals(plans.dimension()))examinedTiles+=plans.collect(camera.pos,tiles);
            if (agency != null && dimension.equals(agency.dimension())) examinedTiles += agency.collect(camera.pos, tiles);
            examinedTiles+=bands.collect(camera.pos,tiles);
            for(var raid:raidMeshes.entrySet())examinedTiles+=collect(raid.getValue(),camera.pos,raidColor.applyAsInt(raid.getKey()),tiles);
            tiles.removeIf(tile -> !camera.cullFrustum.isVisible(tile.bounds()));
            var airMeshes=plans!=null&&dimension.equals(plans.dimension())?AirArrowOverlay.build(air,context.level().getGameTime()/20.0).stream().filter(mesh->camera.cullFrustum.isVisible(mesh.tile().bounds())&&mesh.tile().bounds().distanceToSqr(camera.pos)<=MapAtlasVisibility.BOUNDARY_RANGE*MapAtlasVisibility.BOUNDARY_RANGE&&AirArrowOverlay.texture(mesh.kind())!=null).toList():List.<AirArrowOverlay.Mesh>of();
            visibleTiles=tiles.size()+airMeshes.size()+planMeshes.size();
            var client = Minecraft.getInstance();
            if (sprites == null) {
                var atlas = client.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
                var resolved = new EnumMap<Material, TextureAtlasSprite>(Material.class);
                TEXTURES.forEach((material, name) -> resolved.put(material, atlas.getSprite(name)));
                sprites = Map.copyOf(resolved);white=atlas.getSprite(Identifier.parse("minecraft:block/white_concrete"));
            }
            if (city == null) {
                city = new ItemStackRenderState(); var item = new ItemStack(Items.PAPER);
                item.set(DataComponents.ITEM_MODEL, Identifier.parse("hoi:map/terrain/city"));
                client.getItemModelResolver().updateForTopItem(city, item, ItemDisplayContext.FIXED, context.level(), null, 0);
            }
            var networkMeshes = networks.stream().filter(tile -> camera.cullFrustum.isVisible(tile.bounds())
                && tile.bounds().distanceToSqr(camera.pos) <= MapAtlasVisibility.BOUNDARY_RANGE * MapAtlasVisibility.BOUNDARY_RANGE).toList();
            context.levelState().setData(FRAME, new SceneRenderFrame(tiles, sprites, city,ranges,airMeshes,networkMeshes,invasions,paradrops,planMeshes));
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(SceneRenderer::draw);
    }
    private static int collect(SceneMesh mesh,net.minecraft.world.phys.Vec3 camera,int color,List<SceneTile> result) {
        var tiles=new ArrayList<SceneTile>();int examined=mesh.collect(camera,tiles);
        for(var tile:tiles)result.add(tile.colored(color));
        return examined;
    }
    public static boolean receive(MapAtlasScene.Page page) {
        var complete = ASSEMBLER.accept(page);
        if (complete == null) return false;
        var parts = complete.stream().collect(java.util.stream.Collectors.partitioningBy(box -> box.material() == Material.BAND));
        active = SceneMesh.build(page.dimension(), parts.get(false)); demilitarized = parts.get(true); band = null; return true;
    }
    public static void clearDeployment() {deployment = null; DEPLOYMENT.clear();}
    public static void decision(List<MapAtlasScene.Box> boxes) {if(!decision.equals(boxes)){decision=boxes;band=null;}}
    public static void selection(List<MapAtlasScene.Box> boxes) {if(!selection.equals(boxes)){selection=boxes;band=null;}}
    private static SceneMesh band(String dimension) {
        if(band==null||!band.dimension().equals(dimension)) {
            var boxes=new ArrayList<>(decision);boxes.addAll(selection);if(active!=null&&dimension.equals(active.dimension()))boxes.addAll(demilitarized);
            band=SceneMesh.build(dimension,boxes);
        }
        return band;
    }
    static void receiveStripes(MapAtlasScene.Page page) {
        var boxes=LAYER.accept(page);
        if(boxes!=null)layer=SceneMesh.build(page.dimension(),boxes);
    }
    static void receivePlans(String country,MapAtlasScene.Page page) {receivePlans(country,page,List.of());}
    public static void receivePlans(String country,MapAtlasScene.Page page,List<dev.hoi.protocol.commander.CommanderHudPayloads.MovementQuad> movement) {
        receivePlans(country,page,movement,List.of());
    }
    static void receivePlans(String country,MapAtlasScene.Page page,List<dev.hoi.protocol.commander.CommanderHudPayloads.MovementQuad> movement,List<dev.hoi.protocol.commander.CommanderHudPayloads.AirArrow> arrows) {
        receivePlans(country,page,movement,arrows,List.of());
    }
    public static void receivePlans(String country,MapAtlasScene.Page page,List<dev.hoi.protocol.commander.CommanderHudPayloads.MovementQuad> movement,List<dev.hoi.protocol.commander.CommanderHudPayloads.AirArrow> arrows,List<dev.hoi.protocol.commander.CommanderHudPayloads.PlanPresentation> presented) {
        var client=Minecraft.getInstance();
        if(!country.equals(dev.hoi.client.ClientCampaignHud.country())||client.level==null||!page.dimension().equals(client.level.dimension().identifier().toString()))return;
        if(!planCountry.equals(country))clearPlans();
        planCountry=country;var complete=PLANS.accept(page,movement,arrows,presented);if(complete!=null){plans=SceneMesh.build(page.dimension(),complete.boxes(),complete.movement());air=complete.air();presentations=complete.plans();}
    }
    public static void clearPlans(){air=List.of();presentations=List.of();plans=null;planCountry="";PLANS.clear();}
    public static void clear() { clearDeployment(); layer=null; LAYER.clear(); clearPlans(); CommanderAlliedPlans.clear(); decision=List.of();demilitarized=List.of();selection=List.of();band=null;active = null; resourcesReloaded(); visibleTiles=0;examinedTiles=0;ASSEMBLER.clear(); }
    private static Identifier stripes(Material material) {
        var known=STRIPES.get(material);if(known!=null)return known;
        boolean ruins=material==Material.RUINS;int width=ruins?SceneMesh.RUIN_TEXELS:SceneMesh.STRIPE_TEXELS,height=ruins?1:width;
        var image=new NativeImage(width,height,false);
        for(int row=0;row<height;row++)for(int column=0;column<width;column++)image.setPixel(column,row,(ruins?SceneMesh.ruinAlpha(column):SceneMesh.stripeAlpha(column,row))<<24|0xffffff);
        var texture=new DynamicTexture(()->"HOI original map "+(ruins?"ruins":"stripes"),image);var id=Identifier.parse("hoi:map/"+(ruins?"ruins":"stripes"));
        try{Minecraft.getInstance().getTextureManager().register(id,texture);}catch(RuntimeException|Error failure){texture.close();throw failure;}
        STRIPES.put(material,id);return id;
    }
    public static void resourcesReloaded() { STRIPES.values().forEach(Minecraft.getInstance().getTextureManager()::release);STRIPES.clear();city = null; sprites = null; white = null; AirRangeOverlay.clear(); AirArrowOverlay.clear(); AgencyNetworks.clear(); SceneArrowMesh.clear(); NavalInvasionOverlay.clear(); CommanderPlanOverlay.clear(); }
    static int tileCount() { return active == null ? 0 : active.tiles().size(); }
    public static int visibleTileCount() { return visibleTiles; }
    static int examinedTileCount() { return examinedTiles; }
    private static void draw(LevelRenderContext context) {
        var frame = context.levelState().getData(FRAME); if (frame == null) return;
        var camera = context.levelState().cameraRenderState.pos;
        var pose = context.poseStack(); pose.pushPose(); pose.translate(-camera.x, -camera.y, -camera.z);long now=net.minecraft.util.Util.getMillis();
        for(var tile:frame.ranges().fill())if(context.levelState().cameraRenderState.cullFrustum.isVisible(tile.bounds()))context.submitNodeCollector().order(2).submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(Identifier.parse("minecraft:textures/atlas/blocks.png")),(matrix,consumer)->emit(tile,white,matrix,consumer,0x20ffffff));
        for(var ring:frame.ranges().outline())if(context.levelState().cameraRenderState.cullFrustum.isVisible(ring.tile().bounds()))context.submitNodeCollector().order(3).submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(ring.texture()),(matrix,consumer)->emit(ring.tile(),null,matrix,consumer,ring.color(),0,ring.turn(now),MapNight.GROUND_LIGHT));
        for (var tile : frame.tiles()) {
            if (tile.material() == Material.CITY) {
                for (var box : tile.cities()) {
                    if(camera.distanceToSqr(box.x()+box.sx()/2,box.y()+box.sy()/2,box.z()+box.sz()/2)>MapAtlasVisibility.DETAIL_RANGE*MapAtlasVisibility.DETAIL_RANGE)continue;
                    pose.pushPose(); pose.translate(box.x()+box.sx()/2,box.y()+box.sy()/2,box.z()+box.sz()/2); pose.scale(box.sx(),box.sy(),box.sz());
                    frame.city().submit(pose,context.submitNodeCollector(),MapNight.MODEL_LIGHT,net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,0);
                    pose.popPose();
                }
                continue;
            }
            if(tile.movement()||tile.material().striped()) {
                boolean ruins=tile.material()==Material.RUINS;int color=ruins?SceneMesh.ruinColor(tile.color(),now):MapNight.shade(tile.color(),MapNight.GROUND);float shift=ruins?SceneMesh.ruinShift(now):0;
                context.submitNodeCollector().order(tile.movement()?4+tile.arrow().ordinal():ruins?1:0).submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(tile.movement()?movementTexture(tile.arrow()):stripes(tile.material())),(matrix,consumer)->emit(tile,null,matrix,consumer,color,shift));
                continue;
            }
            if (tile.material() == Material.BAND || tile.material() == Material.SELECTION) {
                ((SubmitNodeCollection)context.submitNodeCollector().order(0)).afterTerrain.submit(new CustomFeatureRenderer.Submit(pose.last().copy(), RenderTypes.debugQuads(), (matrix, consumer) -> SceneBand.emit(tile, camera, now, matrix, consumer)));
                continue;
            }
            var sprite = frame.sprites().get(tile.material());
            var type = tile.material() == Material.FOREST || tile.material() == Material.JUNGLE ? RenderTypes.cutoutMovingBlock() : RenderTypes.solidMovingBlock();
            Runnable drawing = () -> context.submitNodeCollector().submitCustomGeometry(pose, type, (matrix, consumer) -> emit(tile, sprite, matrix, consumer));
            if (LINES.contains(tile.material())) MapEffectRender.above(drawing); else drawing.run();
        }
        for(var mesh:frame.air()){var texture=AirArrowOverlay.texture(mesh.kind());if(texture!=null)context.submitNodeCollector().order((mesh.kind()==AirArrowKind.MISSION?SceneArrowRank.AIR_MISSION:SceneArrowRank.AIR_TRANSFER).order(0)).submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(texture),(matrix,consumer)->emit(mesh.tile(),null,matrix,consumer,MapNight.shade(AirArrowOverlay.color(mesh.state()),MapNight.GROUND)));}
        var invasionTexture=frame.invasions().isEmpty()?null:NavalInvasionOverlay.texture();
        if(invasionTexture!=null)for(var mesh:frame.invasions()){
            SubmitNodeCollector.CustomGeometryRenderer arrow=(matrix,consumer)->emit(mesh.tile(),null,matrix,consumer,NavalInvasionOverlay.color(mesh.plan()));
            if(!mesh.plan().editing())MapEffectRender.above(()->context.submitNodeCollector().submitCustomGeometry(pose,RenderTypes.entityCutout(invasionTexture),arrow));
            context.submitNodeCollector().order(SceneArrowRank.INVASION.order(0)).submitCustomGeometry(pose,RenderTypes.entityTranslucent(invasionTexture),arrow);
        }
        var paradropTexture=frame.paradrops().isEmpty()?null:NavalInvasionOverlay.texture();
        if(paradropTexture!=null)for(var mesh:frame.paradrops())context.submitNodeCollector().order(SceneArrowRank.PARADROP.order(0)).submitCustomGeometry(pose,RenderTypes.entityTranslucent(paradropTexture),(matrix,consumer)->emit(mesh.tile(),null,matrix,consumer,dev.hoi.client.map.air.AirParadropOverlay.color(mesh.plan())));
        for(var mesh:frame.plans())context.submitNodeCollector().order(mesh.order()).submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(mesh.texture()),(matrix,consumer)->emit(mesh.tile(),null,matrix,consumer,MapNight.shade(mesh.color(),MapNight.GROUND)));
        var networkTexture = frame.networks().isEmpty() ? null : AgencyNetworks.texture();
        if (networkTexture != null) for (var tile : frame.networks()) context.submitNodeCollector().order(SceneArrowRank.NETWORK.order(0)).submitCustomGeometry(pose,
            RenderTypes.entityTranslucentEmissive(networkTexture), (matrix, consumer) -> emit(tile, null, matrix, consumer, MapNight.shade(0xFFFFFFFF, MapNight.GROUND)));
        pose.popPose();
    }
    static Identifier movementTexture(dev.hoi.protocol.commander.CommanderHudPayloads.Arrow arrow){return Identifier.parse("hoi:textures/gui/map/"+switch(arrow){case MOVE->"movement_arrow";case MISSION->"mission_arrow";case RETREAT->"retreat_arrow";}+".png");}
    private static void emit(SceneTile tile, TextureAtlasSprite sprite, PoseStack.Pose pose, VertexConsumer consumer) {
        int color = tile.material() == Material.WATER ? 0xff3f76e4 : 0xffffffff;
        emit(tile,sprite,pose,consumer,color,0,0,light(tile.material()));
    }
    private static int light(Material material) {
        return switch (material) { case BLACK, GRAY, FOREST, JUNGLE -> MapNight.MODEL_LIGHT; case RED -> 15728880; default -> MapNight.GROUND_LIGHT; };
    }
    private static void emit(SceneTile tile,TextureAtlasSprite sprite,PoseStack.Pose pose,VertexConsumer consumer,int color) {emit(tile,sprite,pose,consumer,color,0);}
    private static void emit(SceneTile tile,TextureAtlasSprite sprite,PoseStack.Pose pose,VertexConsumer consumer,int color,float shift) {emit(tile,sprite,pose,consumer,color,shift,0,MapNight.GROUND_LIGHT);}
    private static void emit(SceneTile tile,TextureAtlasSprite sprite,PoseStack.Pose pose,VertexConsumer consumer,int color,float shift,float turn,int light) {
        var v = tile.vertices();float cos=(float)Math.cos(turn),sin=(float)Math.sin(turn);
        for (int i=0;i<v.length;i+=8) {
            float x=v[i+3],y=v[i+4];if(turn!=0){float dx=x-.5f,dy=y-.5f;x=.5f+dx*cos-dy*sin;y=.5f+dx*sin+dy*cos;}
            consumer.addVertex(pose,v[i],v[i+1],v[i+2]).setColor(color).setUv(sprite==null?x+shift:sprite.getU(x),sprite==null?y:sprite.getV(y))
                    .setLight(light).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setNormal(pose,v[i+5],v[i+6],v[i+7]);
        }
    }
    private SceneRenderer() {}
}
