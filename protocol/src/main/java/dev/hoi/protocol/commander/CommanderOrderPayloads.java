package dev.hoi.protocol.commander;

import dev.hoi.protocol.ProtocolJsonCodec;
import java.util.*;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class CommanderOrderPayloads {
    private static boolean registered;
    private CommanderOrderPayloads() {}
    public record Context(String token,long revision,String country,String dimension,String pending,String hint,String operation) implements CustomPacketPayload {
        public Context(String token,long revision,String country,String dimension,String pending){this(token,revision,country,dimension,pending,"","");}
        public Context {hint=hint==null?"":hint;operation=operation==null?"":operation;UUID.fromString(token);if(revision<0||!country.matches("[A-Z0-9]{3}")||dimension.length()>128||pending.length()>160||hint.length()>160||operation.length()>160||(hint+operation).chars().anyMatch(Character::isISOControl))throw new IllegalArgumentException("Invalid command context");}
        public static final Type<Context> TYPE=new Type<>(Identifier.parse("hoi:commander_context_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Context> CODEC=StreamCodec.of((b,p)->{b.writeUtf(p.token,36);b.writeVarLong(p.revision);b.writeUtf(p.country,3);b.writeUtf(p.dimension,128);b.writeUtf(p.pending,160);if(!p.hint.isEmpty()||!p.operation.isEmpty()){b.writeUtf(p.hint,160);b.writeUtf(p.operation,160);}},b->{String token=b.readUtf(36);long revision=b.readVarLong();String country=b.readUtf(3),dimension=b.readUtf(128),pending=b.readUtf(160);return b.isReadable()?new Context(token,revision,country,dimension,pending,b.readUtf(160),b.readUtf(160)):new Context(token,revision,country,dimension,pending);});
        @Override public Type<Context> type(){return TYPE;}
    }
    public record Command(String token,long revision,String action,List<String> selection,List<CommanderHudPayloads.Ray> rays,String text) implements CustomPacketPayload {
        public static final int TEXT_LIMIT=64;
        public Command(String token,long revision,String action,List<String> selection,List<CommanderHudPayloads.Ray> rays){this(token,revision,action,selection,rays,"");}
        public Command {UUID.fromString(token);text=text==null?"":text;if(revision<0||!action.matches("[A-Z0-9_/]{1,80}")||text.length()>TEXT_LIMIT||text.chars().anyMatch(Character::isISOControl))throw new IllegalArgumentException("Invalid direct command");selection=keys(selection);rays=List.copyOf(rays);if(rays.size()>64)throw new IllegalArgumentException("Too many command rays");}
        public static final Type<Command> TYPE=new Type<>(Identifier.parse("hoi:commander_command_v2"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Command> CODEC=StreamCodec.of((b,p)->{b.writeUtf(p.token,36);b.writeVarLong(p.revision);b.writeUtf(p.action,80);writeKeys(b,p.selection);writeRays(b,p.rays);b.writeUtf(p.text,TEXT_LIMIT);},b->{String token=b.readUtf(36);long revision=b.readVarLong();String action=b.readUtf(80);var keys=readKeys(b);return new Command(token,revision,action,keys,readRays(b),b.readUtf(TEXT_LIMIT));});
        @Override public Type<Command> type(){return TYPE;}
    }
    public record Draft(String token,long revision,long sequence,int turn,List<CommanderHudPayloads.Ray> rays) implements CustomPacketPayload {
        public static final int TURN_LIMIT=64;
        public Draft {UUID.fromString(token);rays=List.copyOf(rays);if(revision<0||sequence<0||turn<0||turn>TURN_LIMIT||rays.isEmpty()||rays.size()>64)throw new IllegalArgumentException("Invalid plan draft");}
        public static final Type<Draft> TYPE=new Type<>(Identifier.parse("hoi:commander_draft_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Draft> CODEC=StreamCodec.of((b,p)->{b.writeUtf(p.token,36);b.writeVarLong(p.revision);b.writeVarLong(p.sequence);b.writeVarInt(p.turn);writeRays(b,p.rays);},b->new Draft(b.readUtf(36),b.readVarLong(),b.readVarLong(),b.readVarInt(),readRays(b)));
        @Override public Type<Draft> type(){return TYPE;}
    }
    public record DraftPlans(String token,long sequence,String hint,List<CommanderHudPayloads.PlanPresentation> plans) implements CustomPacketPayload {
        public DraftPlans {UUID.fromString(token);hint=hint==null?"":hint;plans=CommanderHudPayloads.PlanPresentation.checked(plans);if(sequence<0||hint.length()>160||hint.chars().anyMatch(Character::isISOControl))throw new IllegalArgumentException("Invalid plan draft reply");}
        public static final Type<DraftPlans> TYPE=new Type<>(Identifier.parse("hoi:commander_draft_plans_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf,DraftPlans> CODEC=StreamCodec.of((b,p)->{b.writeUtf(p.token,36);b.writeVarLong(p.sequence);b.writeUtf(p.hint,160);CommanderHudPayloads.PlanPresentation.writeAll(b,p.plans);},b->new DraftPlans(b.readUtf(36),b.readVarLong(),b.readUtf(160),CommanderHudPayloads.PlanPresentation.readAll(b)));
        @Override public Type<DraftPlans> type(){return TYPE;}
    }
    public record Selection(String token,long sequence,List<String> keys) implements CustomPacketPayload {
        public Selection {UUID.fromString(token);if(sequence<0)throw new IllegalArgumentException("Invalid selection sequence");keys=CommanderOrderPayloads.keys(keys);}
        public static final Type<Selection> TYPE=new Type<>(Identifier.parse("hoi:commander_selection_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Selection> CODEC=StreamCodec.of((b,p)->{b.writeUtf(p.token,36);b.writeVarLong(p.sequence);writeKeys(b,p.keys);},b->new Selection(b.readUtf(36),b.readVarLong(),readKeys(b)));
        @Override public Type<Selection> type(){return TYPE;}
    }
    public record DetailPage(String token,long sequence,long generation,int offset,int total,List<CommanderHudPayloads.Member> members) {
        public DetailPage {UUID.fromString(token);members=List.copyOf(members);if(sequence<0||generation<0||offset<0||offset%32!=0||total<0||total>2048||offset>total||members.size()!=Math.min(32,total-offset)||members.stream().map(CommanderHudPayloads.Member::id).distinct().count()!=members.size()||members.stream().anyMatch(m->m.request().mode()!=CommanderHudPayloads.Mode.ARMY_UNITS))throw new IllegalArgumentException("Invalid selected division page");}
    }
    public record Details(String json) implements CustomPacketPayload {
        private static final com.google.gson.Gson JSON=new com.google.gson.Gson();
        public Details {if(json==null||json.length()>1000000||json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>1000000)throw new IllegalArgumentException("Selected division page exceeds byte budget");}
        public static Details of(DetailPage page){return new Details(JSON.toJson(page));}
        public DetailPage page(){return ProtocolJsonCodec.read(JSON,json,DetailPage.class);}
        public static final Type<Details> TYPE=new Type<>(Identifier.parse("hoi:commander_selection_details_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Details> CODEC=StreamCodec.of((b,p)->b.writeUtf(p.json,1000000),b->new Details(b.readUtf(1000000)));
        @Override public Type<Details> type(){return TYPE;}
    }
    public record Check(String token,long revision,long sequence,long request,List<String> armies) implements CustomPacketPayload {
        public Check {UUID.fromString(token);armies=keys(armies);if(revision<0||sequence<0||request<0||armies.size()>160)throw new IllegalArgumentException("Invalid command availability query");}
        public static final Type<Check> TYPE=new Type<>(Identifier.parse("hoi:commander_availability_query_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Check> CODEC=StreamCodec.of((b,p)->{b.writeUtf(p.token,36);b.writeVarLong(p.revision);b.writeVarLong(p.sequence);b.writeVarLong(p.request);writeKeys(b,p.armies);},b->new Check(b.readUtf(36),b.readVarLong(),b.readVarLong(),b.readVarLong(),readKeys(b)));
        @Override public Type<Check> type(){return TYPE;}
    }
    public record Decision(boolean enabled,boolean target,String reason,String details,Boolean warning) {
        public Decision(boolean enabled,boolean target,String reason){this(enabled,target,reason,"");}
        public Decision(boolean enabled,boolean target,String reason,String details){this(enabled,target,reason,details,null);}
        public Decision {details=details==null?"":details;if(details.length()>3000)throw new IllegalArgumentException("Command detail too long");Objects.requireNonNull(reason);if(reason.length()>400||enabled&&!reason.isEmpty()||!enabled&&target)throw new IllegalArgumentException("Invalid command availability");}
    }
    public record Assessment(String token,long revision,long sequence,long request,Map<String,Decision> actions) {
        public Assessment {UUID.fromString(token);actions=Map.copyOf(actions);if(revision<0||sequence<0||request<0||actions.size()>64||actions.keySet().stream().anyMatch(a->!a.matches("[A-Z0-9_/]{1,80}")))throw new IllegalArgumentException("Invalid command assessment");}
    }
    public record Availability(String json) implements CustomPacketPayload {
        private static final com.google.gson.Gson JSON=new com.google.gson.Gson();
        public Availability {if(json==null||json.length()>262144||json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>262144)throw new IllegalArgumentException("Command assessment exceeds byte budget");}
        public static Availability of(Assessment value){return new Availability(JSON.toJson(value));}
        public Assessment assessment(){return ProtocolJsonCodec.read(JSON,json,Assessment.class);}
        public static final Type<Availability> TYPE=new Type<>(Identifier.parse("hoi:commander_availability_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Availability> CODEC=StreamCodec.of((b,p)->b.writeUtf(p.json,262144),b->new Availability(b.readUtf(262144)));
        @Override public Type<Availability> type(){return TYPE;}
    }
    private static void writeRays(RegistryFriendlyByteBuf b,List<CommanderHudPayloads.Ray> rays){b.writeVarInt(rays.size());for(var ray:rays){b.writeDouble(ray.x());b.writeDouble(ray.y());b.writeDouble(ray.z());}}
    private static List<CommanderHudPayloads.Ray> readRays(RegistryFriendlyByteBuf b){int n=b.readVarInt();if(n<0||n>64)throw new IllegalArgumentException("Invalid command rays");var rays=new ArrayList<CommanderHudPayloads.Ray>();for(int i=0;i<n;i++)rays.add(new CommanderHudPayloads.Ray(b.readDouble(),b.readDouble(),b.readDouble()));return rays;}
    private static List<String> keys(List<String> keys){var copy=List.copyOf(keys);if(copy.size()>2048||new HashSet<>(copy).size()!=copy.size()||copy.stream().anyMatch(k->!k.matches("[A-Za-z0-9_:/|.-]{1,160}")))throw new IllegalArgumentException("Invalid command selection");return copy;}
    private static void writeKeys(RegistryFriendlyByteBuf b,List<String> keys){b.writeVarInt(keys.size());keys.forEach(k->b.writeUtf(k,160));}
    private static List<String> readKeys(RegistryFriendlyByteBuf b){int n=b.readVarInt();if(n<0||n>2048)throw new IllegalArgumentException("Invalid command selection count");var keys=new ArrayList<String>();for(int i=0;i<n;i++)keys.add(b.readUtf(160));return keys;}
    public static synchronized void registerPayloadTypes(){if(registered)return;CommanderNavalInvasion.registerPayloadTypes();CommanderParadrop.registerPayloadTypes();PayloadTypeRegistry.clientboundPlay().register(Context.TYPE,Context.CODEC);PayloadTypeRegistry.clientboundPlay().register(Details.TYPE,Details.CODEC);PayloadTypeRegistry.clientboundPlay().register(DraftPlans.TYPE,DraftPlans.CODEC);PayloadTypeRegistry.serverboundPlay().register(Draft.TYPE,Draft.CODEC);PayloadTypeRegistry.clientboundPlay().register(Availability.TYPE,Availability.CODEC);PayloadTypeRegistry.serverboundPlay().registerLarge(Check.TYPE,Check.CODEC,65536);PayloadTypeRegistry.serverboundPlay().registerLarge(Command.TYPE,Command.CODEC,400000);PayloadTypeRegistry.serverboundPlay().registerLarge(Selection.TYPE,Selection.CODEC,400000);registered=true;}
}
