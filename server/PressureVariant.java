import java.util.*;

/** Lane-pressure candidate. Own View + public static graph only; delegate's rescue and runners are untouched. */
final class PressureVariant implements Commander {
    static final List<Pos> P=List.copyOf(Main.allCells);
    static final Map<Pos,Integer> I=new HashMap<>();
    static final int[][] N,D;
    static final List<Integer> LANES;
    static {
        int n=P.size(),q[]=new int[n];N=new int[n][];D=new int[n][n];
        for(int i=0;i<n;i++)I.put(P.get(i),i);
        for(int i=0;i<n;i++)N[i]=Main.neighbors(P.get(i),true).stream().mapToInt(I::get).toArray();
        for(int i=0;i<n;i++){
            int[] d=D[i];Arrays.fill(d,9999);d[i]=0;
            int a=0,b=0;q[b++]=i;
            while(a<b){int cur=q[a++];for(int t:N[cur])if(d[t]==9999){d[t]=d[cur]+1;q[b++]=t;}}
        }
        LANES=java.util.stream.IntStream.range(0,n).filter(i->{
            Pos p=P.get(i);return Main.open(p)&&p.x()>=9&&p.x()<=29&&N[i].length>=3&&((p.x()+2*p.y())%4==0||N[i].length==5);
        }).boxed().toList();
    }
    private final DemoCommander baseline=new DemoCommander();
    private record Contact(int at,int square){}
    private final Map<Integer,Contact> seen=new HashMap<>();
    private final Map<Integer,Integer> lanes=new HashMap<>();
    private int last=-1,team=-1;
    static int id(Pos p){return I.get(p);}
    static int next(int from,int goal){for(int p:N[from])if(D[p][goal]<D[from][goal])return p;return from;}
    static int[] steps(int from){int[] a=Arrays.copyOf(N[from],N[from].length+1);a[a.length-1]=from;return a;}
    static int minThreat(int p,List<Unit> hunters){int x=100;for(Unit u:hunters)x=Math.min(x,D[p][id(u.pos())]);return x;}
    private static Unit rescuer(View v,List<Unit> foes){
        int n=(int)v.allies().stream().filter(Unit::jailed).count();
        if(n==0)return null;
        Unit best=null;int val=9999,j=id(v.prisons().get(v.team()));
        for(Unit u:v.allies())if(!u.jailed()){
            int x=id(u.pos());
            if(!u.seeker()&&(minThreat(x,foes)<=5||minThreat(j,foes)<=4||minThreat(id(Main.step(u.pos(),P.get(j),false)),foes)<=3))continue;
            int c=DemoCommander.distance(u.pos(),P.get(j),u.seeker())+(u.seeker()&&n!=2?4:0);
            if(c<val){val=c;best=u;}
        }
        return best;
    }
    private static boolean hit(int from,int to,int enemy,int movement){return to==movement||(to==enemy&&movement==from);}
    private static int nearest(int a,int b,int p){return Math.min(D[a][p],b<0?9999:D[b][p]);}
    private static double pressure(int x,int y,int a,int b,int[] runners){
        double best=-1e9;
        for(int r:runners){
            int[] options=java.util.stream.IntStream.concat(Main.neighbors(P.get(r)).stream().mapToInt(PressureVariant::id),java.util.stream.IntStream.of(r)).toArray();
            int greatest=0,total=0,count=0;
            double forced=0,weighted=0,front=0;
            int base=nearest(x,y,r);
            for(int q:options){
                if(hit(x,a,r,q)||(b>=0&&hit(y,b,r,q))){++count;continue;}
                int w=nearest(a,b,q);
                greatest=Math.max(greatest,w);total+=w;
                // Mobility weighted before our move so opposite-side interceptions are preferred
                // over simply stepping into a cell the opponent would already leave.
                double proximity=nearest(x,y,q);
                double weight=1+Math.max(0,proximity-base)*1.3;
                for(int k:steps(q)) if(D[q][k]>0)weight+=0.12;
                forced+=w*weight;weighted+=weight;
                if(b>=0)front+=Math.max(0,Math.min(4,D[a][q]-D[b][q]))*weight;
            }
            double s=(count==options.length?1000:0)+45.0*count/options.length
                    -2.3*greatest-(weighted==0?0:2.4*forced/weighted)-0.42*nearest(a,b,r);
            if(b>=0){
                int close=D[a][r],cut=D[b][r];int pc=D[x][r],pd=D[y][r];
                int nextSupport=Math.max(close,cut);
                // Keep the second close enough to close an exit, but don't abandon it just to hug the same square.
                s-=0.25*nextSupport;
                s+=Math.min(3,D[a][b])*0.45;
                if(a==b)s-=7;
                if(a==y&&b==x)s-=3;
                if(D[a][r]==pc+1&&D[b][r]==pd+1)s-=8;
            }
            best=Math.max(best,s);
        }
        if(b>=0&&runners.length>1){
            int split=9999;
            for(int r:runners)for(int t:runners)if(r!=t)split=Math.min(split,D[a][r]+D[b][t]);
            best-=0.3*split;
        }
        if(a==x)best-=0.17;
        if(b>=0&&b==y)best-=0.17;
        return best;
    }
    // Stage at walkable intersections on the far approaches to mid-map, not random cross-floor chase.
    private int lane(Unit u,int slot,View v,Set<Integer> taken){
        int from=id(u.pos());
        int focusX=v.team()==0?24:14;
        int preferredY=slot==0?8:18;
        Collection<Contact> tracks=seen.values();
        Integer previous=lanes.get(u.id());
        int chosen=from;double top=-1e9;
        for(int i:LANES){
            Pos p=P.get(i);int travel=D[from][i];
            if(travel>28)continue;
            double local=3.3*N[i].length-0.8*Math.abs(p.x()-focusX)-0.35*Math.abs(p.y()-preferredY)-0.52*travel;
            // Nearby current sightings and recent trails matter much more than the side heuristic.
            double intel=0;
            for(Pos point:v.visiblePoints())if(D[i][id(point)]<=6)
                intel+=3.6-D[i][id(point)]*0.37;
            for(Contact c:tracks)if(D[i][c.square]<=11)
                intel+=Math.max(0,9-0.7*D[i][c.square]-0.6*(v.tick()-c.at));
            local+=Math.min(13,intel);
            for(int other:taken){
                int sep=D[i][other];
                if(sep<10)local-=1.65*(10-sep);
            }
            if(previous!=null&&previous==i&&travel>1)local+=2.5;
            if(i==from)local-=2.0;
            if(local>top){top=local;chosen=i;}
        }
        lanes.put(u.id(),chosen);
        return chosen;
    }
    @Override public Map<Integer,Pos> orders(View v){
        if(v.team()!=team||v.tick()<last){seen.clear();lanes.clear();}
        team=v.team();last=v.tick();
        Map<Integer,Pos> out=new LinkedHashMap<>(baseline.orders(v));
        var foes=v.visibleEnemies().stream().filter(e->e.seeker()&&!e.jailed()).toList();
        for(Unit e:v.visibleEnemies())if(!e.seeker()){
            if(e.jailed())seen.remove(e.id());else seen.put(e.id(),new Contact(v.tick(),id(e.pos())));
        }
        seen.entrySet().removeIf(e->v.tick()-e.getValue().at>9);
        Unit rescue=rescuer(v,foes);
        var allied=v.allies().stream().filter(u->u.seeker()&&!u.jailed()&&!u.equals(rescue)).toList();
        int[] runners=v.visibleEnemies().stream().filter(u->!u.seeker()&&!u.jailed()).mapToInt(u->id(u.pos())).toArray();
        if(allied.isEmpty())return out;
        Unit u=allied.get(0),w=allied.size()>1?allied.get(1):null;
        if(runners.length==0){
            Set<Integer> taken=new HashSet<>();
            for(Unit seeker:allied){
                int slot=seeker.id()%5;
                int goal=lane(seeker,slot,v,taken);
                taken.add(goal);
                out.put(seeker.id(),P.get(next(id(seeker.pos()),goal)));
            }
            return out;
        }
        int x=id(u.pos()),y=w==null?-1:id(w.pos()),a0=id(out.get(u.id())),b0=w==null?-1:id(out.get(w.id()));
        double top=pressure(x,y,a0,b0,runners);
        for(int a:steps(x))for(int b:y<0?new int[]{-1}:steps(y)){
            double val=pressure(x,y,a,b,runners);
            if(val>top+1e-9){top=val;a0=a;b0=b;}
        }
        out.put(u.id(),P.get(a0));if(w!=null)out.put(w.id(),P.get(b0));
        return out;
    }
}
