import java.util.*;

/** Resolve one step simultaneously. Jailed runners are not solid; cage release is the sole allowed co-location. */
final class BodyBlocking {
    static Map<Integer,Pos> settle(List<Main.Bot> live,Map<Integer,Pos> old,Map<Integer,Pos> wanted){
        var moving=new HashSet<Integer>();
        var claims=new HashMap<Pos,Integer>();
        for(var b:live){int i=b.id;Pos to=wanted.get(i);if(!to.equals(old.get(i))){moving.add(i);claims.merge(to,1,Integer::sum);}}
        for(var a:live)if(moving.contains(a.id)){
            if(claims.get(wanted.get(a.id))>1){moving.remove(a.id);continue;}
            for(var b:live)if(a.id!=b.id&&wanted.get(a.id).equals(old.get(b.id))
                &&wanted.get(b.id).equals(old.get(a.id))){
                moving.remove(a.id);moving.remove(b.id);break;
            }
        }
        // Moving into a tile is allowed only if every active occupant vacates it.
        boolean changed;
        do{
            changed=false;
            for(var a:live)if(moving.contains(a.id))for(var b:live)
                if(a.id!=b.id&&wanted.get(a.id).equals(old.get(b.id))&&!moving.contains(b.id)){
                    moving.remove(a.id);changed=true;break;
                }
        }while(changed);
        var result=new HashMap<Integer,Pos>(old);
        for(int id:moving)result.put(id,wanted.get(id));
        return result;
    }
    static Map<Integer,Pos> tags(List<Main.Bot> live,Map<Integer,Pos> old,Map<Integer,Pos> wanted,Map<Integer,Pos> end){
        var tags=new LinkedHashMap<Integer,Pos>();
        for(var r:live)if(!r.seeker)for(var h:live)if(h.seeker&&h.team!=r.team){
            Pos r0=old.get(r.id),r1=wanted.get(r.id),rf=end.get(r.id);
            Pos h0=old.get(h.id),h1=wanted.get(h.id),hf=end.get(h.id);
            // Contact, not passage: moves touch a stationary opponent or meet along one edge.
            boolean swap=!r0.equals(h0)&&r1.equals(h0)&&h1.equals(r0);
            boolean held=(rf.equals(r0)&&h1.equals(rf)&&!h0.equals(h1))
                ||(hf.equals(h0)&&r1.equals(hf)&&!r0.equals(r1));
            boolean collide=hf.equals(rf);
            boolean clash=!h0.equals(h1)&&!r0.equals(r1)&&h1.equals(r1)
                &&live.stream().noneMatch(b->old.get(b.id).equals(h1))
                &&live.stream().filter(b->!old.get(b.id).equals(wanted.get(b.id))&&wanted.get(b.id).equals(h1)).count()==2;
            if(swap||held||collide||clash){
                tags.put(r.id,clash?h1:rf);break;
            }
        }
        return tags;
    }
}
