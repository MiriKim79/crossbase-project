import java.util.*;
final class DemoMatrix {
    public static void main(String[] args) {
        long[] seeds={20261116,7,8,9,11,15,21,42};
        for (long seed:seeds) for(int mode=0;mode<4;mode++){
            Main.Game g=new Main.Game(seed);
            g.commanders=new Commander[]{(mode&1)>0?new DemoCommander():new MyCommander(),(mode&2)>0?new DemoCommander():new MyCommander()};
            int[] caught=new int[2],freed=new int[2];int first=0;
            while(g.end.isEmpty()){
                boolean[] old=new boolean[10]; for(var b:g.bots) old[b.id]=b.jailed;
                g.advance();
                for(var b:g.bots){
                    if(!old[b.id]&&b.jailed){caught[b.team]++;if(first==0)first=g.tick;}
                    if(old[b.id]&&!b.jailed)freed[b.team]++;
                }
            }
            System.out.printf("%d %d %d %d %s %d:%d lost %d:%d freed %d:%d%n",seed,mode,g.tick,first,g.end,g.score[0],g.score[1],caught[0],caught[1],freed[0],freed[1]);
        }
    }
}
