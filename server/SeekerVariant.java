import java.util.*;

/** DemoCommander runner/rescue policy, with a two-seeker interception layer. Uses team View + public static map only. */
final class SeekerVariant implements Commander {
    private static final List<Pos> CELL=List.copyOf(Main.allCells);
    private static final Map<Pos,Integer> ID=new HashMap<>();
    private static final int[][] N,D;
    static {
        final int z=CELL.size();
        N=new int[z][]; D=new int[z][z];
        for(int i=0;i<z;i++) ID.put(CELL.get(i),i);
        for(int i=0;i<z;i++) N[i]=Main.neighbors(CELL.get(i),true).stream().mapToInt(ID::get).toArray();
        int[] queue=new int[z];
        for(int s=0;s<z;s++){
            int[] d=D[s];Arrays.fill(d,9999); d[s]=0;
            int i=0,j=0;queue[j++]=s;
            while(i<j) {int x=queue[i++];for(int y:N[x])if(d[y]==9999){d[y]=d[x]+1;queue[j++]=y;}}
        }
    }
    private final DemoCommander base=new DemoCommander();
    private record Seen(int tick,Pos pos,Pos previous) {}
    private final Map<Integer,Seen> history=new HashMap<>();
    private int lastTick=-1,lastTeam=-1;
    private static int d(Pos a,Pos b){return D[ID.get(a)][ID.get(b)];}
    private static List<Pos> options(Pos a){
        var result=new ArrayList<Pos>(); result.add(a);
        for(int n:N[ID.get(a)]) result.add(CELL.get(n));
        return result;
    }
    private static Pos next(Pos from,Pos to){
        for(Pos q:options(from)) if(d(q,to)<d(from,to)) return q;
        return from;
    }
    private static int danger(Pos p,List<Unit> hunters){
        int m=100; for(Unit e:hunters)m=Math.min(m,d(p,e.pos()));return m;
    }
    // Replicate the delegate’s current rescue selection so its next step is never overwritten.
    private static Unit delegateRescuer(View v,List<Unit> hunters){
        long jailed=v.allies().stream().filter(Unit::jailed).count();
        if(jailed==0)return null;
        Pos jail=v.prisons().get(v.team());
        Unit best=null; int bestCost=9999;
        for(Unit u:v.allies()){
            if(u.jailed())continue;
            if(!u.seeker()&&(danger(u.pos(),hunters)<=5 || danger(jail,hunters)<=4 ||
                    danger(Main.step(u.pos(),jail,false),hunters)<=3))continue;
            int cost=DemoCommander.distance(u.pos(),jail,u.seeker())+(u.seeker()&&jailed!=2?4:0);
            if(cost<bestCost){best=u;bestCost=cost;}
        }
        return best;
    }
    private static boolean catches(Pos start,Pos end,Pos prevEnemy,Pos futureEnemy){
        return end.equals(futureEnemy)||(end.equals(prevEnemy)&&futureEnemy.equals(start));
    }
    private static double facingWeight(Seen sample,Pos option){
        Pos p=sample.pos(),old=sample.previous();
        if(old==null||old.equals(p)) return option.equals(p)?0.8:1.0;
        if(p.floor()==old.floor()&&p.floor()==option.floor()){
            int x=p.x()-old.x(),y=p.y()-old.y();
            int dot=x*(option.x()-p.x())+y*(option.y()-p.y());
            if(dot>0)return 1.35;
            if(dot<0)return 0.65;
        }
        return option.equals(p)?0.7:1;
    }
    /** Evaluate both hunters' one-step action pair against plausible runner responses and planned pursuit lanes. */
    private static double pressure(List<Unit> hunters,Pos a,Pos b,List<Unit> targets,Map<Integer,Seen> history){
        Pos a0=hunters.get(0).pos(),b0=b!=null?hunters.get(1).pos():null;
        double best=Double.NEGATIVE_INFINITY;
        var each=new ArrayList<Double>();
        for(Unit e:targets){
            Pos ep=e.pos(); Seen sample=history.get(e.id());
            int da=d(a,ep), db=b!=null?d(b,ep):9999;
            double sum=0,weights=0,capture=0,coverage=0,worst=0;
            var replies=new ArrayList<Pos>();replies.add(ep);replies.addAll(Main.neighbors(ep));
            for(Pos q:replies){
                double w=facingWeight(sample,q);
                int ra=d(a,q),rb=b!=null?d(b,q):9999;
                int near=Math.min(ra,rb);
                weights+=w;
                if(catches(a0,a,ep,q)||(b!=null&&catches(b0,b,ep,q)))capture+=w;
                sum+=w*near; worst=Math.max(worst,near);
                if(b!=null && db<=da+5 && rb<ra)coverage+=w;
            }
            double score=25*capture/weights-2.2*sum/weights-0.65*worst-0.6*Math.min(da,db);
            if(b!=null)score+=coverage/weights*1.4;
            each.add(score);
            best=Math.max(best,score);
        }
        double sum=best;
        if(b!=null){
            if(targets.size()>1){
                int separate=9999;
                for(Unit x:targets) for(Unit y:targets) if(x.id()!=y.id())
                    separate=Math.min(separate,d(a,x.pos())+d(b,y.pos()));
                sum-=0.42*separate;
            }else{
                int da=d(a,targets.get(0).pos()),db=d(b,targets.get(0).pos());
                sum-=0.40*Math.max(da,db);
                sum+=0.2*Math.min(4,d(a,b));
            }
            if(a.equals(b))sum-=3.2;
            if(a.equals(b0)&&b.equals(a0))sum-=2.0;
        }
        if(a.equals(a0))sum-=0.12;
        if(b!=null&&b.equals(b0))sum-=0.12;
        return sum;
    }
    @Override public Map<Integer,Pos> orders(View v){
        if(v.team()!=lastTeam||v.tick()<lastTick)history.clear();
        lastTeam=v.team();lastTick=v.tick();
        var result=new LinkedHashMap<>(base.orders(v));
        var enemyHunters=v.visibleEnemies().stream().filter(u->u.seeker()&&!u.jailed()).toList();
        var targets=v.visibleEnemies().stream().filter(u->!u.seeker()&&!u.jailed()).toList();
        for(Unit e:v.visibleEnemies())if(!e.seeker()){
            if(e.jailed()){history.remove(e.id());continue;}
            Seen s=history.get(e.id()); if(s!=null&&s.tick()==v.tick())continue;
            history.put(e.id(),new Seen(v.tick(),e.pos(),s!=null&&s.tick()==v.tick()-1?s.pos():null));
        }
        history.entrySet().removeIf(e->v.tick()-e.getValue().tick()>5);
        Unit rescue=delegateRescuer(v,enemyHunters);
        var hunters=v.allies().stream().filter(u->u.seeker()&&!u.jailed()&&!u.equals(rescue)).toList();
        if(hunters.isEmpty())return result;
        Unit lead=hunters.get(0);
        Unit partner=hunters.size()>1?hunters.get(1):null;
        if(targets.isEmpty()){
            var seen=history.values().stream().sorted(Comparator.comparingInt(Seen::tick).reversed()
                .thenComparingInt(s->ID.get(s.pos()))).toList();
            if(seen.isEmpty())return result;
            Seen s=seen.get(0);
            if(partner!=null&&d(partner.pos(),s.pos())<d(lead.pos(),s.pos())){Unit tmp=lead;lead=partner;partner=tmp;}
            int age=v.tick()-s.tick();
            if(d(lead.pos(),s.pos())<=12&&age>0){
                Pos goal=s.pos();
                if(s.previous()!=null&&s.previous().floor()==s.pos().floor()){
                    int dx=s.pos().x()-s.previous().x(),dy=s.pos().y()-s.previous().y();
                    for(int i=0;i<Math.min(age,3);i++){
                        Pos q=new Pos(goal.floor(),goal.x()+dx,goal.y()+dy);
                        if(q.equals(goal)||!Main.open(q)||!Main.neighbors(goal).contains(q))break;
                        goal=q;
                    }
                }
                if(!goal.equals(lead.pos()))result.put(lead.id(),next(lead.pos(),goal));
            }
            return result;
        }
        Pos bestA=result.get(lead.id()),bestB=partner!=null?result.get(partner.id()):null;
        double top=pressure(hunters,bestA,bestB,targets,history);
        var bo=partner!=null?options(partner.pos()):Collections.<Pos>singletonList(null);
        for(Pos a:options(lead.pos())) for(Pos b:bo){
            double value=pressure(hunters,a,b,targets,history);
            if(value>top+1e-9){top=value;bestA=a;bestB=b;}
        }
        result.put(lead.id(),bestA);
        if(partner!=null)result.put(partner.id(),bestB);
        return result;
    }
}
