import java.util.Map;

final class SpeedTests {
    static void run() {
        var start=new Pos(0,14,13);var next=new Pos(0,15,13);
        for(int side=0;side<2;side++){
            var g=RuleTests.quiet();int lead=side*5,run=lead+2;
            var runner=g.bots.get(run);var seeker=g.bots.get(lead);
            runner.p=start; seeker.p=new Pos(0,13,13);
            var seekStart=seeker.p;var seekNext=new Pos(0,12,13);
            g.commanders[side]=v->Map.of(run,runner.p.equals(start)?next:start,lead,seeker.p.equals(seekStart)?seekNext:seekStart);
            int movement=0, seekMovement=0;
            for(int t=0;t<22;t++){
                var a=runner.p;var b=seeker.p;g.advance();
                if(!seeker.p.equals(b))seekMovement++;
                if(!runner.p.equals(a))movement++;
            }
            Tests.check(seekMovement==22,"R14 actual seeker cadence, side "+side);
            Tests.check(movement==(Main.FASTER_SEEKERS?20:22),"R14 actual runner cadence, side "+side);
        }
        for(int id=0;id<5;id++){
            int moved=0;
            for(int tick=0;tick<110;tick++){
                boolean turn=Main.Game.movementTurn(tick,id,id<2);
                Tests.checkSilent(turn==Main.Game.movementTurn(tick,id+5,id<2),"mirrored ID cadence");
                if(turn)moved++;
            }
            Tests.check(moved==(id<2||!Main.FASTER_SEEKERS?110:100),"R14 11:10 movement slots for role ID "+id);
        }
        if(Main.FASTER_SEEKERS){
            var g=RuleTests.quiet();g.tick=10;g.bots.get(2).p=start;
            g.advance(2,next,0,0,0);
            Tests.check(g.bots.get(2).p.equals(start),"R14 direct controls honor cadence");
            g.advance(2,next,0,0,0);
            Tests.check(g.bots.get(2).p.equals(next),"R14 held route resumes next tick");
        }
    }
}
