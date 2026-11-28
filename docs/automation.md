# 자동 실험 도구

브라우저 없이 경기를 자동으로 실행해 여러 시드, 상대 전략, A·B 진영에서의 성능을 CSV로 기록하는 도구입니다. 게임 엔진과 기존 전략 코드는 수정하지 않고, 엔진을 그대로 불러 사용합니다.

## 구성

| 경로 | 설명 |
|---|---|
| `scripts/Experiment.java` | 실험 실행기. 경기 실행, CSV 저장, 종합 집계 |
| `scripts/SelfTest.java` | 도구 자체 검증 (`--selftest`) |
| `scripts/experiment.bat` | Windows 실행 스크립트 |
| `scripts/experiment.sh` | macOS/Linux 실행 스크립트 |
| `results/evaluation/runs/` | 임시 결과 기본 저장 위치 (실행 시 자동 생성, `.gitignore`로 제외) |

기존 코드 재사용:
- 경기 엔진: `server/Main.java`의 `Main.Game` (서버가 쓰는 것과 같은 클래스)
- 전략 생성: `server/BotProfiles.java`, `qa/Bench.java`의 `Bench.make()`
- 시드 묶음: `qa/Bench.java`의 `TRAIN`(개발용), `HOLD`(최종 검증용)

## 실행 환경

- JDK 17 이상 (JRE만으로는 불가). 게임 실행과 같은 환경입니다.
- 실행 스크립트가 `server/*.java`, `qa/Bench.java`, `scripts/*.java`를 `scripts/out/`에 컴파일한 뒤 실행합니다. `scripts/out/`은 `.gitignore`로 제외됩니다.
- `code_version` 기록을 위해 `git`이 있으면 브랜치와 커밋을 읽습니다. 없으면 `nogit`으로 기록합니다.
- 항상 저장소 루트 기준으로 동작하므로 어느 위치에서 실행해도 됩니다.

## 실행 명령어

Windows:
```bat
scripts\experiment.bat --selftest
scripts\experiment.bat --me=student --opp=baseline --seeds=dev --label=first
```

macOS/Linux:
```sh
sh scripts/experiment.sh --selftest
sh scripts/experiment.sh --me=student --opp=baseline --seeds=dev --label=first
```

### 자주 쓰는 예

| 목적 | 명령 옵션 |
|---|---|
| 단일 경기 | `--me=student --opp=rush --seeds=20261116 --side=A` |
| 여러 시드 반복 | `--seeds=dev` 또는 `--seeds=100-120` |
| A·B 진영 교체 | `--side=both` (기본값) |
| baseline과 MyCommander 비교 | `--me=student --opp=baseline` |
| 제공 알고리즘 4종과 비교 | `--me=student --opp=combined,pressure,rush,rescue` |
| 기본 전체 실험 | 옵션 없이 실행 (상대: baseline과 제공 4종, 시드: dev, 양쪽 진영) |
| 최종 검증 | `--seeds=final --label=final` |

## 옵션

| 옵션 | 기본값 | 설명 |
|---|---|---|
| `--me=ID` | `student` | 평가 대상 전략 |
| `--opp=ID,ID,...` | `baseline,combined,pressure,rush,rescue` | 상대 전략 목록 |
| `--seeds=SPEC` | `dev` | `dev`, `final`, `default`, 쉼표 목록(`7,8,9`), 범위(`100-120`) |
| `--side=A\|B\|both` | `both` | `--me`가 맡는 진영. `both`면 진영을 교체해 두 번씩 실행 |
| `--out=DIR` | `results/evaluation/runs` | 결과 저장 디렉터리. 기본 위치는 GitHub에 올라가지 않는 임시 공간 |
| `--label=TEXT` | `run` | CSV 파일명과 `label` 열에 기록할 이름 |
| `--threads=N` | `min(4, CPU 수)` | 동시에 실행할 경기 수 |
| `--quiet` | 꺼짐 | 경기별 출력 생략 |
| `--selftest` | - | 도구 자체 검증 실행 후 종료. MyCommander 수정 여부와 무관하게 통과해야 함 |
| `--check-initial` | - | MyCommander가 baseline과 같은지 확인 후 종료. 전략 수정 전에만 의미가 있음 |
| `--list` | - | 사용 가능한 전략 ID 출력 |

