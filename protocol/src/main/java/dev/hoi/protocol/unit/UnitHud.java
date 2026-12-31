package dev.hoi.protocol.unit;

import java.util.*;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class UnitHud {
    public static final int MAX_ROWS=512,MAX_UNITS=4096,STAGES=3;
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
    public record Unit(String id,int formation,int color,float organization,float strength,boolean training,int entrenchment,int action,boolean attrition) {
        public Unit {
            text(id,128);pictures(entrenchment,action,color);
            if(formation<0||!(organization>=0&&organization<=1)||!(strength>=0&&strength<=1))throw new IllegalArgumentException("Invalid unit counter member");
        }
    }
    public record Counter(String stack,String country,String type,int count,double x,double y,double z,double organization,double strength,
            int capitals,Status status,Allegiance allegiance,int entrenchment,int action,boolean attrition,int color,List<Unit> units) {
        public static final int NO_ACTION=1,ACTIONS=13,NAVAL_MISSIONS=10,NO_COLOR=-1;
        public Counter(String stack,String country,String type,int count,double x,double y,double z,double organization,double strength,int capitals,Status status) {
            this(stack,country,type,count,x,y,z,organization,strength,capitals,status,Allegiance.OTHER,0,NO_ACTION,false,NO_COLOR);
        }
        public Counter(String stack,String country,String type,int count,double x,double y,double z,double organization,double strength,int capitals,Status status,
                Allegiance allegiance,int entrenchment,int action,boolean attrition,int color) {
            this(stack,country,type,count,x,y,z,organization,strength,capitals,status,allegiance,entrenchment,action,attrition,color,List.of());
        }
        public Counter withAllegiance(Allegiance value) {
            return allegiance==value?this:new Counter(stack,country,type,count,x,y,z,organization,strength,capitals,status,value,entrenchment,action,attrition,color,units);
        }
        public Counter withPictures(boolean training,int entrenchment,int action,boolean attrition) {
            return new Counter(stack,country,type,count,x,y,z,organization,strength,capitals,training?Status.TRAINING:Status.IDLE,allegiance,entrenchment,action,attrition,color,units);
        }
        public Counter withMission(int value) {
            return new Counter(stack,country,type,count,x,y,z,organization,strength,capitals,status,allegiance,entrenchment,value,attrition,color,units);
        }
        public Counter withColor(int value) {
            return new Counter(stack,country,type,count,x,y,z,organization,strength,capitals,status,allegiance,entrenchment,action,attrition,value,units);
        }
        public Counter withUnits(List<Unit> value) {
            return new Counter(stack,country,type,count,x,y,z,organization,strength,capitals,status,allegiance,entrenchment,action,attrition,color,value);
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
            pictures(entrenchment,action,color);
            boolean mission=type.startsWith("navy_")&&allegiance==Allegiance.OURS&&action>=NO_ACTION&&action<=NAVAL_MISSIONS;
            boolean pictures=entrenchment!=0||action!=NO_ACTION&&!mission||attrition;
            if(pictures&&!TYPES.contains(type))throw new IllegalArgumentException("Non-army pictures");
            if(unknown!=(count==0)||unknown&&(organization!=0||strength!=0||status!=Status.IDLE||color!=NO_COLOR))throw new IllegalArgumentException("Unknown counter exposes private data");
            units=List.copyOf(units);
            if(!units.isEmpty()&&(allegiance!=Allegiance.OURS||units.size()!=(type.startsWith("navy_")?1:count)||type.startsWith("air_")))throw new IllegalArgumentException("Invalid unit counter members");
        }
        public String key(){return stack+"|"+type;}
        public double distanceSquared(double px,double py,double pz){return (x-px)*(x-px)+(y-py)*(y-py)+(z-pz)*(z-pz);}
    }
    public record Place(double x,double y,double z,List<Integer> rows) {
        public Place {
            rows=List.copyOf(rows);
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||rows.isEmpty())throw new IllegalArgumentException("Invalid unit counter place");
        }
    }
    public record Snapshot(String dimension,List<Counter> counters,double ground,List<List<Place>> stages) implements CustomPacketPayload {
        public Snapshot(String dimension,List<Counter> counters) {this(dimension,counters,0,List.of());}
        public Snapshot {
            text(dimension,128);
            if(Identifier.tryParse(dimension)==null)throw new IllegalArgumentException("Invalid unit counter dimension");
            counters=List.copyOf(counters);
            if(counters.size()>MAX_ROWS||counters.stream().map(Counter::key).distinct().count()!=counters.size())
                throw new IllegalArgumentException("Invalid unit counter rows");
            stages=stages.stream().map(List::copyOf).toList();var all=java.util.stream.IntStream.range(0,counters.size()).boxed().toList();
            if(!Double.isFinite(ground)||!stages.isEmpty()&&stages.size()!=STAGES||counters.stream().mapToInt(c->c.units().size()).sum()>MAX_UNITS
                    ||stages.stream().anyMatch(places->!places.stream().flatMap(place->place.rows().stream()).sorted().toList().equals(all)))
                throw new IllegalArgumentException("Invalid unit counter places");
        }
        public static final Type<Snapshot> TYPE=new Type<>(Identifier.parse("hoi:unit_hud_v8"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Snapshot> CODEC=StreamCodec.of((b,p)-> {
            b.writeUtf(p.dimension,128);b.writeVarInt(p.counters.size());
            for(var c:p.counters) {
                b.writeUtf(c.stack,128);b.writeUtf(c.country,16);b.writeUtf(c.type,32);b.writeVarInt(c.count);b.writeDouble(c.x);b.writeDouble(c.y);b.writeDouble(c.z);
                b.writeDouble(c.organization);b.writeDouble(c.strength);b.writeVarInt(c.capitals);b.writeEnum(c.status);b.writeEnum(c.allegiance);
                b.writeByte(c.entrenchment);b.writeByte(c.action);b.writeBoolean(c.attrition);b.writeInt(c.color);b.writeVarInt(c.units.size());
                for(var u:c.units) {
                    b.writeUtf(u.id,128);b.writeVarInt(u.formation);b.writeInt(u.color);b.writeFloat(u.organization);b.writeFloat(u.strength);
                    b.writeBoolean(u.training);b.writeByte(u.entrenchment);b.writeByte(u.action);b.writeBoolean(u.attrition);
                }
            }
            b.writeDouble(p.ground);b.writeVarInt(p.stages.size());
            for(var places:p.stages) {
                b.writeVarInt(places.size());
                for(var place:places){b.writeDouble(place.x);b.writeDouble(place.y);b.writeDouble(place.z);b.writeVarInt(place.rows.size());for(int row:place.rows)b.writeVarInt(row);}
            }
        },b->{
            String dimension=b.readUtf(128);int count=size(b,MAX_ROWS),left=MAX_UNITS;
            var rows=new ArrayList<Counter>(count);
            for(int i=0;i<count;i++) {
                var row=new Counter(b.readUtf(128),b.readUtf(16),b.readUtf(32),b.readVarInt(),b.readDouble(),b.readDouble(),b.readDouble(),
                        b.readDouble(),b.readDouble(),b.readVarInt(),b.readEnum(Status.class),b.readEnum(Allegiance.class),b.readByte(),b.readByte(),b.readBoolean(),b.readInt());
                int members=size(b,left);left-=members;var units=new ArrayList<Unit>(members);
                for(int u=0;u<members;u++)units.add(new Unit(b.readUtf(128),b.readVarInt(),b.readInt(),b.readFloat(),b.readFloat(),b.readBoolean(),b.readByte(),b.readByte(),b.readBoolean()));
                rows.add(members==0?row:row.withUnits(units));
            }
            double ground=b.readDouble();var stages=new ArrayList<List<Place>>();
            for(int stage=size(b,STAGES);stage>0;stage--) {
                var places=new ArrayList<Place>();
                for(int place=size(b,count);place>0;place--) {
                    double x=b.readDouble(),y=b.readDouble(),z=b.readDouble();var members=new ArrayList<Integer>();
                    for(int row=size(b,count);row>0;row--)members.add(b.readVarInt());
                    places.add(new Place(x,y,z,members));
                }
                stages.add(places);
            }
            return new Snapshot(dimension,rows,ground,stages);
        });
        private static int size(RegistryFriendlyByteBuf b,int maximum) {
            int size=b.readVarInt();if(size<0||size>maximum)throw new IllegalArgumentException("Too many unit counter rows");return size;
        }
        @Override public Type<Snapshot> type(){return TYPE;}
    }
    private static void pictures(int entrenchment,int action,int color) {
        if(entrenchment<0||entrenchment>2||action<0||action>=Counter.ACTIONS)throw new IllegalArgumentException("Invalid unit counter picture");
        if(color<Counter.NO_COLOR||color>0xffffff)throw new IllegalArgumentException("Invalid unit counter color");
    }
    private static void text(String text,int maximum) {
        if(text==null||text.isBlank()||text.length()>maximum)throw new IllegalArgumentException("Invalid unit counter text");
    }
}
