import java.util.*;
class Tests {
 static int count;static void check(boolean b,String name){if(!b)throw new AssertionError(name);count++;System.out.println("PASS "+name);}
 static void run(){
 check(Main.W==39&&Main.H==27,"expanded 39 x 27 x 2");
 check(Main.cameras.size()==12,"12 cameras, six per team");
 for(Pos p:Main.cells)checkSilent(Main.open(new Pos(p.floor(),38-p.x(),p.y())),"mirror geometry");count++;System.out.println("PASS mirror geometry");
 Set<Pos> seen=new HashSet<>();Queue<Pos> q=new ArrayDeque<>();q.add(Main.cells.get(0));seen.add(q.peek());while(!q.isEmpty())for(Pos p:Main.neighbors(q.remove(),Main.RUNNER_GATES))if(seen.add(p))q.add(p);check(seen.size()==Main.cells.size(),"all floors walkable connected");
 check(!Main.los(new Pos(0,8,6),new Pos(0,10,6)),"wall blocks ray");check(!Main.los(new Pos(0,6,5),new Pos(1,6,5)),"no through-floor vision");
 Main.Game a=new Main.Game(7),b=new Main.Game(7);for(int i=0;i<12;i++){a.advance();b.advance();checkSilent(a.frames.get(i+1).equals(b.frames.get(i+1)),"determinism");}check(true,"same seed replay exact");
 check(a.prisons.get(0).x()+a.prisons.get(1).x()==38,"prisons symmetric");
 Set<Pos> visible=a.visible(0);check(a.view(0).visibleEnemies().stream().allMatch(e->visible.contains(e.pos())),"API enemies vision filtered");
 Main.Game g=new Main.Game(9);g.commanders=new Commander[]{v->Map.of(),v->Map.of()};Main.Bot runner=g.bots.get(2),hunter=g.bots.get(5);hunter.p=runner.p;g.advance();check(runner.jailed&&g.score[1]==5,"capture score/prison");g.bots.get(0).p=runner.p;g.advance();check(!runner.jailed&&g.score[0]==3&&g.score[1]==2,"rescue score transfer");
 Main.Game z=new Main.Game(8);z.commanders=new Commander[]{v->Map.of(),v->Map.of()};z.tick=359;z.advance();check(!z.end.isEmpty(),"time limit end");
 Main.Game simultaneous=new Main.Game(11);simultaneous.commanders=new Commander[]{v->Map.of(),v->Map.of()};for(Main.Bot u:simultaneous.bots){if(!u.seeker)u.p=new Pos(0,19,13);else u.p=new Pos(0,19,13);}simultaneous.advance();check(simultaneous.end.equals("DRAW")&&simultaneous.score[0]==15&&simultaneous.score[1]==15,"simultaneous all-captured draw");
 Main.Game full=new Main.Game(15);for(int i=0;i<360&&full.end.isEmpty();i++)full.advance();check(!full.end.isEmpty()&&full.tick<=360,"complete automated match");
 System.out.println(count+" test groups passed; walkable="+Main.cells.size());
 }static void checkSilent(boolean b,String n){if(!b)throw new AssertionError(n);}
}