### 전략 ID

| ID | 의미 |
|---|---|
| `student` | `server/MyCommander.java` (행동 횟수 집계 포함) |
| `baseline` | 수업 베이스라인 `BaselineCommander` (행동 횟수 집계 포함) |
| `combined`, `pressure`, `rush`, `rescue` | 제공 예시 4종 (협동형, 압박형, 수집형, 구출형) |
| `demo`, `old` | 서버에 남아 있는 기존 전략 (`DemoCommander`, `LegacyCommander`) |
| `idle` | 검증 전용. 아무도 움직이지 않음 |
| 클래스 이름 | `Commander`를 구현하고 인자 없는 생성자를 가진 클래스. 컴파일 대상(`server/`)에 있어야 함 |

`student`, `baseline`, 제공 4종은 웹 서버의 `/api/reset`이 만드는 것과 같은 방식으로 생성됩니다(제공 4종은 서버와 동일하게 `LoopGuard`로 감싸짐). 단, 자동 실험에서는 `student`·`baseline`을 행동 집계용 하위 클래스로 감쌉니다. 하위 클래스는 선택 결과를 그대로 반환하며 횟수만 셉니다.

### 시드 구분

| 값 | 시드 | 용도 |
|---|---|---|
| `dev` | 20261116, 7, 8, 9, 11, 15, 21, 42 (8개) | 전략 개발과 조건 조정 |
| `final` | 314, 631, 877, 1031, 2047, 3997, 6553, 8191, 12347, 22469, 33013, 73199 (12개) | 최종 성능 검증. 전략을 이 시드에 맞춰 조정하지 않음 |

두 묶음은 `qa/Bench.java`에 이미 정의된 값을 그대로 사용합니다.

- **`final`(HOLD) 시드는 잠정 검증용입니다.** 이미 기존 코드에 정의되어 있어 누구나 볼 수 있으므로, 어느 담당자도 전략을 조정하는 데 쓰지 않았다고 보장할 수 없습니다.
- 진짜 최종 검증에 쓸, 아직 어디에도 사용하지 않은 시드는 **실험 및 성능 분석 담당자가 별도로 선정**할 수 있습니다. 선정한 시드는 `--seeds=` 목록으로 지정하고(`split` 열에는 `custom`으로 기록), 사용한 시드와 선정 시점을 `docs/experiment-template.md` 양식에 기록합니다.
- 최종 검증 시드는 확정된 뒤 전략 최적화에 사용하지 않습니다. 최종 검증에서 나쁜 결과가 나오면 시드를 바꾸지 말고, 개발용 시드에서 원인을 분석해 전략을 고친 뒤 검증을 다시 합니다.

## 결과 저장

실행 한 번마다 두 파일이 만들어집니다. 파일명은 `<label>_<yyyyMMdd-HHmmss>_...`입니다.

| 파일 | 내용 |
|---|---|
| `<label>_<시각>_matches.csv` | 경기 1판당 1행 |
| `<label>_<시각>_summary.csv` | 상대별·진영별 종합 집계 |

콘솔에도 상대별 승/무/패, 승률, 평균 점수가 표로 출력됩니다.

### 임시 결과와 공유 결과

| 구분 | 저장 위치 | GitHub |
|---|---|---|
| 임시 결과 (탐색, 시험 실행) | 기본값 `results/evaluation/runs/` | 제외 (`.gitignore`) |
| 후보 전략 결과 (술래) | `results/seeker/<전략명>/` | 포함 |
| 후보 전략 결과 (도망자) | `results/runner/<전략명>/` | 포함 |
| 공식 비교·최종 검증 결과 | `results/evaluation/official/` | 포함 |

공유할 결과는 `--out`으로 저장 위치를 지정해 실행합니다.

```bat
scripts\experiment.bat --me=student --opp=baseline --seeds=dev --label=seeker-01 --out=results/seeker/seeker-01
```

