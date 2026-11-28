import java.util.*;
final class BaselineTests {
    static Pos p(int x,int y){return new Pos(0,x,y);}
    static Unit s(int id,int t,Pos p){return new Unit(id,t,true,false,p);}
    static Unit r(int id,int t,Pos p){return new Unit(id,t,false,false,p);}
    static final List<Pos> FLOOR=List.of(p(1,2),p(2,2),p(3,2),p(4,2),p(5,2),p(6,2),p(5,3),p(4,3),p(4,4),p(3,4),p(2,4),p(1,4));
    static View v(int tick,List<Unit>a,List<Unit>e,List<Pos>pt){
        return new View(tick,0,a,e,pt,List.of(p(1,4)),FLOOR,List.of());
    }
    static class Forced extends BaselineCommander {
        final SeekerAction s; final RunnerAction r;
        Forced(SeekerAction s,RunnerAction r){this.s=s;this.r=r;}
        protected SeekerAction chooseSeeker(Unit u,SeekerFacts f){return s;}
        protected RunnerAction chooseRunner(Unit u,RunnerFacts f){return r;}
    }
    static final Map<Integer,BaselineCommander.SeekerFacts> facts=new HashMap<>();
    static void run(){
        Unit seeker=s(0,0,p(5,2)),target=r(7,1,p(3,2));
        var caller=s(1,0,p(1,2));
        var allies=List.of(seeker,caller);
        var earlier=v(0,allies,List.of(r(7,1,p(2,2))),List.of());
        var now=v(1,allies,List.of(target),List.of());
        var noSight=v(2,allies,List.of(),List.of());
        var pursue=new Forced(BaselineCommander.SeekerAction.PURSUE,BaselineCommander.RunnerAction.COLLECT);
        var cut=new Forced(BaselineCommander.SeekerAction.INTERCEPT,BaselineCommander.RunnerAction.COLLECT);
        pursue.orders(earlier);cut.orders(earlier);
        Tests.check(p(4,2).equals(pursue.orders(now).get(0)), "baseline seeker pursuit: visible reachable target");
        Tests.check(p(5,2).equals(cut.orders(now).get(0)), "baseline seeker interception: wait at projected junction, distinct from pursuit on identical observation");
        var freshCut=new Forced(BaselineCommander.SeekerAction.INTERCEPT,BaselineCommander.RunnerAction.COLLECT);
        Tests.check(p(4,2).equals(freshCut.orders(now).get(0)), "baseline intercept fallback when direction history unavailable");
        Tests.check(p(4,2).equals(cut.orders(noSight).get(0)), "baseline seeker search reaches last actually observed cell");
        var defaultAi=new MyCommander();defaultAi.orders(earlier);
        var team=defaultAi.orders(now);
        Tests.check(team.get(0).equals(p(5,2))&&team.get(1).equals(p(2,2)),"cooperation: caller pursues, supporter holds reserved cutoff");
        Tests.check(defaultAi.orders(noSight).get(0).equals(p(4,2)),"lost signal releases the cutoff immediately and enters last-seen search");
        var solo=new MyCommander();
        solo.orders(v(0,List.of(seeker),earlier.visibleEnemies(),List.of()));
        Tests.check(solo.orders(v(1,List.of(seeker),now.visibleEnemies(),List.of())).get(0).equals(p(4,2)),"single seeker pursues without a support assignment");
        var farther=s(6,0,p(5,3));
        var several=List.of(seeker,caller,farther);
        var probe=new BaselineCommander(){
            protected SeekerAction chooseSeeker(Unit u,SeekerFacts f){
                facts.put(u.id(),f);return super.chooseSeeker(u,f);
            }
        };
        probe.orders(v(0,several,earlier.visibleEnemies(),List.of()));
        probe.orders(v(1,several,now.visibleEnemies(),List.of()));
        Tests.check(facts.get(1).leadPursuer()&&facts.get(0).supportRequested()&&facts.get(0).interceptAvailable(),"shared support signal exposes per-role assignment only from team View");
        Tests.check(!facts.get(6).interceptAvailable(),"same junction cannot be booked twice");
        var late=s(0,0,p(4,4));
        var lateSide=List.of(late,caller);
        probe.orders(v(0,lateSide,earlier.visibleEnemies(),List.of()));
        probe.orders(v(1,lateSide,now.visibleEnemies(),List.of()));
        Tests.check(!facts.get(0).interceptAvailable(),"same-or-later arrival cannot be assigned a cutoff");
        probe.orders(v(2,lateSide,List.of(),List.of()));
        Tests.check(!facts.get(0).supportRequested()&&!facts.get(1).supportRequested(),"unseen runner cannot publish current coordinates or a fresh support signal");
        var neverSeen=new BaselineCommander();
        var initial=v(0,allies,List.of(),List.of());
        var here=neverSeen.orders(initial).get(0);
        Tests.check(here!=null&&Main.neighbors(seeker.pos(),true).contains(here)||seeker.pos().equals(here),"baseline seeker search falls back to legal deterministic patrol");
        var group=List.of(r(2,0,p(4,4)),r(3,0,p(3,4)),new Unit(4,0,false,true,p(1,4)));
        var safe=v(0,group,List.of(),List.of(p(4,3)));
        var collect=new Forced(BaselineCommander.SeekerAction.SEARCH,BaselineCommander.RunnerAction.COLLECT);
        var rescue=new Forced(BaselineCommander.SeekerAction.SEARCH,BaselineCommander.RunnerAction.RESCUE);
        var moves=collect.orders(safe);var relief=rescue.orders(safe);
        Tests.check(p(4,3).equals(moves.get(2)), "baseline runner collects a visible point");
        Tests.check(p(2,4).equals(relief.get(3))&&p(4,3).equals(relief.get(2)), "baseline runner rescue: exactly one nearest viable runner, other keeps collecting");
        var hot=v(0,group,List.of(s(5,1,p(1,4))),List.of(p(4,3)));
        Tests.check(p(4,3).equals(new Forced(BaselineCommander.SeekerAction.SEARCH,BaselineCommander.RunnerAction.RESCUE).orders(hot).get(2)), "baseline unsafe rescue assignment suppressed");
        var threatened=v(0,List.of(r(2,0,p(3,2))),List.of(s(5,1,p(2,2))),List.of(p(2,2)));
        var evade=new MyCommander();
        Tests.check(p(4,2).equals(evade.orders(threatened).get(2)), "baseline runner evasion overrides a point at a known seeker");
        for(int t=1;t<=3;t++){
            var lost=v(t,threatened.allies(),List.of(),threatened.visiblePoints());
            Tests.check((t<3?p(4,2):p(2,2)).equals(evade.orders(lost).get(2)), "baseline evade hysteresis quiet tick "+t);
        }
        var gate=p(2,2);
        var gateView=new View(0,0,List.of(r(2,0,p(3,2))),List.of(s(5,1,gate)),List.of(),List.of(),List.of(p(1,2),p(3,2),p(4,2)),List.of(gate));
        Tests.check(p(4,2).equals(new MyCommander().orders(gateView).get(2)),"baseline threat paths include seeker-only gate; runner path excludes it");
        var isolated=v(0,allies,List.of(r(7,1,p(20,20))),List.of());
        Tests.check(new MyCommander().orders(isolated).equals(new MyCommander().orders(initial)),"baseline unreachable target equals no visible reachable target");
    }
}
