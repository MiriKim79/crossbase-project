import java.util.Map;
final class CombinedVariant implements Commander {
    private final Commander team=new RunnerVariant(new SeekerVariant());
    public Map<Integer,Pos> orders(View v){return team.orders(v);}
}
