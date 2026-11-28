import java.util.*;

/**
 * Exhibition runner experiment. Decisions depend exclusively on the supplied View,
 * a few recent visible observations, and static board topology.
 * Seeker orders are copied unchanged from DemoCommander.
 */
final class RunnerVariant implements Commander {
    private static final List<Pos> CELLS=List.copyOf(Main.allCells);
    private static final Map<Pos,Integer> ID=new HashMap<>();
    private static final int N=CELLS.size(), INF=10_000;
    private static final int[][] NEXT=new int[N][], D=new int[N][N];
    private static final double[] EXIT=new double[N];
    static {
        for(int i=0;i<N;i++)ID.put(CELLS.get(i),i);
        for(int i=0;i<N;i++)NEXT[i]=Main.neighbors(CELLS.get(i)).stream().mapToInt(ID::get).toArray();
        int[] q=new int[N];
        for(int i=0;i<N;i++){
            Arrays.fill(D[i],INF);D[i][i]=0;
            int h=0,t=0;q[t++]=i;
            while(h<t){int u=q[h++];for(int n:NEXT[u])if(D[i][n]==INF){D[i][n]=D[i][u]+1;q[t++]=n;}}
        }
        for(int i=0;i<N;i++){
            int exit=0;
            for(int j:NEXT[i]){int v=0;for(int k:NEXT[j])if(k!=i)v++;exit+=Math.min(3,v);}
            EXIT[i]=Math.min(12,exit)*.24+(NEXT[i].length<2?-2:0);
        }
    }
    private record Seen(int cell,int tick){}
    private record Node(int at,double cost){}
    private final Commander base;
    private final Map<Integer,Seen> seen=new HashMap<>();
    private final Map<Integer,Integer> goals=new HashMap<>();
    private final int[] lastVisit=new int[N];
    private int previousTick=-1;
    RunnerVariant(){this(new DemoCommander());}
    RunnerVariant(Commander base){this.base=base;Arrays.fill(lastVisit,-100);}
    private static int idx(Pos p){return ID.getOrDefault(p,-1);}
    private static int range(int a,int b){return a<0||b<0?INF:D[a][b];}

