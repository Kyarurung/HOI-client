package dev.hoi.protocol.commander;

import dev.hoi.protocol.dialog.DialogView;
import com.google.gson.Gson;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CommanderTraitTreeTest {
    @Test void optionalBoundedTraitNodesPreserveLegacyTiles() {
        var old=new DialogView.Tile("one","지휘관","","","");var gson=new Gson();var legacy=gson.toJsonTree(old).getAsJsonObject();legacy.remove("traitNode");assertEquals(old,gson.fromJson(legacy,DialogView.Tile.class));
        var node=new DialogView.TraitNode(3,1,true,List.of("winter_specialist"),List.of(),false,true,false,"assignable_terrain_trait");var tile=new DialogView.Tile("winter_expert","동계전 전문가","15","commander/traits/tfrkp/winter_expert","조건\n\n원문",null,"",null,node);assertEquals(tile,gson.fromJson(gson.toJson(tile),DialogView.Tile.class));assertThrows(UnsupportedOperationException.class,()->node.parents().clear());
        var owned=new DialogView.TraitNode(0,0,false,List.of(),List.of(),true,false,false,"",0,List.of(),List.of("구축함","  해군 속도: +10%"));assertEquals(owned,gson.fromJson(gson.toJson(owned),DialogView.TraitNode.class));
        var before=gson.toJsonTree(owned).getAsJsonObject();before.remove("effects");assertEquals(List.of(),gson.fromJson(before,DialogView.TraitNode.class).effects());
        assertThrows(IllegalArgumentException.class,()->new DialogView.TraitNode(0,0,false,List.of(),List.of(),true,false,false,"",0,List.of(),Collections.nCopies(65,"줄")));assertThrows(IllegalArgumentException.class,()->new DialogView.TraitNode(0,0,false,List.of(),List.of(),true,false,false,"",0,List.of(),List.of("가".repeat(501))));
        assertThrows(IllegalArgumentException.class,()->new DialogView.TraitNode(101,0,false,List.of(),List.of(),false,true,true));assertThrows(IllegalArgumentException.class,()->new DialogView.TraitNode(0,0,false,List.of(),List.of(),true,true,true));assertThrows(IllegalArgumentException.class,()->new DialogView.TraitNode(0,0,false,List.of(),List.of(),false,false,true));
    }
}
