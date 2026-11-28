import java.util.*;

/** Assigns one safe rescuer before point collection; the rest keep their roles. */
final class RescueFirst implements Commander {
    private final Commander base=new RushRunner();
    private Pos previousJail;
    private Map<Pos,Integer> prison,seekerPrison;
    public Map<Integer,Pos> orders(View v){
        if(v.allies().stream().noneMatch(Unit::jailed))return base.orders(v);
        // Suppress the stock rescue assignment: there is exactly one designated rescuer.
        View collectionView=new View(v.tick(),v.team(),v.allies().stream().filter(u->!u.jailed()).toList(),
            v.visibleEnemies(),v.visiblePoints(),v.prisons(),v.walkable(),v.seekerOnly(),v.runnerOnly());
        Map<Integer,Pos> out=new LinkedHashMap<>(base.orders(collectionView));
        Pos jail=v.prisons().get(v.team());
        if(!jail.equals(previousJail)){prison=distances(List.of(jail),Integer.MAX_VALUE,false);seekerPrison=distances(List.of(jail),Integer.MAX_VALUE,true);previousJail=jail;}
        Map<Pos,Integer> danger=distances(v.visibleEnemies().stream()
            .filter(e->e.seeker()&&!e.jailed()).map(Unit::pos).toList(),4,true);
        Unit picked=null;Pos chosen=null;int best=Integer.MAX_VALUE;
        for(Unit u:v.allies()){
            if(u.jailed())continue;
            var path=u.seeker()?seekerPrison:prison;
            int d=path.getOrDefault(u.pos(),9999);
            Pos step=u.pos();
            if(d>0)step=Main.neighbors(u.pos(),u.seeker()).stream().filter(p->path.getOrDefault(p,9999)<d)
                .filter(p->u.seeker()||danger.getOrDefault(p,9999)>2)
                .min(Comparator.comparingInt(p->path.getOrDefault(p,9999))).orElse(null);
            if(step==null||(!u.seeker()&&(danger.getOrDefault(u.pos(),9999)<=3||danger.getOrDefault(jail,9999)<=4)))continue;
            int cost=d+(u.seeker()?0:4);
            if(cost<best){best=cost;picked=u;chosen=step;}
        }
        if(picked!=null)out.put(picked.id(),chosen);
        return out;
    }
    private static Map<Pos,Integer> distances(List<Pos> sources,int limit,boolean seeker){
        Map<Pos,Integer> d=new HashMap<>();Queue<Pos> q=new ArrayDeque<>();
        for(Pos p:sources)if(d.putIfAbsent(p,0)==null)q.add(p);
        while(!q.isEmpty()){
            Pos p=q.remove();int next=d.get(p)+1;if(next>limit)continue;
            for(Pos n:Main.neighbors(p,seeker))if(d.putIfAbsent(n,next)==null)q.add(n);
        }
        return d;
    }
}
