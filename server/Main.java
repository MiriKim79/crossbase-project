import java.util.*;
import java.nio.file.*;
import com.sun.net.httpserver.*;
import java.net.*;
public class Main {
 static final boolean GATES_ON=Boolean.parseBoolean(System.getProperty("crossbase.gates","true"));
 static final boolean RUNNER_GATES=GATES_ON&&Boolean.parseBoolean(System.getProperty("crossbase.runnerGates","true"));
 static final boolean FASTER_SEEKERS=Boolean.parseBoolean(System.getProperty("crossbase.fasterSeekers","false"));
 static final boolean BODY_ON=Boolean.parseBoolean(System.getProperty("crossbase.body","true"));
 static final boolean REACH_ON=BODY_ON&&Boolean.parseBoolean(System.getProperty("crossbase.reach","true"));
 static final int W=39,H=27,LIMIT=360; static final String[][] MAP=MapData.ROWS;
 static List<Pos> seekerOnly=new ArrayList<>(),runnerOnly=new ArrayList<>(),allCells=new ArrayList<>(),cells=new ArrayList<>(), stairs=new ArrayList<>(), candidates=new ArrayList<>(), cameras=new ArrayList<>();
 static {for(int f=0;f<2;f++)for(int y=0;y<H;y++)for(int x=0;x<W;x++)if(MAP[f][y].charAt(x)!='#'){Pos p=new Pos(f,x,y);if(tile(p)=='S'){if(GATES_ON)(RUNNER_GATES?runnerOnly:seekerOnly).add(p);continue;}cells.add(p);char c=tile(p);if(c=='L'||c=='R')stairs.add(p);if(c=='J')candidates.add(p);if(c=='>'||c=='<')cameras.add(p);}allCells.addAll(cells);allCells.addAll(seekerOnly);allCells.addAll(runnerOnly);}
 static char tile(Pos p){return MAP[p.floor()][p.y()].charAt(p.x());}
 static boolean open(Pos p){return open(p,false);}
 static boolean open(Pos p,boolean seeker){return p.floor()>=0&&p.floor()<2&&p.x()>=0&&p.x()<W&&p.y()>=0&&p.y()<H
  &&tile(p)!='#'&&(tile(p)!='S'||(GATES_ON&&seeker!=RUNNER_GATES));}
 static boolean opaque(Pos p){return p.floor()<0||p.floor()>=2||p.x()<0||p.x()>=W||p.y()<0||p.y()>=H||opaque(p.floor(),p.x(),p.y());}
 static boolean opaque(int f,int x,int y){char c=MAP[f][y].charAt(x);return c=='#'||c=='S';}
 static List<Pos> neighbors(Pos p){return neighbors(p,false);}
 static List<Pos> neighbors(Pos p,boolean seeker){List<Pos> n=new ArrayList<>();if(!open(p,seeker))return n;for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){Pos q=new Pos(p.floor(),p.x()+d[0],p.y()+d[1]);if(open(q,seeker))n.add(q);}if(stairs.contains(p))n.add(new Pos(1-p.floor(),p.x(),p.y()));return n;}
 static Pos step(Pos from,Pos target){return step(from,target,false);}
 static Pos step(Pos from,Pos target,boolean seeker){if(!open(from,seeker)||!open(target,seeker)||from.equals(target))return from;Queue<Pos> q=new ArrayDeque<>();Map<Pos,Pos> prev=new HashMap<>();q.add(from);prev.put(from,from);while(!q.isEmpty()){Pos p=q.remove();if(p.equals(target)){while(!prev.get(p).equals(from))p=prev.get(p);return p;}for(Pos n:neighbors(p,seeker))if(!prev.containsKey(n)){prev.put(n,p);q.add(n);}}return from;}
 // Supercover ray: diagonal corner gaps do not leak vision.
 static boolean los(Pos a,Pos b){if(a.floor()!=b.floor()||opaque(a)||opaque(b))return false;double dx=b.x()-a.x(),dy=b.y()-a.y();int n=(int)(Math.max(Math.abs(dx),Math.abs(dy))*12);int px=a.x(),py=a.y();for(int i=1;i<=n;i++){int x=(int)Math.floor(a.x()+.5+dx*i/n),y=(int)Math.floor(a.y()+.5+dy*i/n);if(x!=px&&y!=py&&(opaque(a.floor(),x,py)||opaque(a.floor(),px,y)))return false;if(opaque(a.floor(),x,y))return false;px=x;py=y;}return true;}
 static class Bot {int id,team;boolean seeker,jailed;Pos p;Bot(int i,int t,boolean s,Pos p){id=i;team=t;seeker=s;this.p=p;}Unit unit(){return new Unit(id,team,seeker,jailed,p);}}
 record Effect(String type,int team,Pos p,int bot,int points) {
  String json(){return "{\"type\":\""+type+"\",\"team\":"+team+",\"p\":"+pos(p)+",\"bot\":"+bot+",\"points\":"+points+"}";}
 }
 static class Game {
 Random r;long seed;int tick=0;int[] score={0,0};String end="";List<Bot> bots=new ArrayList<>();Set<Pos> points=new LinkedHashSet<>();List<Pos> prisons;Commander[] commanders={new DemoCommander(),new DemoCommander()};List<String> frames=new ArrayList<>();
 private DecisionTelemetry lastDecision;
 List<Effect> lastEffects=List.of();
 static boolean movementTurn(int tick,int id,boolean seeker){
   return !FASTER_SEEKERS||seeker||Math.floorMod(tick-(10+(id%5-2)*3),11)!=0;
 }
 Game(long seed){this.seed=seed;r=new Random(seed);List<Pos> left=candidates.stream().filter(p->p.x()<W/2).toList();Pos p=left.get(r.nextInt(left.size()));prisons=List.of(p,new Pos(p.floor(),W-1-p.x(),p.y()));for(int t=0;t<2;t++)for(int i=0;i<5;i++)bots.add(new Bot(t*5+i,t,i<2,new Pos(0,t==0?6:32,11+i)));spawn();frames.add(state());}
 Set<Pos> visible(int t){Set<Pos> v=new HashSet<>();for(Pos p:cells){for(Bot b:bots)if(b.team==t&&!b.jailed&&b.p.floor()==p.floor()&&Math.hypot(b.p.x()-p.x(),b.p.y()-p.y())<=7&&los(b.p,p)){v.add(p);break;}if(v.contains(p))continue;for(Pos c:cameras){char ch=tile(c);if((t==0&&ch!='>')||(t==1&&ch!='<')||c.floor()!=p.floor())continue;int dx=(p.x()-c.x())*(t==0?1:-1),dy=Math.abs(p.y()-c.y());if(dx>=dy&&los(c,p)){v.add(p);break;}}}return v;}
 View view(int t){Set<Pos> v=visible(t);return new View(tick,t,bots.stream().filter(b->b.team==t).map(Bot::unit).toList(),bots.stream().filter(b->b.team!=t&&v.contains(b.p)).map(Bot::unit).toList(),points.stream().filter(v::contains).toList(),prisons,List.copyOf(cells),List.copyOf(seekerOnly),List.copyOf(runnerOnly));}
 void spawn(){List<Pos> eligible=cells.stream().filter(p->p.x()<W/2&&!stairs.contains(p)&&!prisons.contains(p)&&p.x()>7&&p.x()<31&&bots.stream().noneMatch(b->b.p.equals(p))).toList();for(int k=0;k<100&&points.size()<12;k++){Pos p=eligible.get(r.nextInt(eligible.size())),m=new Pos(p.floor(),W-1-p.x(),p.y());if(!opaque(m)&&!prisons.contains(m)&&bots.stream().noneMatch(b->b.p.equals(m))){points.add(p);points.add(m);}}}
 synchronized void advance(){advance(-1, null, 0, 0, 0);}
 synchronized void advance(int player,Pos destination,int dx,int dy,int dz){
  if(!end.isEmpty())return;
  Map<Integer,Pos> orders=new HashMap<>();
  List<Effect> effects=new ArrayList<>();
  var recorded = new ArrayList<DecisionTelemetry.Team>(2);
  for(int t=0;t<2;t++){
   View observation=view(t);
   Map<Integer,Pos> submitted=commanders[t].orders(observation);
   orders.putAll(submitted);
   recorded.add(DecisionTelemetry.Team.capture(observation,submitted,player));
  }
  lastDecision=new DecisionTelemetry(tick,List.copyOf(recorded));
  Map<Integer,Pos> old=new HashMap<>();for(Bot b:bots)old.put(b.id,b.p);for(Bot b:bots)if(!b.jailed&&movementTurn(tick,b.id,b.seeker)){if(b.id==player){
  if(destination!=null)b.p=step(b.p,destination,b.seeker);
  else if(dx!=0||dy!=0||dz!=0){
   Pos next=new Pos(b.p.floor()+dz,b.p.x()+dx,b.p.y()+dy);
   if(neighbors(b.p,b.seeker).contains(next))b.p=next;
  }
 }else{Pos goal=orders.get(b.id);if(goal!=null)b.p=step(b.p,goal,b.seeker);}}
  Map<Integer,Pos> impacts=new HashMap<>();
  Set<Integer> caught;
  if(BODY_ON){
   var live=bots.stream().filter(u->!u.jailed).toList();
   var wanted=new HashMap<Integer,Pos>();for(Bot u:bots)wanted.put(u.id,u.p);
   var resolved=BodyBlocking.settle(live,old,wanted);
   impacts.putAll(BodyBlocking.tags(live,old,wanted,resolved));
   if(REACH_ON)PursuitCapture.add(live,old,resolved,recorded,impacts);
   for(Bot u:live)u.p=resolved.get(u.id);
   caught=impacts.keySet();
  }else{
   caught=new HashSet<>();
   for(Bot r:bots)if(!r.seeker&&!r.jailed)for(Bot h:bots)
    if(h.seeker&&h.team!=r.team&&!h.jailed&&(h.p.equals(r.p)||(h.p.equals(old.get(r.id))&&r.p.equals(old.get(h.id)))))caught.add(r.id);
  }
 // Captures are simultaneous. Newly captured units cannot be rescued until next tick.
 List<Bot> rescue=new ArrayList<>();for(Bot b:bots)if(b.jailed&&bots.stream().anyMatch(a->a.team==b.team&&!a.jailed&&!caught.contains(a.id)&&a.p.equals(b.p)))rescue.add(b);
 for(Bot b:bots)if(caught.contains(b.id)){effects.add(new Effect("capture",1-b.team,impacts.getOrDefault(b.id,b.p),b.id,5));b.jailed=true;b.p=prisons.get(b.team);score[1-b.team]+=5;effects.add(new Effect("jail",b.team,b.p,b.id,0));}
 for(Bot b:rescue){b.jailed=false;int n=Math.min(3,score[1-b.team]);score[1-b.team]-=n;score[b.team]+=n;effects.add(new Effect("rescue",b.team,b.p,b.id,n));}
 for(Pos p:new ArrayList<>(points)){List<Bot> winners=bots.stream().filter(b->!b.seeker&&!b.jailed&&b.p.equals(p)).toList();if(!winners.isEmpty()){Set<Integer> ts=new HashSet<>();winners.forEach(b->ts.add(b.team));if(ts.size()==1){int t=winners.get(0).team;score[t]++;effects.add(new Effect("point",t,p,-1,1));}points.remove(p);}}
 lastEffects=List.copyOf(effects);tick++;if(tick%10==0)spawn();boolean a=bots.stream().filter(b->b.team==0&&!b.seeker).allMatch(b->b.jailed),b=bots.stream().filter(c->c.team==1&&!c.seeker).allMatch(c->c.jailed);if(a||b)end=a&&b?"DRAW":a?"B WIN":"A WIN";else if(tick>=LIMIT)end=score[0]==score[1]?"DRAW":score[0]>score[1]?"A WIN":"B WIN";frames.add(state());}
 String state(){StringBuilder s=new StringBuilder("{\"tick\":"+tick+",\"seed\":"+seed+",\"score\":["+score[0]+","+score[1]+"],\"end\":\""+end+"\",\"bots\":[");for(Bot b:bots)s.append("{\"id\":"+b.id+",\"team\":"+b.team+",\"seeker\":"+b.seeker+",\"jailed\":"+b.jailed+",\"p\":"+pos(b.p)+"},");s.setLength(s.length()-1);s.append("],\"points\":"+poses(points)+",\"prisons\":"+poses(prisons)+",\"vision\":["+poses(visible(0))+","+poses(visible(1))+"]");s.append(",\"rules\":{\"seekerWalls\":").append(GATES_ON&&!RUNNER_GATES).append(",\"runnerWalls\":").append(RUNNER_GATES).append(",\"seekerMovePercent\":").append(FASTER_SEEKERS?110:100).append(",\"bodyBlocking\":").append(BODY_ON).append(",\"pursueTag\":").append(REACH_ON).append("}");s.append(",\"effects\":[").append(String.join(",",lastEffects.stream().map(Effect::json).toList())).append("]");if(lastDecision!=null)s.append(",\"telemetry\":").append(lastDecision.json());return s.append("}").toString();}
 }
 static String pos(Pos p){return "["+p.floor()+","+p.x()+","+p.y()+"]";}static String poses(Collection<Pos> p){return "["+String.join(",",p.stream().map(Main::pos).toList())+"]";}
 static Game game;
 public static void main(String[] args)throws Exception{if(args.length>0&&args[0].equals("test")){Tests.run();return;}game=new Game(20261116);HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",8765),0);server.createContext("/",e->{try{String path=e.getRequestURI().getPath(),out;String type="application/json";synchronized(Main.class){if(path.equals("/step")){game.advance();out=game.frames.get(game.frames.size()-1);}else if(path.equals("/reset")){String q=e.getRequestURI().getQuery();game=new Game(q==null?20261116:Long.parseLong(q));out=game.frames.get(0);}else if(path.equals("/state"))out=game.frames.get(game.frames.size()-1);else if(path.equals("/replay"))out="["+String.join(",",game.frames)+"]";else if(path.equals("/map"))out=Files.readString(Path.of("map.json"));else{type="text/html; charset=utf-8";out=Files.readString(Path.of("index.html"));}}byte[] data=out.getBytes(java.nio.charset.StandardCharsets.UTF_8);e.getResponseHeaders().set("Content-Type",type);e.sendResponseHeaders(200,data.length);e.getResponseBody().write(data);}catch(Exception ex){byte[] b=ex.toString().getBytes();e.sendResponseHeaders(500,b.length);e.getResponseBody().write(b);}finally{e.close();}});server.start();System.out.println("Open http://127.0.0.1:8765   Ctrl+C stops. Trusted local Java strategies only.");}
}
