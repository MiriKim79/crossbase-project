import java.util.*;
final class DemoTests {
    public static void main(String[] args){
        Main.Game g=new Main.Game(20261116);
        // Adjacent facing units on the transport lane. The runner must avoid
        // both waiting (the seeker can arrive) and swapping into the seeker.
        Unit runner=new Unit(2,0,false,false,new Pos(0,16,13));
        Unit hunter=new Unit(5,1,true,false,new Pos(0,17,13));
        var v=new View(1,0,List.of(runner),List.of(hunter),List.of(hunter.pos()),g.prisons,Main.cells);
        Pos step=new DemoCommander().orders(v).get(2);
        Tests.check(Main.neighbors(runner.pos()).contains(step) &&
             !step.equals(hunter.pos())&&!Main.neighbors(hunter.pos()).contains(step),
             "visible pursuit overrides point and avoids immediate catch");
        while(g.end.isEmpty())g.advance();
        Tests.check(Main.GATES_ON||Main.BODY_ON?g.tick>0&&g.tick<=360&&!g.end.isEmpty():g.tick==360&&g.score[0]==29&&g.score[1]==25,"default demo completes");
    }
}
