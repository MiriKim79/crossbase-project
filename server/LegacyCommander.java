import java.util.*;
/** Example only: replace this class or add your own helper classes. No enemy omniscience. */
public class LegacyCommander implements Commander {
 public Map<Integer,Pos> orders(View v){
  Map<Integer,Pos> out=new HashMap<>();
  for(Unit u:v.allies()) { if(u.jailed())continue;
   List<Pos> goals=new ArrayList<>();
   if(u.seeker()) for(Unit e:v.visibleEnemies())if(!e.seeker()&&!e.jailed())goals.add(e.pos());
   if(goals.isEmpty())for(Unit a:v.allies())if(a.jailed())goals.add(a.pos());
   if(goals.isEmpty()&&!u.seeker())goals.addAll(v.visiblePoints());
   Pos goal=goals.stream().min(Comparator.comparingInt(p->distance(u.pos(),p))).orElseGet(()->v.walkable().get(Math.floorMod(u.id()*137+v.tick()/20*71,v.walkable().size())));
   out.put(u.id(),goal);
  } return out;
 }
 static int distance(Pos a,Pos b){return Math.abs(a.x()-b.x())+Math.abs(a.y()-b.y())+Math.abs(a.floor()-b.floor())*20;}
}
