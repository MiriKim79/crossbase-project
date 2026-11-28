import java.util.*;
final class RuleTests {
 static final Pos A=new Pos(0,16,9),S=new Pos(0,17,9),B=new Pos(0,18,9);
 static Main.Game quiet(){
   var g=new Main.Game(7);g.commanders=new Commander[]{v->Map.of(),v->Map.of()};g.points.clear();return g;
 }
 static void run(){
  if(Main.GATES_ON){
   boolean allowedSeeker=!Main.RUNNER_GATES;
   var gates=allowedSeeker?Main.seekerOnly:Main.runnerOnly;
   int allowed=allowedSeeker?0:2, denied=allowedSeeker?2:0;
   Tests.check(gates.size()==4&&Main.cells.size()==1492&&gates.stream().allMatch(p->
        gates.contains(new Pos(p.floor(),38-p.x(),p.y()))),"four mirrored restricted gates; ordinary cells unchanged");
   for(Pos p:gates){
     var ends=Main.neighbors(p,allowedSeeker);
     Tests.checkSilent(ends.size()==2&&p.x()-ends.get(0).x()==ends.get(1).x()-p.x()
        &&DemoCommander.distance(ends.get(0),ends.get(1),!allowedSeeker)==6
        &&DemoCommander.distance(ends.get(0),ends.get(1),allowedSeeker)==2,"role gets two-way 6-to-2 shortcut");
   }
   Tests.check(!Main.open(S,!allowedSeeker)&&Main.open(S,allowedSeeker)&&!Main.los(A,B)&&!Main.los(S,B),"gate movement separate from opaque sightline");
   var g=quiet();g.bots.get(allowed).p=A;g.advance(allowed,null,1,0,0);
   var v=g.view(0);
   Tests.check(g.bots.get(allowed).p.equals(S)&&v.canEnter(S,allowedSeeker)&&!v.canEnter(S,!allowedSeeker)&&!v.walkable().contains(S)&&v.walkableFor(g.bots.get(allowed).unit()).contains(S),"manual allowed role enters; role-aware View agrees");
   g.advance(allowed,B,0,0,0);
   Tests.check(g.bots.get(allowed).p.equals(B),"manual allowed role exits shortcut by destination");
   g=quiet();g.bots.get(denied).p=A;g.advance(denied,null,1,0,0);g.advance(denied,S,0,0,0);
   Tests.check(g.bots.get(denied).p.equals(A),"manual direct and clicked denied-role gate entry rejected");
   g=quiet();g.bots.get(allowed).p=A;g.commanders[0]=obs->Map.of(allowed,B);g.advance();
   Tests.check(g.bots.get(allowed).p.equals(S)&&!g.view(1).visibleEnemies().stream().anyMatch(u->u.id()==allowed),"AI allowed role enters gate without vision leak");
   g=quiet();g.bots.get(denied).p=A;g.commanders[0]=obs->Map.of(denied,B);g.advance();
   Tests.check(!g.bots.get(denied).p.equals(S)&&!g.points.stream().anyMatch(gates::contains),"AI denied role detours and no points spawn on gate");
  }
  if(!Main.BODY_ON)return;
  final Pos p=new Pos(0,14,13),q=new Pos(0,15,13),r=new Pos(0,16,13),w=new Pos(0,17,13);
  var g=quiet();g.bots.get(0).p=p;g.bots.get(1).p=q;g.commanders[0]=v->Map.of(0,q,1,p);
  g.advance();Tests.check(g.bots.get(0).p.equals(p)&&g.bots.get(1).p.equals(q),"friendly swap rejected, actual destinations unchanged");
  g=quiet();g.bots.get(0).p=p;g.bots.get(1).p=q;g.bots.get(2).p=r;g.commanders[0]=v->Map.of(0,q,1,r);
  g.advance();Tests.check(g.bots.get(0).p.equals(p)&&g.bots.get(1).p.equals(q),"occupied hold propagates back along a chain");
  g.commanders[0]=v->Map.of(0,q,1,r,2,w);g.advance();
  Tests.check(g.bots.get(0).p.equals(q)&&g.bots.get(1).p.equals(r)&&g.bots.get(2).p.equals(w),"following is legal once every occupant vacates");
  g=quiet();g.bots.get(0).p=p;g.bots.get(5).p=r;g.commanders[0]=v->Map.of(0,q);g.commanders[1]=v->Map.of(5,q);
  g.advance();Tests.check(g.bots.get(0).p.equals(p)&&g.bots.get(5).p.equals(r),"opposing seekers' contested tile gives neither side priority");
  g=quiet();var stairs=Main.stairs.stream().filter(x->x.floor()==0).findFirst().orElseThrow();
  var upper=new Pos(1,stairs.x(),stairs.y());g.bots.get(0).p=stairs;g.bots.get(5).p=upper;g.commanders[1]=v->Map.of(5,stairs);
  g.advance(0,null,0,0,1);Tests.check(g.bots.get(0).p.equals(stairs)&&g.bots.get(5).p.equals(upper),"stair swap manual vs bot rejected");
  g=quiet();g.bots.get(0).p=p;g.bots.get(7).p=q;g.commanders[0]=v->Map.of(0,q);
  g.advance();Tests.check(g.bots.get(0).p.equals(p)&&g.bots.get(7).jailed&&g.score[0]==5,"seeker tags a blocking opponent without crossing");
  g=quiet();g.bots.get(0).p=p;g.bots.get(7).p=r;g.commanders[0]=v->Map.of(0,q);g.commanders[1]=v->Map.of(7,q);
  g.advance();Tests.check(g.bots.get(0).p.equals(p)&&g.bots.get(7).jailed,"opposed shared free destination resolves contact, not overlap");
  g=quiet();g.bots.get(0).p=p;g.bots.get(7).p=r;g.bots.get(2).p=q;g.commanders[0]=v->Map.of(0,q);g.commanders[1]=v->Map.of(7,q);
  g.advance();Tests.check(!g.bots.get(7).jailed&&g.score[0]==0,"unrelated occupied destination cannot create a phantom tag");
  g=quiet();var jail=g.prisons.get(0);g.bots.get(0).p=jail;g.score[1]=6;
  for(int id=2;id<=3;id++){g.bots.get(id).p=jail;g.bots.get(id).jailed=true;}
  g.advance();Tests.check(!g.bots.get(2).jailed&&!g.bots.get(3).jailed&&g.score[0]==6,"shared cage release remains possible without same-team deadlock");
  var exits=Main.neighbors(jail);g.commanders[0]=v->Map.of(0,exits.get(0),2,exits.get(1),3,exits.get(2));g.advance();
  Tests.check(g.bots.get(0).p.equals(exits.get(0))&&g.bots.get(2).p.equals(exits.get(1))&&g.bots.get(3).p.equals(exits.get(2)),"released cage occupants disperse using distinct legal exits");
  g=new Main.Game(20261116);g.commanders=new Commander[]{BotProfiles.create("rush"),BotProfiles.create("combined")};
  while(g.end.isEmpty()){
   g.advance();var occupied=new HashSet<Pos>();
   for(var x:g.bots)if(!x.jailed){
    Tests.checkSilent(Main.open(x.p,x.seeker),"role legality");
    if(!occupied.add(x.p))Tests.checkSilent(g.prisons.contains(x.p),"only cage release may share coordinates");
   }
  }
  Tests.check(g.tick>0,"whole game has no non-cage overlap or forbidden role gate occupancy");
 }
}