후보 전략 하나당 폴더 하나에 다음을 함께 둡니다.
- `*_matches.csv`, `*_summary.csv` (자동 실험 결과)
- 분석 문서 (`docs/strategy-template.md` 양식을 복제해 작성)
- 스크린샷은 `screenshots/`에 두고 분석 문서에서 경로로 연결

CSV의 `code_version`에 브랜치, 커밋, `MyCommander.java` 해시가 기록되므로, 어떤 코드로 만든 결과인지 CSV만 보고 확인할 수 있습니다. `+dirty`가 붙은 결과는 커밋되지 않은 코드로 실행한 것이므로, 공유용 결과는 커밋 후에 다시 실행해 만듭니다.

## CSV 항목

### matches.csv (경기별)

모든 점수와 횟수는 `me`(평가 대상) 기준입니다.

| 열 | 의미 |
|---|---|
| `run_id`, `label` | 실행 시각 ID, 지정한 이름 |
| `code_version` | `브랜치@커밋[+dirty]\|MyCommander:해시8자리`. `+dirty`는 `server/`에 커밋되지 않은 변경이 있음을 뜻함. 해시는 `MyCommander.java` 내용에서 계산 |
| `split` | 시드 구분 (`dev`, `final`, `custom`) |
| `seed` | 경기 시드 |
| `me`, `opponent` | 전략 ID |
| `me_side` | `me`의 진영 (A 또는 B) |
| `end` | 엔진 종료 값 (`A_WIN`, `B_WIN`, `DRAW`) |
| `result` | `me` 기준 `WIN`, `LOSS`, `DRAW` |
| `end_reason` | `ALL_JAILED` 한쪽 도망자 전원 감금으로 즉시 종료, `BOTH_ALL_JAILED` 양쪽 동시 전원 감금, `TICK_LIMIT_SCORE` 360틱 종료 후 점수로 결정, `TICK_LIMIT_TIE` 360틱 종료 후 동점 |
| `ticks` | 종료 틱 |
| `me_score`, `opp_score`, `score_diff` | 최종 점수와 차이 (`me - opp`) |
| `me_captures` | `me`가 상대 도망자를 포획한 횟수 |
| `me_captured` | `me`의 도망자가 포획당한 횟수 |
| `me_points` | `me`가 점수를 수집한 횟수 (+1 단위) |
| `opp_points` | 상대가 점수를 수집한 횟수 |
| `me_rescues`, `opp_rescues` | 각 팀이 도망자를 구출한 횟수 |
| `first_capture_tick` | 첫 포획이 일어난 틱 (포획이 없으면 빈칸) |
| `act_PURSUE` ... `act_EVADE` | 행동별 선택 횟수. 단위는 유닛-틱(술래·도망자 각각 살아 있는 유닛이 틱마다 한 번). `me`가 `student` 또는 `baseline`일 때만 기록, 그 외에는 빈칸 |
| `audit_ok` | 점수 검산 결과. 최종 점수가 `5 x 포획 + 수집 + 구출 이전 점수`와 일치하면 `true` |
| `trace_hash` | 경기 전체 틱별 상태의 해시. 같은 시드와 전략이면 같은 값이어야 재현된 것 |

### summary.csv (종합)

`opponent`가 `ALL`인 행은 모든 상대의 합계이고, `me_side`가 `ALL`인 행은 A·B를 합친 값입니다.

| 열 | 의미 |
|---|---|
| `games`, `wins`, `draws`, `losses` | 경기 수와 결과 |
| `win_rate` | `wins / games` (무승부는 승으로 세지 않음) |
| `avg_me_score`, `avg_opp_score`, `avg_score_diff` | 평균 획득 점수, 평균 상대 점수, 평균 점수 차이 |
| `all_jailed_wins`, `score_wins` | 전원 감금 승리 수, 점수 승리 수 |
| `all_jailed_losses`, `score_losses` | 전원 감금 패배 수, 점수 패배 수 |
| `avg_ticks` | 평균 종료 틱 |
| `avg_me_captures`, `avg_me_captured`, `avg_me_points`, `avg_me_rescues` | 평균 포획, 피포획, 수집, 구출 횟수 |

