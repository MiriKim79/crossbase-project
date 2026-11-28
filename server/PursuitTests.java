import java.util.*;

final class PursuitTests {
    private static Pos p(int floor,int x,int y){return new Pos(floor,x,y);}
    private static Pos mirror(Pos p,int t){return t==0?p:new Pos(p.floor(),Main.W-1-p.x(),p.y());}
    private static Main.Game play(int team,Pos seeker,Pos runner,Pos seekTarget,Pos runTarget,boolean block){
        var g=RuleTests.quiet();int lead=team*5,id=(1-team)*5+2;
        for(var u:g.bots)u.p=p(0,1+u.id,5);
        g.bots.get(lead).p=mirror(seeker,team);g.bots.get(id).p=mirror(runner,team);
        if(block)g.bots.get(lead+1).p=mirror(p(runner.floor(),runner.x()-1,runner.y()),team);
        g.commanders[team]=v->block
            ?Map.of(lead,mirror(seekTarget,team),lead+1,mirror(seekTarget,team)):Map.of(lead,mirror(seekTarget,team));
        g.commanders[1-team]=v->Map.of(id,mirror(runTarget,team));
        g.advance();return g;
    }
    static void run(){
        if(!Main.BODY_ON)return;
        Pos h=p(1,6,21),r=p(1,6,20),n=p(1,7,20);
        for(int team=0;team<2;team++){
            var g=play(team,h,r,r,n,false);
            int id=(1-team)*5+2;
            String report=g.state();
            Tests.check(g.bots.get(id).jailed==Main.REACH_ON&&g.score[team]==(Main.REACH_ON?5:0),
                    "R13 side "+team+" exact first edge of seed314 four-cell chase");
            if(Main.REACH_ON)Tests.check(report.indexOf("\"type\":\"capture\"")==report.lastIndexOf("\"type\":\"capture\"")&&report.contains("\"type\":\"capture\""),
                    "R13 side "+team+" follow-through scores once");
            g=play(team,h,r,h,n,false);
            Tests.check(!g.bots.get(id).jailed,"R13 idle seeker cannot reach");
            g=play(team,h,r,r,n,true);
            Tests.check(!g.bots.get(id).jailed,"R13 blocked desired follow-through cannot tag");
            // Ends 1 apart, but seeker step did not enter this runner's pre-move cell.
            g=play(team,p(1,6,21),p(1,7,20),p(1,6,20),p(1,7,20),false);
            Tests.check(!g.bots.get(id).jailed,"R13 unrelated adjacent movement cannot tag");
            g=play(team,p(0,6,13),p(0,7,13),p(0,7,13),p(1,7,13),false);
            Tests.check(!g.bots.get(id).jailed,"R13 runner escaping via stairs cannot be reached across floors");
        }
        if(Main.GATES_ON){
            var g=Main.RUNNER_GATES ? play(0,p(0,15,9),p(0,16,9),p(0,16,9),p(0,17,9),false)
                : play(0,p(0,17,9),p(0,18,9),p(0,18,9),p(0,19,9),false);
            Tests.check(!g.bots.get(7).jailed,"R13 opaque gate cannot be used as a reach endpoint");
        }
        // Direct helper-level test of diagonal and no sharing in a synthetic decision.
        var hbot=new Main.Bot(0,0,true,h);var rbot=new Main.Bot(7,1,false,r);
        var live=List.of(hbot,rbot);
        var old=Map.of(0,h,7,r);
        var after=Map.of(0,r,7,n);
        var impacts=new HashMap<Integer,Pos>();
        View none=new View(0,0,List.of(hbot.unit()),List.of(),List.of(),List.of(),Main.cells);
        PursuitCapture.add(live,old,after,List.of(DecisionTelemetry.Team.capture(none,Map.of(),-1)),impacts);
        Tests.check(impacts.isEmpty(),"R13 contact extension cannot consume an unobserved runner");
        var yes=new View(0,0,List.of(hbot.unit()),List.of(rbot.unit()),List.of(),List.of(),Main.cells);
        PursuitCapture.add(live,old,Map.of(0,r,7,p(1,7,19)),List.of(DecisionTelemetry.Team.capture(yes,Map.of(),-1)),impacts);
        Tests.check(impacts.isEmpty(),"R13 diagonal post-move coordinate is out of reach");
    }
}
