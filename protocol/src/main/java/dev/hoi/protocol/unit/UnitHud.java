package dev.hoi.protocol.unit;

import java.util.*;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class UnitHud {
    public static final int MAX_ROWS=192;
    public static final double RANGE=96;
    public static final Set<String> TYPES=Set.of("infantry","motorized_infantry","mechanized_infantry","marine",
            "airborne","mountaineer","tank","light_tank","artillery","self_propelled_artillery","anti_tank","air_defense",
            "special_forces","militia","light_mechanized","self_propelled_air_defense","amphibious_mechanized","recce","headquarters",
            "motorized_rocket_artillery","amphibious_armor","motorized_militia","exoskeleton_infantry");
    public static final Set<String> NAVAL_TYPES=Set.of("destroyer","light_cruiser","heavy_cruiser","battlecruiser","battleship","carrier","submarine");
    public static final Set<String> AIR_TYPES=Set.of("fighter","heavy_fighter","cas","naval_bomber","tactical_bomber","strategic_bomber","scout","transport","missile");
    public enum Allegiance { OURS, ALLIED, ENEMY, OTHER }
    public enum Status { IDLE, MOVING, FIGHTING, TRAINING, OPERATING }
    private static final String UNKNOWN="unknown_";
    private static boolean registered;
    private UnitHud() {}
    public static synchronized void registerPayloadTypes() {
        if(registered)return;
        PayloadTypeRegistry.clientboundPlay().register(Snapshot.TYPE,Snapshot.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(UnitHudHover.Request.TYPE,UnitHudHover.Request.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(UnitHudHover.Tooltip.TYPE,UnitHudHover.Tooltip.CODEC);
        registered=true;
    }
    public record Counter(String stack,String country,String type,int count,double x,double y,double z,double organization,double strength,
            int capitals,Status status,Allegiance allegiance,int entrenchment,int action,boolean attrition,int color) {
        public static final int NO_ACTION=1,ACTIONS=13,NO_COLOR=-1;
        public Counter(String stack,String country,String type,int count,double x,double y,double z,double organization,double strength,int capitals,Status status) {
            this(stack,country,type,count,x,y,z,organization,strength,capitals,status,Allegiance.OTHER,0,NO_ACTION,false,NO_COLOR);
        }
        public Counter withAllegiance(Allegiance value) {
            return allegiance==value?this:new Counter(stack,country,type,count,x,y,z,organization,strength,capitals,status,value,entrenchment,action,attrition,color);
        }
        public Counter withPictures(boolean training,int entrenchment,int action,boolean attrition) {
            return new Counter(stack,country,type,count,x,y,z,organization,strength,capitals,training?Status.TRAINING:Status.IDLE,allegiance,entrenchment,action,attrition,color);
        }
        public Counter withColor(int value) {
            return new Counter(stack,country,type,count,x,y,z,organization,strength,capitals,status,allegiance,entrenchment,action,attrition,value);
        }
        public boolean navy(){return type.startsWith("navy_");}
        public boolean air(){return type.startsWith("air_");}
        public boolean unknown(){return count==0;}
        public Counter concealed(int line) {
            return new Counter(stack,country,UNKNOWN+line,0,x,y,z,0,0,0,Status.IDLE,allegiance,0,NO_ACTION,false,NO_COLOR);
        }
        public Counter {
            text(stack,128);text(country,16);boolean unknown=type.startsWith(UNKNOWN);
            if(!country.matches("[A-Z0-9_]{1,16}")||!(unknown?type.substring(UNKNOWN.length()).matches("[0-9]{1,2}"):TYPES.contains(type)||type.startsWith("navy_")&&NAVAL_TYPES.contains(type.substring(5))||type.startsWith("air_")&&AIR_TYPES.contains(type.substring(4)))||count<0||count>1_000_000)
                throw new IllegalArgumentException("Invalid unit counter");
            for(double position:new double[]{x,y,z})if(!Double.isFinite(position)||Math.abs(position)>30_000_000)
                throw new IllegalArgumentException("Invalid unit counter position");
            for(double ratio:new double[]{organization,strength})if(!Double.isFinite(ratio)||ratio<0||ratio>1)
                throw new IllegalArgumentException("Invalid unit counter ratio");
            Objects.requireNonNull(status);Objects.requireNonNull(allegiance);
            if(capitals<0||capitals>count||!type.startsWith("navy_")&&capitals!=0)throw new IllegalArgumentException("Invalid capital ship count");
            if(entrenchment<0||entrenchment>2||action<0||action>=ACTIONS)throw new IllegalArgumentException("Invalid unit counter picture");
            if(color<NO_COLOR||color>0xffffff)throw new IllegalArgumentException("Invalid unit counter color");
            boolean pictures=entrenchment!=0||action!=NO_ACTION||attrition;
            if(pictures&&!TYPES.contains(type))throw new IllegalArgumentException("Non-army pictures");
            if(unknown!=(count==0)||unknown&&(organization!=0||strength!=0||status!=Status.IDLE||color!=NO_COLOR))throw new IllegalArgumentException("Unknown counter exposes private data");
        }
        public String key(){return stack+"|"+type;}
        public double distanceSquared(double px,double py,double pz){return (x-px)*(x-px)+(y-py)*(y-py)+(z-pz)*(z-pz);}
    }
    public record Snapshot(String dimension,List<Counter> counters) implements CustomPacketPayload {
        public Snapshot {
            text(dimension,128);
            if(Identifier.tryParse(dimension)==null)throw new IllegalArgumentException("Invalid unit counter dimension");
            counters=List.copyOf(counters);
            if(counters.size()>MAX_ROWS||counters.stream().map(Counter::key).distinct().count()!=counters.size())
                throw new IllegalArgumentException("Invalid unit counter rows");
        }
        public static final Type<Snapshot> TYPE=new Type<>(Identifier.parse("hoi:unit_hud_v6"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Snapshot> CODEC=StreamCodec.of((b,p)-> {
            b.writeUtf(p.dimension,128);b.writeVarInt(p.counters.size());
            for(var c:p.counters) {
                b.writeUtf(c.stack,128);b.writeUtf(c.country,16);b.writeUtf(c.type,32);b.writeVarInt(c.count);b.writeDouble(c.x);b.writeDouble(c.y);b.writeDouble(c.z);
                b.writeDouble(c.organization);b.writeDouble(c.strength);b.writeVarInt(c.capitals);b.writeEnum(c.status);b.writeEnum(c.allegiance);
                b.writeByte(c.entrenchment);b.writeByte(c.action);b.writeBoolean(c.attrition);b.writeInt(c.color);
            }
        },b->{
            String dimension=b.readUtf(128);int count=b.readVarInt();
            if(count<0||count>MAX_ROWS)throw new IllegalArgumentException("Too many unit counter rows");
            var rows=new ArrayList<Counter>(count);
            for(int i=0;i<count;i++)rows.add(new Counter(b.readUtf(128),b.readUtf(16),b.readUtf(32),b.readVarInt(),b.readDouble(),b.readDouble(),b.readDouble(),
                    b.readDouble(),b.readDouble(),b.readVarInt(),b.readEnum(Status.class),b.readEnum(Allegiance.class),b.readByte(),b.readByte(),b.readBoolean(),b.readInt()));
            return new Snapshot(dimension,rows);
        });
        @Override public Type<Snapshot> type(){return TYPE;}
    }
    private static void text(String text,int maximum) {
        if(text==null||text.isBlank()||text.length()>maximum)throw new IllegalArgumentException("Invalid unit counter text");
    }
}
