import java.util.*;

/** Reference actions for the bundled Crossbase map. Match state comes only from View. */
class BaselineCommander implements Commander {
    public enum SeekerAction { PURSUE, INTERCEPT, SEARCH }
    public enum RunnerAction { COLLECT, RESCUE, EVADE }
    public record SeekerFacts(boolean targetVisible, boolean interceptAvailable, int lastSeenAge,
                              boolean supportRequested, boolean leadPursuer) {
        public SeekerFacts(boolean targetVisible,boolean interceptAvailable,int lastSeenAge) {
            this(targetVisible,interceptAvailable,lastSeenAge,false,false);
        }
    }
    /** A one-tick assignment, regenerated only while the runner is in this team's View. */
    private record SupportSignal(int caller, int target, int tick) {}
    private record PursuitPlan(SupportSignal signal, Map<Integer,Pos> intercepts) {}
    public record RunnerFacts(int nearestVisibleSeeker, int safeTicks, boolean evading, boolean rescueAssigned) {}
    private record Seen(Pos pos, Pos previous, int tick) {}
    private record Nodes(List<Pos> cells, Map<Pos,List<Pos>> edges) {}
    private record Route(int distance, Pos first) {}
    private static final int MISSING = Integer.MAX_VALUE / 4;
    private static final int ENTER = 4, EXIT = 6, SAFE_TICKS = 3, SEARCH_TICKS = 8;
    private static final Comparator<Pos> CELL = Comparator.comparingInt(Pos::floor).thenComparingInt(Pos::x).thenComparingInt(Pos::y);
    private final Map<Integer,Seen> seen = new HashMap<>();
    private final Map<Integer,RunnerFacts> runnerMemory = new HashMap<>();
    private List<Pos> threatMemory = List.of(), map, gates, runnerGates;
    private Nodes runnerGraph, seekerGraph;
    private int lastTick = -1, lastTeam = -1;
    private SupportSignal signal;

    protected SeekerAction chooseSeeker(Unit unit, SeekerFacts facts) {
        if (!facts.targetVisible()) return SeekerAction.SEARCH;
        return facts.interceptAvailable() ? SeekerAction.INTERCEPT : SeekerAction.PURSUE;
    }
    protected RunnerAction chooseRunner(Unit unit, RunnerFacts facts) {
        if (facts.evading()) return RunnerAction.EVADE;
        return facts.rescueAssigned() ? RunnerAction.RESCUE : RunnerAction.COLLECT;
    }

