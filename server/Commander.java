import java.util.*;
/** Students implement only this interface; helper classes are unrestricted. */
public interface Commander { Map<Integer,Pos> orders(View view); }
record Pos(int floor,int x,int y) {}
record Unit(int id,int team,boolean seeker,boolean jailed,Pos pos) {}
record View(int tick,int team,List<Unit> allies,List<Unit> visibleEnemies,List<Pos> visiblePoints,List<Pos> prisons,
            List<Pos> walkable,List<Pos> seekerOnly,List<Pos> runnerOnly) {
    View(int tick,int team,List<Unit> allies,List<Unit> visibleEnemies,List<Pos> visiblePoints,List<Pos> prisons,List<Pos> walkable,List<Pos> seekerOnly){
        this(tick,team,allies,visibleEnemies,visiblePoints,prisons,walkable,seekerOnly,List.of());
    }
    View(int tick,int team,List<Unit> allies,List<Unit> visibleEnemies,List<Pos> visiblePoints,List<Pos> prisons,List<Pos> walkable){
        this(tick,team,allies,visibleEnemies,visiblePoints,prisons,walkable,List.of());
    }
    boolean canEnter(Pos p,boolean seeker){return walkable.contains(p)||(seeker?seekerOnly:runnerOnly).contains(p);}
    List<Pos> walkableFor(Unit u){
        var special=u.seeker()?seekerOnly:runnerOnly;
        if(special.isEmpty())return walkable;
        var cells=new ArrayList<>(walkable);cells.addAll(special);return List.copyOf(cells);
    }
    /** The visible active units only, not unknown opposing bodies or jailed runners. */
    Set<Pos> knownOccupied(){
        var cells=new HashSet<Pos>();
        for(Unit u:allies)if(!u.jailed())cells.add(u.pos());
        for(Unit u:visibleEnemies)if(!u.jailed())cells.add(u.pos());
        return Set.copyOf(cells);
    }
}
