import java.util.*;

/** Optional follow-through tag after all simultaneous movement has settled. */
final class PursuitCapture {
    static void add(List<Main.Bot> live,Map<Integer,Pos> old,Map<Integer,Pos> end,
                    List<DecisionTelemetry.Team> recorded,Map<Integer,Pos> impacts){
        for(var runner:live)if(!runner.seeker&&!impacts.containsKey(runner.id)){
            Pos before=old.get(runner.id),after=end.get(runner.id);
            for(var seeker:live)if(seeker.seeker&&seeker.team!=runner.team){
                Pos start=old.get(seeker.id),finish=end.get(seeker.id);
                // Only the runner whose previous square the seeker successfully followed into.
                if(!finish.equals(before)||!adjoining(start,finish)||!adjoining(finish,after)
                        ||!Main.los(start,finish)||!Main.los(finish,after))continue;
                if(recorded.get(seeker.team).observation().visibleEnemies().stream()
                       .noneMatch(u->u.id()==runner.id&&!u.seeker()&&!u.jailed()))continue;
                impacts.put(runner.id,after);break;
            }
        }
    }
    private static boolean adjoining(Pos a,Pos b){
        return a.floor()==b.floor()&&Math.abs(a.x()-b.x())+Math.abs(a.y()-b.y())==1;
    }
}