    public final Map<Integer,Pos> orders(View v) {
        if (v.team()!=lastTeam || v.tick()!=lastTick+1) {
            seen.clear(); runnerMemory.clear(); threatMemory = List.of(); signal=null;
        }
        lastTeam=v.team(); lastTick=v.tick();
        if (!v.walkable().equals(map) || !v.seekerOnly().equals(gates) || !v.runnerOnly().equals(runnerGates)) {
            map=List.copyOf(v.walkable()); gates=List.copyOf(v.seekerOnly());
            runnerGates=List.copyOf(v.runnerOnly());
            runnerGraph=graph(map, runnerGates); seekerGraph=graph(map, gates);
            seen.clear(); runnerMemory.clear(); threatMemory = List.of(); signal=null;
        }
        var run = new HashMap<Pos,Map<Pos,Route>>();
        var seek = new HashMap<Pos,Map<Pos,Route>>();
        var targets=v.visibleEnemies().stream().filter(e->!e.seeker()&&!e.jailed()).sorted(Comparator.comparingInt(Unit::id)).toList();
        for (Unit target:targets) {
            Seen old=seen.get(target.id());
            seen.put(target.id(),new Seen(target.pos(),old!=null&&old.tick()==v.tick()-1?old.pos():null,v.tick()));
        }
        for(Unit e:v.visibleEnemies())if(e.jailed())seen.remove(e.id());
        seen.values().removeIf(s->v.tick()-s.tick()>SEARCH_TICKS);
        var threats=v.visibleEnemies().stream().filter(e->e.seeker()&&!e.jailed()).map(Unit::pos).sorted(CELL).toList();
        if(!threats.isEmpty())threatMemory=threats;
        var threatRoutes=threats.stream().map(p->seek.computeIfAbsent(p,k->routes(seekerGraph,k))).toList();
        var evadeRoutes=threatMemory.stream().map(p->seek.computeIfAbsent(p,k->routes(seekerGraph,k))).toList();
        var units=v.allies().stream().filter(u->!u.jailed()).sorted(Comparator.comparingInt(Unit::id)).toList();
        PursuitPlan plan = coordinate(v,units,targets,seek);
        var prisoners=v.allies().stream().filter(Unit::jailed).map(Unit::pos).distinct().sorted(CELL).toList();
        var current = new HashMap<Integer,RunnerFacts>();
        Unit rescuer=null; Pos jail=null; int bestRescue=MISSING;
        for(Unit u:units)if(!u.seeker()) {
            int danger=threatDistance(threatRoutes,u.pos());
            var old=runnerMemory.get(u.id());
            int quiet=danger>EXIT?Math.min(SAFE_TICKS,old==null?1:old.safeTicks()+1):0;
            boolean evade=danger<=ENTER||(old!=null&&old.evading()&&quiet<SAFE_TICKS);
            current.put(u.id(),new RunnerFacts(danger==MISSING?-1:danger,quiet,evade,false));
            if(evade) continue;
            var nav=run.computeIfAbsent(u.pos(),p->routes(runnerGraph,p));
            for(Pos goal:prisoners) {
                Route route=nav.get(goal);
                if(route!=null&&route.distance()<bestRescue&&threatDistance(threatRoutes,goal)>EXIT
                        &&threatDistance(threatRoutes,route.first())>ENTER) {
                    rescuer=u; jail=goal; bestRescue=route.distance();
                }
            }
        }
        runnerMemory.clear();
        var result=new LinkedHashMap<Integer,Pos>(); var claimed=new HashSet<Pos>();
        for(Unit u:units) {
            var nav=u.seeker()?seek.computeIfAbsent(u.pos(),p->routes(seekerGraph,p)):run.computeIfAbsent(u.pos(),p->routes(runnerGraph,p));
            Pos goal;
            if(u.seeker()) {
                boolean lead=plan.signal()!=null&&plan.signal().caller()==u.id();
                Unit target=lead?targetById(targets,plan.signal().target()):nearestTarget(targets,nav);
                Pos cut=plan.intercepts().get(u.id());
                int age=seen.values().stream().mapToInt(s->v.tick()-s.tick()).min().orElse(-1);
                goal=switch(chooseSeeker(u,new SeekerFacts(target!=null,cut!=null,age,plan.signal()!=null,lead))) {
                    case INTERCEPT -> cut!=null?cut:target!=null?target.pos():search(v,u,nav);
                    case PURSUE -> target!=null?target.pos():search(v,u,nav);
                    case SEARCH -> search(v,u,nav);
                };
            }else {
                RunnerFacts info=current.get(u.id());
                boolean assigned=u.equals(rescuer);
                var facts=new RunnerFacts(info.nearestVisibleSeeker(),info.safeTicks(),info.evading(),assigned);
                runnerMemory.put(u.id(),facts);
                goal=switch(chooseRunner(u,facts)) {
                    case EVADE -> evade(v,u,threatRoutes.isEmpty()?evadeRoutes:threatRoutes);
                    case RESCUE -> assigned?jail:collect(v,u,nav,claimed);
                    case COLLECT -> collect(v,u,nav,claimed);
                };
            }
            var route=nav.get(goal);
            result.put(u.id(),route==null?u.pos():route.first());
        }
        return result;
    }
    private PursuitPlan coordinate(View v,List<Unit> units,List<Unit> targets,Map<Pos,Map<Pos,Route>> seek) {
        List<Unit> seekers=units.stream().filter(Unit::seeker).toList();
        Unit lead=null,target=null;
        if(signal!=null&&signal.tick()==v.tick()-1) {
            target=targetById(targets,signal.target());
            for(Unit u:seekers)if(u.id()==signal.caller())lead=u;
            if(lead==null||target==null||!pathFor(seek,lead).containsKey(target.pos())){lead=null;target=null;}
        }
        if(lead==null) {
            int best=MISSING; boolean direct=false;
            for(Unit u:seekers) for(Unit observed:targets){
                int distance=distance(pathFor(seek,u),observed.pos());if(distance==MISSING)continue;
                boolean personal=u.pos().floor()==observed.pos().floor()
                        &&Math.hypot(u.pos().x()-observed.pos().x(),u.pos().y()-observed.pos().y())<=7
                        &&Main.los(u.pos(),observed.pos());
                if(lead==null||(personal&&!direct)||(personal==direct&&distance<best)){
                    lead=u;target=observed;best=distance;direct=personal;
                }
            }
        }
        if(lead==null){signal=null;return new PursuitPlan(null,Map.of());}
        signal=new SupportSignal(lead.id(),target.id(),v.tick());
        Map<Integer,Pos> assigned=new HashMap<>();
        Set<Pos> checkpoints=new HashSet<>(),steps=new HashSet<>();
        var leadRoute=pathFor(seek,lead).get(target.pos());
        steps.add(leadRoute.first());steps.add(lead.pos());
        for(Unit u:seekers)if(u.id()!=lead.id()){
            var nav=pathFor(seek,u);
            Pos cut=intercept(seen.get(target.id()),nav,checkpoints,steps);
            if(cut!=null){
                assigned.put(u.id(),cut);
                checkpoints.add(cut);steps.add(nav.get(cut).first());
            }
        }
        return new PursuitPlan(signal,Map.copyOf(assigned));
    }
    private Map<Pos,Route> pathFor(Map<Pos,Map<Pos,Route>> seek,Unit u){
        return seek.computeIfAbsent(u.pos(),p->routes(seekerGraph,p));
    }
    private static Unit targetById(List<Unit> targets,int id){
        return targets.stream().filter(x->x.id()==id).findFirst().orElse(null);
    }
    private static Unit nearestTarget(List<Unit> targets,Map<Pos,Route> nav){
        return targets.stream().filter(x->nav.containsKey(x.pos())).min(Comparator.comparingInt(x->distance(nav,x.pos()))).orElse(null);
    }
    private Pos intercept(Seen target,Map<Pos,Route> nav,Set<Pos> checkpoints,Set<Pos> steps) {
        if(target==null||target.previous()==null||target.previous().floor()!=target.pos().floor())return null;
        Pos p=target.pos(),q=target.previous();
        int dx=p.x()-q.x(),dy=p.y()-q.y();
        if(Math.abs(dx)+Math.abs(dy)!=1)return null;
        for(int i=1;i<=6;i++){
            p=new Pos(p.floor(),p.x()+dx,p.y()+dy);
            var exits=runnerGraph.edges().get(p); if(exits==null)break;
            boolean turn=exits.stream().anyMatch(n->n.floor()!=target.pos().floor())||exits.size()>=3;
            Route route=nav.get(p);
            if(turn&&route!=null&&route.distance()<i&&!checkpoints.contains(p)&&!steps.contains(route.first()))return p;
        }
        return null;
    }
    private Pos search(View v,Unit u,Map<Pos,Route> nav) {
        return seen.entrySet().stream().filter(e->nav.containsKey(e.getValue().pos())&&!u.pos().equals(e.getValue().pos()))
            .min(Comparator.<Map.Entry<Integer,Seen>>comparingInt(e->-e.getValue().tick())
                    .thenComparingInt(e->distance(nav,e.getValue().pos())).thenComparingInt(Map.Entry::getKey))
            .map(e->e.getValue().pos()).orElseGet(()->patrol(v,u,nav,seekerGraph));
    }
    private Pos collect(View v,Unit u,Map<Pos,Route> nav,Set<Pos> claimed) {
        return v.visiblePoints().stream().filter(p->nav.containsKey(p)&&!claimed.contains(p))
                .min(Comparator.<Pos>comparingInt(p->distance(nav,p)).thenComparing(CELL))
                .map(p->{claimed.add(p);return p;}).orElseGet(()->patrol(v,u,nav,runnerGraph));
    }
    private Pos evade(View v,Unit u,List<Map<Pos,Route>> threats) {
        if(threats.isEmpty())return u.pos();
        var occupied=v.knownOccupied();
        Pos best=u.pos(); int score=threatDistance(threats,best);
        for(Pos p:runnerGraph.edges().getOrDefault(u.pos(),List.of()))if(!occupied.contains(p)){
            int safety=threatDistance(threats,p);
            if(safety>score){best=p;score=safety;}
        }
        return best;
    }
    private static Pos patrol(View v,Unit u,Map<Pos,Route> nav,Nodes g) {
        int n=g.cells().size(),start=Math.floorMod(u.id()*137+(v.tick()/20)*71,Math.max(1,n));
        for(int i=0;i<n;i++){Pos p=g.cells().get((start+i)%n);if(nav.containsKey(p))return p;}
        return u.pos();
    }
    private static int threatDistance(List<Map<Pos,Route>> paths,Pos p) {
        int best=MISSING;for(var d:paths)best=Math.min(best,distance(d,p));return best;
    }
    private static int distance(Map<Pos,Route> nav,Pos p) { Route r=nav.get(p);return r==null?MISSING:r.distance(); }
    private static Nodes graph(List<Pos> main,List<Pos> gates){
        var walk = new TreeSet<>(CELL);walk.addAll(main);walk.addAll(gates);
        var edges=new HashMap<Pos,List<Pos>>();
        for(Pos p:walk){
            int f=p.floor(),x=p.x(),y=p.y();var n=new ArrayList<Pos>();
            for(Pos q:List.of(new Pos(f,x+1,y),new Pos(f,x-1,y),new Pos(f,x,y+1),new Pos(f,x,y-1)))
                if(walk.contains(q))n.add(q);
            // L/R are public stair tiles in the bundled arena, independent of match state.
            if(f>=0&&f<MapData.ROWS.length&&y>=0&&y<MapData.ROWS[f].length&&x>=0&&x<MapData.ROWS[f][y].length()){
                char tile=MapData.ROWS[f][y].charAt(x);Pos other=new Pos(1-f,x,y);
                if((tile=='L'||tile=='R')&&walk.contains(other))n.add(other);
            }
            edges.put(p,List.copyOf(n));
        }
        return new Nodes(List.copyOf(walk),edges);
    }
    private static Map<Pos,Route> routes(Nodes g,Pos start) {
        var out=new HashMap<Pos,Route>();
        if(!g.edges().containsKey(start))return out;
        var queue=new ArrayDeque<Pos>();queue.add(start);out.put(start,new Route(0,start));
        while(!queue.isEmpty()){
            Pos p=queue.removeFirst();Route from=out.get(p);
            for(Pos n:g.edges().get(p))if(!out.containsKey(n)){
                out.put(n,new Route(from.distance()+1,from.distance()==0?n:from.first()));queue.addLast(n);
            }
        }
        return out;
    }
}
