import java.util.*;
final class ProfileTests {
    public static void main(String[] args){
        Main.Game g=new Main.Game(LocalServer.DEFAULT_SEED);
        g.commanders=new Commander[]{new RushRunner(),new CombinedVariant()};
        int[] captures={0,0}, rescues={0,0};int first=0;
        while(g.end.isEmpty()){
            int old=0;for(var u:g.bots)if(u.jailed)old|=1<<u.id;
            g.advance();
            for(var u:g.bots){
                boolean was=(old&(1<<u.id))!=0;
                if(!was&&u.jailed){captures[1-u.team]++;if(first==0)first=g.tick;}
                if(was&&!u.jailed)rescues[u.team]++;
            }
        }
        Tests.check(Main.GATES_ON||Main.BODY_ON?g.tick>0&&g.tick<=360&&!g.end.isEmpty():g.tick==360&&g.score[0]==33&&g.score[1]==19&&first==46&&Arrays.equals(captures,new int[]{3,1})
                    && Arrays.equals(rescues,new int[]{1,3}),"built-in profiles finish under current rule set (historical score when disabled)");
    }
}
