import java.util.*;
final class EffectTests {
    static Main.Game quiet(){
        Main.Game g=new Main.Game(7);g.points.clear();
        g.commanders=new Commander[]{v->Map.of(),v->Map.of()};
        return g;
    }
    static void run(){
        Main.Game g=quiet();Pos a=new Pos(0,6,11), b=new Pos(0,6,12);
        g.bots.get(2).p=a;g.bots.get(5).p=b;
        g.commanders=new Commander[]{v->Map.of(2,b),v->Map.of(5,a)};
        g.advance();
        var f=g.lastEffects;
        Tests.check(f.size()==2&&f.get(0).equals(new Main.Effect("capture",1,Main.BODY_ON?a:b,2,5))
            && f.get(1).equals(new Main.Effect("jail",0,g.prisons.get(0),2,0)),"swap records legal contact before actual jail arrival");
        Tests.check(g.state().contains("\"effects\":[")&&g.frames.get(0).contains("\"effects\":[]"),"typed effects serialized per tick, reset empty");
        g=quiet();var jail=g.prisons.get(0);
        for(int k=2;k<4;k++){g.bots.get(k).p=jail;g.bots.get(k).jailed=true;}
        g.bots.get(0).p=jail;g.score[1]=2;g.advance();f=g.lastEffects;
        Tests.check(f.equals(List.of(new Main.Effect("rescue",0,jail,2,2),new Main.Effect("rescue",0,jail,3,0)))
            && g.score[0]==2&&g.score[1]==0,"rescues record actual partial and zero transfers in engine order");
        g=quiet();Pos coin=new Pos(0,15,13);if(!Main.open(coin))throw new AssertionError("fixture blocked");g.bots.get(2).p=coin;g.bots.get(7).p=coin;g.points.add(coin);g.advance();
        Tests.check(g.lastEffects.isEmpty()&&g.score[0]==0&&g.score[1]==0&&!g.points.contains(coin),"contested disappearing point produces no scoring effect");
        g=quiet();g.bots.get(2).p=coin;g.bots.get(3).p=coin;g.points.add(coin);g.advance();
        Tests.check(g.lastEffects.equals(List.of(new Main.Effect("point",0,coin,-1,1)))&&g.score[0]==1,"co-located allies produce one credit event for the point");
        g.advance();Tests.check(g.lastEffects.isEmpty(),"non-event tick clears previous frame events");
    }
}