## 팀원별 활용 방법

### 술래 전략 담당
1. 기준 결과를 만듭니다. 수정 전 코드(baseline)로 개발용 시드를 실행합니다.
   `--me=baseline --opp=combined,pressure,rush,rescue --seeds=dev --label=seeker-base`
2. `chooseSeeker()` 조건을 한 번에 하나만 바꿉니다.
3. 수정판으로 같은 시드·상대·진영 조건에서 실행합니다.
   `--me=student --opp=combined,pressure,rush,rescue --seeds=dev --label=seeker-01`
4. 다음 열을 기준과 비교합니다: `act_PURSUE`, `act_INTERCEPT`, `act_SEARCH`, `me_captures`, `first_capture_tick`, `avg_score_diff`, 승률.
5. 결과 CSV와 분석 문서를 `results/seeker/<전략명>/`에 저장하고 `strategy/seeker` 브랜치에서 PR을 만듭니다.

### 도망자 전략 담당
1. 술래 담당과 같은 방식으로 기준 결과를 만듭니다 (`--label=runner-base`).
2. `chooseRunner()` 조건을 한 번에 하나만 바꿉니다.
3. 수정판으로 같은 조건에서 실행합니다 (`--label=runner-01`).
4. 다음 열을 기준과 비교합니다: `act_COLLECT`, `act_RESCUE`, `act_EVADE`, `me_points`, `me_captured`, `me_rescues`, `avg_score_diff`, 승률.
5. 결과 CSV와 분석 문서를 `results/runner/<전략명>/`에 저장하고 `strategy/runner` 브랜치에서 PR을 만듭니다.

### 개발 및 통합 담당
- 통합본 `MyCommander`를 같은 방식으로 실행하고, 전략 담당자의 CSV와 `code_version`을 대조해 통합 효과를 확인합니다.
- 통합 후에는 술래·도망자 변경을 합친 결과가 각각의 결과와 일치하는 방향인지 확인합니다.

### 실험 및 성능 분석 담당
- 기준(baseline)과 제공 4종을 같은 시드·진영으로 실행해 비교 기준표를 만듭니다.
- 후보 전략 결과를 같은 조건으로 재실행해 재현되는지 확인합니다 (`trace_hash`가 같아야 함).
- 최종 검증은 아직 사용하지 않은 시드로 한 번만 실행하고, 결과를 `results/evaluation/official/`에 저장합니다.
- `summary.csv`를 `docs/experiment-template.md` 양식에 옮기고, 전원 감금 승리와 점수 승리를 나누어 해석합니다.

### 동일 조건 비교 방법
기준과 수정판을 비교할 때는 다음을 모두 같게 합니다.
- 시드 목록 (`--seeds`)
- 상대 전략 (`--opp`)
- 진영 조건 (`--side`, 가능하면 `both`)
- 실험 도구 버전 (같은 브랜치의 `scripts/`)

다른 것은 `MyCommander.java`(또는 `--me`)뿐이어야 합니다. 시드가 같아도 진영이 다르면 다른 경기이므로 진영별 결과(`me_side`)도 함께 봅니다.

### 실제 게임 화면 검증은 별도로 필요합니다
자동 실험은 승률과 점수 같은 **결과**를 측정합니다. 변경한 조건이 의도한 장면에서 실제로 작동했는지는 자동 결과만으로 알 수 없습니다. 다음은 게임 화면에서 직접 확인합니다.
- 변경 조건을 만족하는 장면에서 기존판과 수정판이 선택한 행동과 실제 이동 칸이 다른지
- 변경 조건을 만족하지 않는 장면에서 기존 행동이 유지되는지
- 확인한 장면은 스크린샷으로 `screenshots/`에 저장하고 분석 문서에 기록

행동 횟수 열(`act_*`)이 달라졌다는 사실은 조건이 작동했을 가능성을 보여줄 뿐 같은 장면의 비교를 대신하지 못합니다.

