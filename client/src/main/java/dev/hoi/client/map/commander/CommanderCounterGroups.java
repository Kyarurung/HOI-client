package dev.hoi.client.map.commander;

import dev.hoi.protocol.commander.CommanderBattlePayloads.Marker;
import dev.hoi.protocol.unit.UnitHud.*;
import dev.hoi.protocol.unit.UnitHudHover;
import java.util.*;

final class CommanderCounterGroups {
    static final double PROVINCE=90,STATE=180,REGION=350,COARSE=200,SPLIT=120;
    static final int SPLIT_LIMIT=12;
    private static final double COUNTER=61/1440.0;
    private static final int UNIT=10,MISSION=13,REPORT=19,BATTLE=20,STRATEGIC_MISSION=29,AIR_BASE=30,HOVERED=5;
    record Zoom(int stage,boolean coarse,boolean split) {
        static Zoom of(double height,String dimension,int chosen) {
            return new Zoom(height>=REGION?3:height>=STATE?2:height>=PROVINCE?1:0,height>COARSE||dimension.startsWith("hoi:atlas_navy_")||dimension.startsWith("hoi:atlas_air_"),
                    height<SPLIT&&chosen>0&&chosen<=SPLIT_LIMIT);
        }
    }
    record Line(Counter counter,int priority,boolean coarse,boolean selected,List<String> keys,List<String> hover) {}
    record Spot(double x,double y,double z,int priority,List<List<Line>> columns,List<Counter> rows) {}
    record MapIcon(List<Marker> markers) {}
    record Seen(Object icon,int priority,double depth,float x,float y) {}
    interface MapHit {boolean contains(double x,double y);}
    private record Member(int index,Counter row,Unit unit,String key) {
        boolean division(){return unit!=null&&!row.navy();}
    }
    private record Key(String country,boolean selected,String kind,boolean idle,int formation) {}
    private CommanderCounterGroups() {}
    static double height(double blocks,double fov,double counter) {
        return 4*blocks*Math.tan(Math.toRadians(fov)/2)/Math.tan(Math.toRadians(22.5))*counter/COUNTER;
    }
    static int priority(Spot spot,String hovered) {
        return spot.priority()+(spot.rows().stream().anyMatch(row->row.stack().equals(hovered))?HOVERED:0);
    }
    private static int priority(Counter row,Set<List<Object>> carriers) {return row.air()&&!carriers.contains(deck(row))?AIR_BASE:UNIT;}
    private static List<Object> deck(Counter row) {return List.of(row.country(),row.x(),row.y(),row.z());}
    static int priority(MapIcon icon,String dimension,String hovered) {
        return switch(icon.markers().getFirst().kind()) {
            case LAND,NAVAL -> BATTLE;
            case RESULT -> REPORT;
            case MISSION -> dimension.startsWith("hoi:atlas_navy_")?STRATEGIC_MISSION:MISSION;
            case AIR_MISSION -> STRATEGIC_MISSION;
        }+(icon.markers().stream().anyMatch(marker->marker.id().equals(hovered))?HOVERED:0);
    }
    static List<MapIcon> icons(List<Marker> markers) {
        var icons=new LinkedHashMap<Object,List<Marker>>();
        for(var marker:markers)icons.computeIfAbsent(marker.kind().mission()?List.of(marker.kind(),marker.x(),marker.y(),marker.z()):new Object(),key->new ArrayList<>()).add(marker);
        return icons.values().stream().map(MapIcon::new).toList();
    }
    static List<Seen> order(List<Seen> seen) {
        return seen.reversed().stream().sorted(Comparator.comparingInt(Seen::priority).thenComparing(Comparator.comparingDouble(Seen::depth).reversed())).toList();
    }
    static MapHit top(List<MapHit> drawn,double x,double y) {return drawn.reversed().stream().filter(icon->icon.contains(x,y)).findFirst().orElse(null);}
    static List<Spot> of(Snapshot snapshot,Zoom zoom,Set<String> chosen,String only) {
        var rows=snapshot.counters();var result=new LinkedHashMap<List<Double>,Map<String,List<Line>>>();var sources=new HashMap<List<Double>,Map<Integer,List<Counter>>>();boolean near=snapshot.stages().isEmpty();
        var carriers=new HashSet<List<Object>>();for(var row:rows)if(row.type().equals("navy_carrier"))carriers.add(deck(row));
        var level=near?new Zoom(0,false,false):zoom;
        for(var place:level.stage()==0?places(rows):snapshot.stages().get(level.stage()-1)) {
            var shown=place.rows().stream().filter(index->only.isEmpty()||rows.get(index).air()||rows.get(index).country().equals(only)).toList();if(shown.isEmpty())continue;
            var lines=new LinkedHashMap<Key,List<Member>>();var at=List.of(place.x(),place.y(),place.z());var source=sources.computeIfAbsent(at,key->new TreeMap<>());
            for(int index:shown) {
                var row=rows.get(index);String name=row.key();source.computeIfAbsent(priority(row,carriers),key->new ArrayList<>()).add(row);
                for(var unit:row.units().isEmpty()?Collections.<Unit>singletonList(null):row.units()) {
                    var member=new Member(index,row,unit,unit==null||row.navy()?name:"unit/"+unit.id());lines.computeIfAbsent(key(member,level,chosen),key->new ArrayList<>()).add(member);
                }
            }
            var column=result.computeIfAbsent(at,key->new LinkedHashMap<>()).computeIfAbsent(rows.get(shown.getFirst()).country(),key->new ArrayList<>());
            lines.forEach((key,members)->column.add(new Line(counter(members),priority(members.getFirst().row(),carriers),level.coarse()&&!members.getFirst().row().air(),key.selected(),members.stream().map(Member::key).toList(),hover(members))));
        }
        var spots=new ArrayList<Spot>();
        result.forEach((at,columns)->{
            var lines=columns.values().stream().map(List::copyOf).toList();
            sources.get(at).forEach((priority,source)->spots.add(new Spot(at.get(0),at.get(1),at.get(2),priority,lines,List.copyOf(source))));
        });
        return List.copyOf(spots);
    }
    private static List<Place> places(List<Counter> rows) {
        var result=new LinkedHashMap<List<Object>,List<Integer>>();
        for(int i=0;i<rows.size();i++){var row=rows.get(i);result.computeIfAbsent(List.of(row.x(),row.y(),row.z(),row.country(),row.navy(),row.air()),key->new ArrayList<>()).add(i);}
        return result.values().stream().map(members->{var first=rows.get(members.getFirst());return new Place(first.x(),first.y(),first.z(),members);}).toList();
    }
    private static Key key(Member member,Zoom zoom,Set<String> chosen) {
        var row=member.row();boolean selected=chosen.contains(member.key())||row.navy()&&chosen.contains("navy/"+row.stack());
        if(row.air()||selected&&zoom.split()||!zoom.coarse()&&row.allegiance()==Allegiance.OURS&&member.unit()==null)return new Key(row.country(),selected,member.key(),false,0);
        if(zoom.coarse())return new Key(row.country(),selected,"",false,0);
        if(row.allegiance()!=Allegiance.OURS)return new Key(row.country(),selected,row.navy()?"":row.type(),false,0);
        return new Key(row.country(),selected,row.navy()?"":row.type(),row.navy()||member.unit().action()==Counter.NO_ACTION,member.unit().formation());
    }
    private static Counter counter(List<Member> members) {
        var first=members.getFirst().row();
        if(members.stream().allMatch(member->member.index()==members.getFirst().index())&&(members.size()==first.units().size()||first.units().isEmpty()))return first;
        var unknown=members.stream().map(Member::row).filter(Counter::unknown).findFirst();if(unknown.isPresent())return unknown.get();
        int count=0,capitals=0,weight=0,action=-1;double organization=0,strength=0;boolean training=false,attrition=false,dug=false,full=true;
        for(var member:members) {
            var row=member.row();var unit=member.unit();boolean division=member.division();int amount=division?1:row.count(),share=row.navy()?1:amount;
            count+=amount;capitals+=row.capitals();weight+=share;
            organization+=share*(division?unit.organization():row.organization());strength+=share*(division?unit.strength():row.strength());
            training|=division?unit.training():row.status()==Status.TRAINING;attrition|=division?unit.attrition():row.attrition();
            int now=division?unit.action():row.action(),depth=division?unit.entrenchment():row.entrenchment();
            action=action<0||action==now?now:0;if(depth>0){dug=true;full&=depth==2;}
        }
        return new Counter(first.stack(),first.country(),first.type(),count,first.x(),first.y(),first.z(),Math.clamp(organization/weight,0,1),Math.clamp(strength/weight,0,1),capitals,training?Status.TRAINING:Status.IDLE,
                first.allegiance(),dug&&!training&&action==Counter.NO_ACTION?full?2:1:0,first.navy()&&action==0?Counter.NO_ACTION:action,attrition,members.getFirst().unit()==null?first.color():members.getFirst().unit().color());
    }
    private static List<String> hover(List<Member> members) {
        var rows=new LinkedHashMap<Integer,List<Member>>();for(var member:members)rows.computeIfAbsent(member.index(),key->new ArrayList<>()).add(member);
        var keys=new ArrayList<String>();int characters=0;
        for(var row:rows.values())for(String key:row.size()==row.getFirst().row().units().size()?List.of(row.getFirst().row().key()):row.stream().map(Member::key).toList()) {
            characters+=key.length();if(keys.size()==UnitHudHover.MAX_KEYS||characters>UnitHudHover.MAX_CHARACTERS)return List.copyOf(keys);
            keys.add(key);
        }
        return List.copyOf(keys);
    }
}
