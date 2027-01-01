package dev.hoi.client.map.commander;

import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CommanderGroupsTest {
    private static Card card(String id,Mode role,String parent){return new Card(id,id,"","politics/empty/leader","","",1,24,"",role,new Panel(parent,"",null,List.of(),0,List.of(),List.of()));}
    private static View view(List<Card> cards){return new View("KOR","hoi:army",Mode.ARMY,cards);}
    @Test void explicitCollapseSurvivesSelectionRefreshAndIndependentGroupChanges(){
        var a=card("A",Mode.ARMY_GROUP,"");var b=card("B",Mode.ARMY_GROUP,"");var child=card("a",Mode.ASSIGN_ARMY,"A");var state=new CommanderGroups();var view=view(List.of(a,b,child));state.accept(view);assertTrue(state.expanded("A"));state.reveal(a);state.reveal(b);state.toggle(a);state.accept(view);state.reveal(child);assertFalse(state.expanded("A"));assertTrue(state.expanded("B"));assertEquals(List.of(a,b),state.ordered(view,view.cards()));state.accept(view(List.of(b,card("a",Mode.ASSIGN_ARMY,"B"))));assertFalse(state.expanded("A"));assertEquals(List.of("B","a"),state.ordered(view(List.of(b,card("a",Mode.ASSIGN_ARMY,"B"))),List.of(card("a",Mode.ASSIGN_ARMY,"B"),b)).stream().map(Card::id).toList());
    }
    @Test void groupMembersFollowTheirParentOnceAndUnassignedArmiesComeLast(){
        var parent=card("G",Mode.ARMY_GROUP,"");var cards=new ArrayList<Card>();cards.add(card("free",Mode.ASSIGN_ARMY,""));for(int i=0;i<8;i++)cards.add(card("a"+i,Mode.ASSIGN_ARMY,"G"));cards.add(parent);var state=new CommanderGroups();var view=view(cards);state.accept(view);state.reveal(parent);assertEquals(List.of("G","a0","a1","a2","a3","a4","a5","a6","a7","free"),state.ordered(view,cards).stream().map(Card::id).toList());
    }
    @Test void foldedMemberRowsAndGroupColorRemainStableWithoutMutatingSnapshots(){
        var army=card("fleet",Mode.NAVY_FLEET,"");var state=new CommanderGroups();var view=view(List.of(army));state.accept(view);state.toggle(army);int color=state.color("G",view);state.accept(view);assertFalse(state.rowsVisible("fleet"));assertEquals(color,state.color("G",view));assertEquals(List.of(army),state.ordered(view,view.cards()));state.accept(new View("PRK","hoi:army",Mode.ARMY,List.of(army)));assertTrue(state.rowsVisible("fleet"));
    }
    @Test void armyAndDivisionRowsCannotBeFolded(){
        var army=card("army",Mode.ASSIGN_ARMY,"");var state=new CommanderGroups();state.accept(view(List.of(army)));state.toggle(army);assertTrue(state.rowsVisible("army"));assertEquals(List.of(army),state.ordered(view(List.of(army)),List.of(army)));
    }
}
