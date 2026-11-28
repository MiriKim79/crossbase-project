/** Practice file: edit the conditions in the two choice methods, not the six provided actions. */
public class MyCommander extends BaselineCommander {
    @Override protected SeekerAction chooseSeeker(Unit unit, SeekerFacts facts) {
        if (!facts.targetVisible()) return SeekerAction.SEARCH;
        return facts.interceptAvailable() ? SeekerAction.INTERCEPT : SeekerAction.PURSUE;
    }

    @Override protected RunnerAction chooseRunner(Unit unit, RunnerFacts facts) {
        if (facts.evading()) return RunnerAction.EVADE;
        return facts.rescueAssigned() ? RunnerAction.RESCUE : RunnerAction.COLLECT;
    }
}
