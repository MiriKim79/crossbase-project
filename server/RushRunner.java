import java.util.*;

/** Point-first runner candidate: observes only View and the publicly fixed topology. */
final class RushRunner implements Commander {
    private static final List<Pos> P=List.copyOf(Main.allCells);
    private static final Map<Pos,Integer> I=new HashMap<>();
    private static final int N=P.size(),INF=9000;
    private static final int[][] G=new int[N][],D=new int[N][N];
    private static final short[][] FIRST=new short[N][N];
    private static final double[] OPEN=new double[N];
    static{
        for(int i=0;i<N;i++)I.put(P.get(i),i);
        for(int i=0;i<N;i++)G[i]=Main.neighbors(P.get(i)).stream().mapToInt(I::get).toArray();
        int[] q=new int[N];
        for(int i=0;i<N;i++){
            int h=0,t=0;q[t++]=i;Arrays.fill(D[i],INF);Arrays.fill(FIRST[i],(short)-1);
            D[i][i]=0;FIRST[i][i]=(short)i;
            while(h<t){int a=q[h++];for(int b:G[a])if(D[i][b]==INF){
                D[i][b]=D[i][a]+1;FIRST[i][b]=(short)(a==i?b:FIRST[i][a]);q[t++]=b;
            }}
            int branches=0;for(int a:G[i])branches+=Math.max(0,G[a].length-1);
            OPEN[i]=Math.min(10,branches)*.17+(G[i].length==1?-2:0);
        }
    }
    private static int id(Pos p){return I.getOrDefault(p,-1);}
    private static int dist(int a,int b){return a<0||b<0?INF:D[a][b];}
    private record Track(int loc,int tick){}
    private record Bid(int runner,int point,double cost){}
    private final DemoCommander base=new DemoCommander();
    private final Map<Integer,Track> hunterMemory=new HashMap<>();
    private final Map<Integer,Integer> lastGoal=new HashMap<>();
    private final int[] visited=new int[N];
    private int prev=-1;
    RushRunner(){Arrays.fill(visited,-100);}

