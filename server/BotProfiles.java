final class BotProfiles {
    static final String DEFAULT_A = "combined", DEFAULT_B = "rush";
    static Commander create(String id) {
        Commander base = switch(id) {
            case "demo" -> new DemoCommander();        // compatibility, not advertised
            case "baseline" -> new BaselineCommander(); // compatibility, not advertised
            case "student" -> new MyCommander();
            case "combined" -> new CombinedVariant();
            case "pressure" -> new PressureVariant();
            case "rush" -> new RushRunner();
            case "rescue" -> new RescueFirst();
            default -> throw new IllegalArgumentException("Unknown bot profile");
        };
        return id.equals("demo") || id.equals("baseline") || id.equals("student") ? base : new LoopGuard(base);
    }
    static String json(String a,String b) {
        return "{\"a\":\""+a+"\",\"b\":\""+b+"\",\"options\":["
            +"{\"id\":\"combined\",\"label\":\"협동형 · 우회 수집 + 예측 추격\"},"
            +"{\"id\":\"pressure\",\"label\":\"압박형 · 통로 선점 + 합동 포획\"},"
            +"{\"id\":\"rush\",\"label\":\"수집형 · 점수 분담 + 근거리 회피\"},"
            +"{\"id\":\"rescue\",\"label\":\"구출형 · 안전한 한 명 우선 투입\"},"
            +"{\"id\":\"student\",\"label\":\"내 선택 기준(MyCommander)\",\"custom\":true}]}";
    }
}