import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;

final class Bench {
    static final long[] TRAIN={20261116,7,8,9,11,15,21,42};
    static final long[] HOLD={314,631,877,1031,2047,3997,6553,8191,12347,22469,33013,73199};
    record Stats(int ticks,int scoreA,int scoreB,int catchA,int catchB,int freeA,int freeB,int pointA,int pointB,int first,String end,long avgUs,long p99Us,long maxUs) {}
    static class Timed implements Commander {
        final Commander who; final List<Long> times;
        Timed(Commander who,List<Long> times){this.who=who;this.times=times;}
        public Map<Integer,Pos> orders(View v){
            long time=System.nanoTime();
            try{return who.orders(v);}finally{times.add(System.nanoTime()-time);}
        }
    }
    static Stats one(long seed,Commander a,Commander b){
        var g=new Main.Game(seed);
        List<Long> times=new ArrayList<>();
        g.commanders=new Commander[]{new Timed(a,times),new Timed(b,times)};
        int[] captured=new int[2],rescued=new int[2],collected=new int[2];
        int first=0;
        while(g.end.isEmpty()){
            int old=0;
            for(var bot:g.bots)if(bot.jailed)old|=1<<bot.id;
            var points=new HashSet<>(g.points);
            g.advance();
            var occup=new HashMap<Pos,Integer>();
            for(var bot:g.bots){
                boolean was=(old&(1<<bot.id))!=0;
                if(bot.jailed&&!was){captured[1-bot.team]++;if(first==0)first=g.tick;}
                if(!bot.jailed&&was)rescued[bot.team]++;
                if(!bot.seeker&&!bot.jailed&&points.contains(bot.p))occup.merge(bot.p,1<<bot.team,(x,y)->x|y);
            }
            for(int side:occup.values())if(side==1||side==2)collected[side-1]++;
            // Bench doesn't serve replays. Keep only the latest snapshot, without changing simulation.
            if(g.frames.size()>1)g.frames.remove(0);
        }
        long sum=0;for(long n:times)sum+=n;
        Collections.sort(times);
        return new Stats(g.tick,g.score[0],g.score[1],captured[0],captured[1],rescued[0],rescued[1],collected[0],collected[1],first,g.end,sum/times.size()/1000,times.get((times.size()*99+99)/100-1)/1000,times.get(times.size()-1)/1000);
    }
    static Commander make(String id) {
        if(id.equals("old"))return new LegacyCommander();
        if(id.equals("student"))return new MyCommander();
        if(Set.of("rush","combined","pressure","demo","rescue","baseline").contains(id))return BotProfiles.create(id);
        try{return (Commander)Class.forName(id).getDeclaredConstructor().newInstance();}
        catch(ReflectiveOperationException e){throw new IllegalArgumentException(id,e);}
    }
    public static void main(String[] args)throws Exception{
        var pool=Executors.newFixedThreadPool(4);
        try {
            long[] seeds=args[0].equals("hold")?HOLD:args[0].equals("smoke")?Arrays.copyOf(TRAIN,3):TRAIN;
            var tasks=new ArrayList<Callable<String>>();
            for(String spec:Arrays.copyOfRange(args,1,args.length)){
                String[] s=spec.split(":");
                for(long seed:seeds)for(int i=0;i<(s[0].equals(s[1])?1:2);i++){
                    String a=s[i],b=s[1-i];
                    tasks.add(()->{
                        Stats t=one(seed,make(a),make(b));
                        return String.join(",",args[0],Long.toString(seed),a,b,""+t.ticks,""+t.scoreA,""+t.scoreB,""+t.catchA,""+t.catchB,""+t.freeA,""+t.freeB,""+t.pointA,""+t.pointB,""+t.first,t.end,""+t.avgUs,""+t.p99Us,""+t.maxUs);
                    });
                }
            }
            var submitted=new ArrayList<Future<String>>();
            for(var task:tasks)submitted.add(pool.submit(task));
            System.out.println("split,seed,a,b,ticks,score_a,score_b,catch_a,catch_b,free_a,free_b,points_a,points_b,first_capture,end,avg_us,p99_us,max_us");
            for(var f:submitted)System.out.println(f.get());
        }finally{pool.shutdownNow();}
    }
}
