import java.util.*;

final class ReleaseTests {
    private static final Pos A=new Pos(0,6,11), B=new Pos(0,6,12);
    private static View view(int tick, List<Unit> allies, List<Unit> enemies, List<Pos> points, Pos jail){
        return new View(tick,0,allies,enemies,points,List.of(jail,new Pos(jail.floor(),38-jail.x(),jail.y())),Main.cells);
    }
    public static void run(){
        Commander alternating=v->Map.of(2,v.allies().get(0).pos().equals(A)?B:A);
        Commander guard=new LoopGuard(alternating);
        Map<Integer,Pos> got=Map.of();
        for(int t=0;t<4;t++)got=guard.orders(view(t,List.of(new Unit(2,0,false,false,t%2==0?A:B)),List.of(),List.of(),A));
        Pos alternative=got.get(2);
        Tests.check(Main.neighbors(B).contains(alternative)&&!A.equals(alternative),"persistent ABAB reroutes to a legal tile");
        Tests.check(guard.orders(view(0,List.of(new Unit(2,0,false,false,B)),List.of(),List.of(),A)).get(2).equals(A),
            "loop state resets on a fresh match");
        guard=new LoopGuard(alternating);
        for(int t=0;t<4;t++)got=guard.orders(view(t,List.of(new Unit(2,0,false,false,t%2==0?A:B),
            new Unit(3,0,false,true,A)),List.of(),List.of(),A));
        Tests.check(got.get(2).equals(A),"loop recovery does not interrupt a legal prison entry");
        Pos point=Main.neighbors(B).stream().filter(p->!p.equals(A)&&p.floor()==B.floor()).findFirst().orElseThrow();
        Unit runner=new Unit(2,0,false,false,B), inmate=new Unit(3,0,false,true,A);
        View safe=view(0,List.of(runner,inmate),List.of(),List.of(point),A);
        Tests.check(new RescueFirst().orders(safe).get(2).equals(A),"rescue-first prioritizes an available capture rescue over a point");
        Unit threat=new Unit(5,1,true,false,A);
        View dangerous=view(1,List.of(runner,inmate),List.of(threat),List.of(point),A);
        Tests.check(!A.equals(new RescueFirst().orders(dangerous).get(2)),"rescue-first runner avoids an occupied prison");
        Main.Game g=new Main.Game(LocalServer.DEFAULT_SEED), h=new Main.Game(LocalServer.DEFAULT_SEED);
        g.commanders=new Commander[]{BotProfiles.create("rescue"),BotProfiles.create("rush")};
        h.commanders=new Commander[]{BotProfiles.create("rescue"),BotProfiles.create("rush")};
        while(g.end.isEmpty()){g.advance();h.advance();Tests.checkSilent(g.frames.get(g.tick).equals(h.frames.get(h.tick)),"release reproducibility");}
        Tests.check(g.tick>0&&g.tick<=360&&!g.end.isEmpty(),"rescue and rush finish deterministically through engine");
    }
}