    private static double risk(int spot,int[] hunter,int[] memory){
        int d=hunter[spot];if(d<=1)return 950;
        return (d==2?21:d==3?6:d==4?2:d==5?.65:0)+Math.max(0,4-memory[spot])*.45;
    }
    private int bestStep(int from,int goal,int[] danger,int[] memory,Set<Integer> claimed,Set<Integer> resources,boolean rescue){
        int winner=from;double high=-Double.MAX_VALUE;
        final boolean urgent=danger[from]<=3;
        for(int i=-1;i<G[from].length;i++){
            int p=i==-1?from:G[from][i];
            double next=-1e9;
            for(int q:G[p]){
                double f=Math.max(0,5-Math.min(5,danger[q]))*-1.8+OPEN[q]*.35
                    -(goal<0?0:dist(q,goal)*.36)-(q==from?.5:0);
                next=Math.max(next,f);
            }
            if(next<-500)next=0;
            final int d=danger[p], a=Math.min(d,8);
            double v=-risk(p,danger,memory)+OPEN[p]*(urgent?1.55:.5)+.57*next
                +(urgent?3.6*a:.18*a)-(goal<0?0:dist(p,goal)*(urgent?.42:1.9))
                -(claimed.contains(p)?(rescue?.7:6.2):0);
            if(resources.contains(p)&&d>=2)v+=d>=3?6:1.2;
            if(goal==p&&rescue&&d>2)v+=13;
            if(p==from&&p!=goal)v-=2;
            if(v>high){high=v;winner=p;}
        }
        return winner;
    }
    private int explore(View v,Unit u,int from,int[] danger,int[] memory,Set<Integer> goals){
        int old=lastGoal.getOrDefault(u.id(),-1),best=from;double high=-1e9;
        for(int n=0;n<N;n++){
            int d=D[from][n];if(d<4||d>19||danger[n]<5||goals.contains(n))continue;
            int first=FIRST[from][n];if(first<0||danger[first]<=2)continue;
            Pos p=P.get(n);int frontier=0;
            for(int j:G[n])if(v.tick()-visited[j]>12)frontier++;
            double central=Math.min(4,Math.min(p.x()-8,30-p.x()))*.32;
            double jitter=((n*6211+(u.id()+1)*859+(v.tick()/6)*4279)&127)*.005;
            int side=v.team()==0?p.x():Main.W-1-p.x();
            double score=Math.min(46,v.tick()-visited[n])*.095+central+frontier*.67+OPEN[n]
                -.16*d-.38*Math.max(0,7-danger[n])-.33*Math.max(0,4-memory[n])
                +jitter+(n==old?1.8:0)-(side>29?.65:0);
            if(score>high){high=score;best=n;}
        }
        return best;
    }
    public Map<Integer,Pos> orders(View v){
        if(v.tick()<prev){hunterMemory.clear();lastGoal.clear();Arrays.fill(visited,-100);}
        prev=v.tick();
        Map<Integer,Pos> result=new LinkedHashMap<>(base.orders(v));
        for(Unit enemy:v.visibleEnemies())if(enemy.seeker()&&!enemy.jailed()&&id(enemy.pos())>=0)
            hunterMemory.put(enemy.id(),new Track(id(enemy.pos()),v.tick()));
        hunterMemory.values().removeIf(t->v.tick()-t.tick()>4);
        int[] d=new int[N],m=new int[N];
        Arrays.fill(d,INF);Arrays.fill(m,INF);
        for(Track t:hunterMemory.values())for(int n=0;n<N;n++){
            int age=v.tick()-t.tick();
            if(age==0)d[n]=Math.min(d[n],DemoCommander.distance(P.get(t.loc()),P.get(n),true));else m[n]=Math.min(m[n],DemoCommander.distance(P.get(t.loc()),P.get(n),true)+age/2);
        }
        List<Unit> rs=new ArrayList<>();int jailed=0;
        for(Unit u:v.allies()){
            if(u.jailed()){jailed++;continue;}
            int p=id(u.pos());if(p<0)continue;
            visited[p]=v.tick();for(int x:G[p])visited[x]=Math.max(visited[x],v.tick()-2);
            if(!u.seeker())rs.add(u);
        }
        rs.sort(Comparator.<Unit>comparingInt(u->d[id(u.pos())]).thenComparingInt(Unit::id));
        int jail=v.prisons().size()>v.team()?id(v.prisons().get(v.team())):-1,rescuer=-1;
        if(jailed>0&&jail>=0&&d[jail]>2){
            int nearest=jailed>=2?24:15;
            for(Unit u:v.allies())if(!u.jailed()&&u.seeker()){
                int a=id(u.pos()),b=id(result.get(u.id()));
                int da=DemoCommander.distance(P.get(a),P.get(jail),true),db=b<0?INF:DemoCommander.distance(P.get(b),P.get(jail),true);
                if(a==jail||db<da)nearest=Math.min(nearest,da+1);
            }
            for(Unit u:rs){int a=id(u.pos()),b=dist(a,jail),first=FIRST[a][jail];
                if(first>=0&&d[a]>=4&&d[first]>2&&b<=nearest){nearest=b-1;rescuer=u.id();}
            }
        }
        Set<Integer> points=new LinkedHashSet<>();
        for(Pos p:v.visiblePoints())if(id(p)>=0)points.add(id(p));
        PriorityQueue<Bid> bids=new PriorityQueue<>(Comparator.comparingDouble(Bid::cost).thenComparingInt(Bid::runner).thenComparingInt(Bid::point));
        for(Unit u:rs)if(u.id()!=rescuer){
            int a=id(u.pos()),old=lastGoal.getOrDefault(u.id(),-1);
            for(int n:points){
                int l=D[a][n],st=FIRST[a][n];
                if(l>23||st<0||d[n]<3&&l>1||d[st]<=1)continue;
                int threatAtRoute=Math.min(d[n],d[st]);
                // Nearby safely reachable points beat uncertain bonuses far away.
                double bid=l+Math.max(0,5-threatAtRoute)*1.65+Math.max(0,4-m[n])*.4-(n==old?.6:0);
                if(l<=1&&d[n]>=3)bid-=3;
                if(d[a]<=3&&l>2)bid+=6;
                bids.add(new Bid(u.id(),n,bid));
            }
        }
        Map<Integer,Integer> choice=new HashMap<>();Set<Integer> reserved=new HashSet<>(),used=new HashSet<>();
        if(rescuer>=0){choice.put(rescuer,jail);reserved.add(jail);}
        while(!bids.isEmpty()){Bid b=bids.remove();if(b.cost()>23)break;
            if(!choice.containsKey(b.runner())&&reserved.add(b.point()))choice.put(b.runner(),b.point());
        }
        for(Unit u:rs){
            int a=id(u.pos()),target=choice.getOrDefault(u.id(),-1);
            if(target<0){target=explore(v,u,a,d,m,reserved);reserved.add(target);}
            int next=bestStep(a,target,d,m,used,points,u.id()==rescuer);
            used.add(next);lastGoal.put(u.id(),target);result.put(u.id(),P.get(next));
        }
        return result;
    }
}