### 최종 검증 시드 원칙
- 개발용 시드(`dev`)에서만 전략을 조정합니다.
- 최종 검증 시드는 전략 최적화에 사용하지 않습니다. 사용한 뒤에는 그 시드를 다시 개발용으로 돌리지 않습니다.

## 검증 방법

### 도구 검증 (`--selftest`)
MyCommander를 수정한 뒤에도 통과해야 하는 검사입니다.

| 검사 | 내용 |
|---|---|
| 재현성 | 같은 시드·전략·진영의 반복 실행이 같은 `trace_hash`를 만드는지 |
| 기존 도구와 일치 | `qa/Bench.java`의 `Bench.one()` 결과와 틱, 점수, 포획, 구출, 수집, 첫 포획 틱이 같은지 (A·B 진영 모두) |
| 진영 교체 | 같은 경기를 두 전략의 관점에서 보았을 때 `me`/`opp` 열이 서로 반대로 기록되는지 |
| 360틱 종료 | 아무도 움직이지 않는 `idle` 대 `idle`이 360틱에 무승부로 끝나는지 |
| 전원 감금 즉시 종료 | `pressure` 대 `idle`에서 360틱 전에 `ALL_JAILED`로 끝나는지 |
| 점수 검산 | 최종 점수가 포획·수집·구출 이벤트 합과 일치하는지 |
| 행동 집계 | `student`의 행동 횟수가 기록되는지 |

### 초기 상태 확인 (`--check-initial`)
`MyCommander`가 baseline과 경기 전체가 같은지 확인합니다. **전략을 수정하기 전의 초기 코드에서만 통과해야 하며, 수정 후에 실패하는 것은 정상입니다.** 그래서 `--selftest`와 분리했습니다. 수정 전에 한 번 실행해 두면 기준이 baseline과 같다는 근거가 됩니다.

### 병렬 실행 재현성 확인
같은 실험을 `--threads=1`과 `--threads=4`로 실행해 `matches.csv`의 `trace_hash`와 점수가 경기별로 같은지 비교합니다. 경기 순서는 입력 순서대로 기록되므로 두 파일을 열 단위로 비교할 수 있습니다.

## 확인된 제한 사항

- 경기 1판에 수 초가 걸립니다. 엔진이 매 틱 화면용 상태(시야 계산 포함)를 만들고, 이를 수정하지 않았기 때문입니다. 기본 전체 실험(상대 5종 x 8시드 x 양쪽 진영 = 80판)은 CPU 코어 수에 따라 수 분이 걸립니다. 처음에는 `--opp`, `--seeds`를 줄여 실행하세요.
- 행동별 선택 횟수는 `student`와 `baseline`만 집계됩니다. 제공 4종은 내부 구현을 수정하지 않는 조건에서 행동 선택을 가로챌 수 없어 집계하지 않고 빈칸으로 둡니다.
- 행동 횟수는 `MyCommander`의 `chooseSeeker()`·`chooseRunner()`가 호출될 때 센 값입니다. 클래스 이름으로 지정한 임의의 전략은 집계되지 않습니다.
- `me`가 제공 4종일 때는 포획, 수집, 구출 횟수와 점수는 기록되지만 행동 열은 비어 있습니다.
- 시드가 같아도 A·B 진영이 바뀌면 출발 위치와 감옥 위치가 달라 다른 경기입니다. 비교는 같은 진영끼리, 또는 진영을 모두 포함해서 합니다.
- 구출 횟수는 구출된 유닛 수입니다. 구출로 이전된 점수는 `audit_ok` 검산에는 쓰이지만 별도 열로 내보내지 않습니다.
- 한 경기의 `first_capture_tick`은 양 팀을 통틀어 첫 포획입니다.
- `--check-initial`은 MyCommander 수정 후 실패하는 것이 정상입니다.
- `final`(HOLD) 시드는 잠정 검증용입니다. 최종 검증 시드의 확정은 실험 담당자의 몫입니다.
- 자동 탐색(전략 후보 생성·최적화)은 아직 구현하지 않았습니다. 이 도구는 측정만 합니다.
