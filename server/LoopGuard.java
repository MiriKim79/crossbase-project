import java.util.*;

/** Keeps built-in demos moving when an unchanged goal causes A-B-A-B.
 * Does not change game rules, observations or student strategies. */
final class LoopGuard implements Commander {
    private final Commander base;
    private final Map<Integer,ArrayDeque<Pos>> recent=new HashMap<>();
    private int last=-1;
    LoopGuard(Commander base){this.base=base;}
    public Map<Integer,Pos> orders(View v){
        if(v.tick()!=last+1)recent.clear();
        last=v.tick();
        Map<Integer,Pos> orders=new LinkedHashMap<>(base.orders(v));
        var hunters=v.visibleEnemies().stream().filter(e->e.seeker()&&!e.jailed()).toList();
        Set<Pos> occupied=new HashSet<>();
        for(Unit u:v.allies())if(!u.jailed())occupied.add(u.pos());
        for(Unit u:v.allies()){
            Pos p=u.pos(), goal=orders.get(u.id());
            if(u.jailed()){recent.remove(u.id());continue;}
            var path=recent.computeIfAbsent(u.id(),k->new ArrayDeque<>());
            if(path.size()==4)path.removeFirst();
            path.addLast(p);
            if(path.size()!=4||goal==null)continue;
            Pos[] q=path.toArray(Pos[]::new);
            if(q[0].equals(q[1])||!q[0].equals(q[2])||!q[1].equals(q[3])||!q[0].equals(Main.step(p,goal,u.seeker())))continue;
            // A prison entry can be a valid immediate rescue. Do not redirect it.
            if(q[0].equals(v.prisons().get(v.team()))&&v.allies().stream().anyMatch(Unit::jailed))continue;
            Pos alternate=null;int best=-1;
            for(Pos n:Main.neighbors(p,u.seeker())){
                if(n.equals(q[0])||occupied.contains(n))continue;
                int safe=threat(n,hunters);
                if(!u.seeker()&&safe<Math.max(2,Math.min(4,threat(q[0],hunters))))continue;
                int value=(u.seeker()?0:Math.min(safe,7)*8)+Main.neighbors(n,u.seeker()).size();
                if(value>best){best=value;alternate=n;}
            }
            if(alternate!=null){orders.put(u.id(),alternate);occupied.add(alternate);path.clear();}
        }
        return orders;
    }
    private static int threat(Pos p,List<Unit> hunters){
        int min=9;for(Unit u:hunters){Pos h=u.pos();
            int d=Math.abs(p.x()-h.x())+Math.abs(p.y()-h.y());
            if(h.floor()!=p.floor()&&!(d==0&&Main.stairs.contains(p)))continue;
            min=Math.min(min,h.floor()==p.floor()?d:1);
        }
        return min;
    }
}
