import java.util.*;

/** Exhibition opponent: uses only own team's View and the public static map. */
final class DemoCommander implements Commander {
    private static final List<Pos> CELLS = List.copyOf(Main.allCells);
    private static final Map<Pos,Integer> IDX = new HashMap<>();
    private static final int[][] NEXT, DIST, SNEXT, SDIST;
    static {
        int n=CELLS.size();
        for(int i=0;i<n;i++) IDX.put(CELLS.get(i),i);
        NEXT=new int[n][]; DIST=new int[n][n];SNEXT=new int[n][];SDIST=new int[n][n];
        for(int i=0;i<n;i++) NEXT[i]=Main.neighbors(CELLS.get(i)).stream().mapToInt(IDX::get).toArray();
        for(int i=0;i<n;i++) SNEXT[i]=Main.neighbors(CELLS.get(i),true).stream().mapToInt(IDX::get).toArray();
        fill(DIST,NEXT);if(Main.seekerOnly.isEmpty()&&Main.runnerOnly.isEmpty()){System.arraycopy(DIST,0,SDIST,0,n);}else fill(SDIST,SNEXT);
    }
    private static void fill(int[][] dist,int[][] links){
        int n=CELLS.size();int[] q=new int[n];
        for(int s=0;s<n;s++){
            int[] d=dist[s]; Arrays.fill(d,10000); d[s]=0;
            int h=0,t=0; q[t++]=s;
            while(h<t){int i=q[h++];for(int j:links[i])if(d[j]==10000){d[j]=d[i]+1;q[t++]=j;}}
        }
    }
    private final Map<Integer,Pos> patrol=new HashMap<>();
    static int distance(Pos a,Pos b,boolean seeker){Integer x=IDX.get(a),y=IDX.get(b);return x==null||y==null?10000:(seeker?SDIST:DIST)[x][y];}
    private int d(Pos a,Pos b){return distance(a,b,false);}
    private int threat(Pos p,List<Unit> hunters){int m=100; for(Unit e:hunters)m=Math.min(m,distance(p,e.pos(),true));return m;}
    private List<Pos> options(Pos p){
        ArrayList<Pos> out=new ArrayList<>(); out.add(p);
        for(int i:NEXT[IDX.get(p)])out.add(CELLS.get(i));
        return out;
    }
    private Pos first(Pos from,Pos to){return first(from,to,false);}
    private Pos first(Pos from,Pos to,boolean seeker){
        int[][] dist=seeker?SDIST:DIST, steps=seeker?SNEXT:NEXT;
        int end=IDX.get(to),cur=IDX.get(from),best=cur;
        for(int n:steps[cur])if(dist[n][end]<dist[best][end])best=n;
        return CELLS.get(best);
    }
    private Pos roam(Unit u,View v){
        Pos cur=patrol.get(u.id());
        if(cur==null||distance(u.pos(),cur,u.seeker())<2||v.tick()%26==0){
            long seed=0x9e3779b9L*(v.tick()+1L)+10921L*(u.id()+1);
            Random random=new Random(seed);
            for(int i=0;i<32;i++){
                Pos p=Main.cells.get(random.nextInt(Main.cells.size()));
                if(distance(u.pos(),p,u.seeker())>=9&&distance(u.pos(),p,u.seeker())<=27){cur=p;break;}
            }
            if(cur==null)cur=u.pos();
            patrol.put(u.id(),cur);
        }
        return cur;
    }
    private Pos flee(Unit runner,Pos goal,List<Unit> hunters,Set<Pos> claimed) {
        Pos from=runner.pos(),best=from; double top=-1e9;
        for(Pos p:options(from)){
            int near=threat(p,hunters), future=near;
            for(Pos q:options(p))future=Math.max(future,threat(q,hunters));
            // A pursuer one step from p can arrive together or cross this edge.
            double value=(near<=1?-1000:0)+Math.min(8,near)*9+Math.min(9,future)*5;
            value+=Math.min(4,NEXT[IDX.get(p)].length)*1.5;
            value-=0.7*d(p,goal)+(p.equals(from)?1.6:0)+(claimed.contains(p)?8:0);
            if(value>top){top=value;best=p;}
        }
        return best;
    }
    public Map<Integer,Pos> orders(View v){
        var active=v.allies().stream().filter(u->!u.jailed()).toList();
        var enemies=v.visibleEnemies().stream().filter(u->!u.jailed()).toList();
        var hunters=enemies.stream().filter(Unit::seeker).toList();
        var runners=enemies.stream().filter(u->!u.seeker()).toList();
        Pos jail=v.prisons().get(v.team());
        long jailed=v.allies().stream().filter(Unit::jailed).count();
        Unit rescue=null; double bestRescue=Double.POSITIVE_INFINITY;
        if(jailed>0)for(Unit u:active){
            int range=distance(u.pos(),jail,u.seeker());
            if(!u.seeker()&&(threat(u.pos(),hunters)<=5||threat(jail,hunters)<=4||threat(first(u.pos(),jail),hunters)<=3))continue;
            double cost=range+(u.seeker()?(jailed==2?0:4):0);
            if(cost<bestRescue){bestRescue=cost;rescue=u;}
        }
        Map<Integer,Pos> out=new LinkedHashMap<>();
        Set<Pos> goals=new HashSet<>(),steps=new HashSet<>();
        Set<Integer> targeted=new HashSet<>();
        for(Unit u:active){
            Pos goal=roam(u,v);
            if(u.equals(rescue)) goal=jail;
            else if(u.seeker()){
                Unit target=runners.stream().min(Comparator.comparingInt(e->distance(u.pos(),e.pos(),true)+(targeted.contains(e.id())?10:0))).orElse(null);
                if(target!=null){
                    goal=target.pos();
                    if(!targeted.add(target.id())&&distance(u.pos(),goal,true)>2){
                        Pos closing=goal; int high=-1;
                        for(Pos q:options(goal)){
                            if(q.equals(goal)||distance(u.pos(),q,true)>distance(u.pos(),goal,true)+1)continue;
                            int quality=NEXT[IDX.get(q)].length*2+(v.team()==0?38-q.x():q.x());
                            if(quality>high){closing=q;high=quality;}
                        }
                        goal=closing;
                    }
                }
            }else{
                Pos resource=v.visiblePoints().stream().filter(p->threat(p,hunters)>4)
                        .min(Comparator.comparingInt(p->d(u.pos(),p)+(goals.contains(p)?12:0))).orElse(null);
                if(resource!=null)goal=resource;
                goals.add(goal);
            }
            Pos next;
            if(!u.seeker()&&threat(u.pos(),hunters)<=7)next=flee(u,goal,hunters,steps);
            else{
                next=first(u.pos(),goal,u.seeker());
                if(!u.seeker()&&steps.contains(next)&&!u.equals(rescue)){
                    Pos alternate=next;
                    for(Pos p:options(u.pos()))if(!steps.contains(p)&&!p.equals(u.pos())&&d(p,goal)<=d(next,goal)+1){alternate=p;break;}
                    next=alternate;
                }
            }
            if(!u.seeker())steps.add(next);
            out.put(u.id(),next);
        }
        return out;
    }
}