    private static double safety(int n,int[] exact,int[] uncertain){
        // Prefer open options and an extra safe continuation, not distance alone.
        double score=3.9*Math.min(12,exact[n]) + EXIT[n] - .45*Math.max(0,6-uncertain[n]);
        if(exact[n]<=1)score-=800;
        return score;
    }
    private int escape(int here,int goal,int[] exact,int[] uncertain,Set<Integer> steps){
        int best=here;double val=-Double.MAX_VALUE;
        for(int k=-1;k<NEXT[here].length;k++){
            int p=k<0?here:NEXT[here][k];
            double next=safety(p,exact,uncertain);
            for(int q:NEXT[p])if(q!=here)next=Math.max(next,safety(q,exact,uncertain)-2.2);
            double v=safety(p,exact,uncertain)+.59*next
                -(p==here?1.7:0)-(steps.contains(p)?2.7:0)
                -(goal<0?0:.09*range(p,goal));
            if(v>val){val=v;best=p;}
        }
        return best;
    }
    private static void route(int start,int[] threat,int[] uncertain,Set<Integer> steps,double[] cost,int[] next){
        Arrays.fill(cost,Double.POSITIVE_INFINITY);Arrays.fill(next,-1);
        cost[start]=0;next[start]=start;
        PriorityQueue<Node> q=new PriorityQueue<>(Comparator.comparingDouble(Node::cost).thenComparingInt(Node::at));
        q.add(new Node(start,0));
        while(!q.isEmpty()){
            Node e=q.remove();int x=e.at;if(e.cost>cost[x])continue;
            if(cost[x]>48)break;
            for(int y:NEXT[x]){
                if(threat[y]<=1)continue;
                int step=x==start?y:next[x];
                double danger=threat[y]>=8?0:(8-threat[y])*(8-threat[y])*.105;
                double stale=uncertain[y]>=5?0:(5-uncertain[y])*.30;
                double c=cost[x]+1+danger+stale+(x==start&&steps.contains(y)?2.6:0);
                if(c<cost[y]){cost[y]=c;next[y]=step;q.add(new Node(y,c));}
            }
        }
    }
    private int chooseGoal(View v,Unit u,int start,Set<Integer> claimed,double[] cost,int[] exact,int[] uncertain){
        int remembered=goals.getOrDefault(u.id(),-1),best=-1;double value=-1e9;
        for(Pos p:v.visiblePoints()){
            int a=idx(p);
            if(a<0||!Double.isFinite(cost[a])||exact[a]<3)continue;
            double risk=Math.max(0,8-exact[a])*2.1+Math.max(0,5-uncertain[a]);
            double score=25-cost[a]-risk+(a==remembered?.7:0)-(claimed.contains(a)?17:0)+EXIT[a]*.3;
            if(score>value){best=a;value=score;}
        }
        if(best>=0&&value>1.0)return best;
        // Exploration endpoints are deterministic by public topology and observations:
        // recently unvisited frontiers with more than one escape, not blind shortest paths.
        best=-1;value=-Double.MAX_VALUE;
        for(int i=0;i<N;i++){
            Pos p=CELLS.get(i);
            int dist=D[start][i];
            if(!Double.isFinite(cost[i])||dist<4||dist>19||exact[i]<5)continue;
            if(claimed.contains(i))continue;
            double age=Math.min(42,Math.max(0,v.tick()-lastVisit[i]));
            double central=Math.min(Math.min(p.x()-8,30-p.x()),4)*.36;
            double jitter=((i*541+(u.id()+1)*32771+(v.tick()/5)*6491)&63)*.008;
            double score=age*.115+central+EXIT[i]-.20*cost[i]-.6*Math.max(0,7-exact[i])
                -.42*Math.max(0,5-uncertain[i])+jitter+(i==remembered?1.85:0);
            if(score>value){value=score;best=i;}
        }
        return best<0?start:best;
    }
    public Map<Integer,Pos> orders(View v){
        if(v.tick()<previousTick){seen.clear();goals.clear();Arrays.fill(lastVisit,-100);}
        previousTick=v.tick();
        Map<Integer,Pos> out=new LinkedHashMap<>(base.orders(v));
        for(Unit u:v.visibleEnemies())if(u.seeker()&&!u.jailed()&&idx(u.pos())>=0)seen.put(u.id(),new Seen(idx(u.pos()),v.tick()));
        seen.values().removeIf(s->v.tick()-s.tick>5);
        int[] exact=new int[N], uncertain=new int[N];
        Arrays.fill(exact,INF);Arrays.fill(uncertain,INF);
        for(Seen s:seen.values())for(int i=0;i<N;i++){
            int age=v.tick()-s.tick;
            if(age==0)exact[i]=Math.min(exact[i],DemoCommander.distance(CELLS.get(s.cell),CELLS.get(i),true));
            else uncertain[i]=Math.min(uncertain[i],DemoCommander.distance(CELLS.get(s.cell),CELLS.get(i),true)+age/2);
        }
        List<Unit> runners=new ArrayList<>();
        int jailed=0;
        for(Unit u:v.allies()){
            if(u.jailed()){jailed++;continue;}
            int a=idx(u.pos());if(a<0)continue;
            lastVisit[a]=v.tick();for(int b:NEXT[a])lastVisit[b]=Math.max(lastVisit[b],v.tick()-3);
            if(!u.seeker())runners.add(u);
        }
        runners.sort(Comparator.<Unit>comparingInt(u->exact[idx(u.pos())]).thenComparingInt(Unit::id));
        int jail=v.team()>=0&&v.team()<v.prisons().size()?idx(v.prisons().get(v.team())):-1;
        Unit rescuer=null;int opening=INF;
        if(jailed>0&&jail>=0&&exact[jail]>4){
            for(Unit u:v.allies())if(!u.jailed()&&u.seeker()){
                int a=idx(u.pos()),b=idx(out.get(u.id()));
                int da=DemoCommander.distance(CELLS.get(a),CELLS.get(jail),true),db=b<0?INF:DemoCommander.distance(CELLS.get(b),CELLS.get(jail),true);
                if(a==jail||db<da)opening=Math.min(opening,da+1);
            }
            for(Unit u:runners){
                int a=idx(u.pos()),d=D[a][jail];
                if(exact[a]>=5&&d<opening&&d<=(jailed>=2?24:12)){
                    opening=d;rescuer=u;
                }
            }
        }
        Set<Integer> steps=new HashSet<>(), claimed=new HashSet<>();
        double[] cost=new double[N];int[] first=new int[N];
        for(Unit u:runners){
            int at=idx(u.pos()),goal,next;
            if(exact[at]<=5){
                goal=goals.getOrDefault(u.id(),-1);
                next=escape(at,goal,exact,uncertain,steps);
            }else{
                route(at,exact,uncertain,steps,cost,first);
                if(u==rescuer&&Double.isFinite(cost[jail])&&cost[jail]<opening+9)goal=jail;
                else goal=chooseGoal(v,u,at,claimed,cost,exact,uncertain);
                next=first[goal];
                if(next<0)next=at;
                if(exact[next]<=2)next=escape(at,goal,exact,uncertain,steps);
                goals.put(u.id(),goal);claimed.add(goal);
            }
            steps.add(next);out.put(u.id(),CELLS.get(next));
        }
        return out;
    }
}
