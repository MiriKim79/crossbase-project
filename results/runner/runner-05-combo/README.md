# 전략 분석 및 실험 결과 양식

---

## 1. 기본 정보

| 항목 | 내용 |
|---|---|
| 작성자 | 이은샘 |
| 담당 역할 | 도망자 전략 |
| 작성일 | 2026-11-29 |
| 전략명 | runner-05 조합 — combo-r8c1 / combo-r8h / combo-all (runner-02~04에서 보류한 전략을 합친 3개 전략) |
| 전략 목표 | 보류한 조건들을 합쳐, 각 조건의 작은 개선이 더해지는지를 확인한다. |

## 2. 행동 선택 조건

### 변경 전 (기존 조건)
```java
// chooseRunner 기존 코드 (수업)
// 술래 거리 4 이하이면 회피 시작, 6 초과가 3틱 계속되면 회피 종료
// 회피하고 있을 때가 아니면, 구출 담당은 구출, 아니면 수집하기
if (facts.evading()) return RunnerAction.EVADE;
return facts.rescueAssigned() ? RunnerAction.RESCUE : RunnerAction.COLLECT;
```

### 변경 후
```java
// [combo-r8c1] ① 구출 포기(rescue-evade8) + ② 2번 조심형(role-c1)
int d = facts.nearestVisibleSeeker();
if (facts.rescueAssigned() && d >= 0 && d <= 8) return RunnerAction.EVADE;
if (unit.id() % 5 == 2 && d >= 0 && d <= 6) return RunnerAction.EVADE;
if (facts.evading()) return RunnerAction.EVADE;
return facts.rescueAssigned() ? RunnerAction.RESCUE : RunnerAction.COLLECT;

// [combo-r8h] ① 구출 포기(rescue-evade8) + ③ 빨리 복귀(early1-hidden)
int d = facts.nearestVisibleSeeker();
if (facts.rescueAssigned() && d >= 0 && d <= 8) return RunnerAction.EVADE;
if (facts.evading() && d == -1 && facts.safeTicks() >= 1)
    return facts.rescueAssigned() ? RunnerAction.RESCUE : RunnerAction.COLLECT;
if (facts.evading()) return RunnerAction.EVADE;
return facts.rescueAssigned() ? RunnerAction.RESCUE : RunnerAction.COLLECT;

// [combo-all] ① + ② + ③ 모두 합침
int d = facts.nearestVisibleSeeker();
if (facts.rescueAssigned() && d >= 0 && d <= 8) return RunnerAction.EVADE;
if (unit.id() % 5 == 2 && d >= 0 && d <= 6) return RunnerAction.EVADE;
if (facts.evading() && d == -1 && facts.safeTicks() >= 1)
    return facts.rescueAssigned() ? RunnerAction.RESCUE : RunnerAction.COLLECT;
if (facts.evading()) return RunnerAction.EVADE;
return facts.rescueAssigned() ? RunnerAction.RESCUE : RunnerAction.COLLECT;
```
전체 `MyCommander.java` 코드: 이 폴더의 `runner-05-combo-r8c1.java.txt`, `runner-05-combo-r8h.java.txt`, `runner-05-combo-all.java.txt`

- 사용한 사실값: `rescueAssigned()`, `nearestVisibleSeeker()`, `evading()`, `safeTicks()`, 그리고 `unit.id()`(도망자 구분)
- 변경한 행동:
  - ① 구출 담당이고 술래가 5~8칸에 보이면 `RESCUE` -> `EVADE`
  - ② 2번 도망자는 술래가 5~6칸에 보이면 `COLLECT` / `RESCUE` -> `EVADE`
  - ③ 술래가 안 보이는 회피 유지 구간에서 `EVADE` -> `COLLECT` / `RESCUE`

### 변경 이유 및 기대 효과
- 변경 이유: 단독 실험에서 rescue-evade8(+0.55), early1-hidden(+0.24), role-c1(+0.10)이 베이스라인보다 평균 점수 차이가 조금 나았다(괄호는 짝지은 비교의 점수 차이 변화). 세 조건은 각각 구출 담당 / 2번 도망자 / 술래가 안 보이는 회피 유지 구간에만 작동해 서로 겹치지 않는다.
- 기대 효과: 겹치지 않는 조건을 합치면 작은 개선이 더해진다. 반대로 합쳐도 좋아지지 않는다면, 단독 실험의 작은 개선이 우연(오차)이었다는 근거가 된다.

## 3. 실험 조건

| 항목 | 내용 |
|---|---|
| 실험 시드 | 개발용 8개 (`--seeds=dev`): 20261116, 7, 8, 9, 11, 15, 21, 42. 정승빈 seed-plan의 개발 시드와 같다 |
| 상대 알고리즘 | 협동형 / 압박형 / 수집형 / 구출형 / 기타 (수업 베이스라인). 상대마다 16경기 |
| 진영 | MyCommander가 A팀 / B팀 — 시드마다 진영을 바꿔 두 번씩 실행했다 (`--side=both`). 후보당 80경기 |
| 코드 버전 | `strategy/runner`, 커밋 `629be21`. `chooseRunner()`만 로컬에서 수정해 실행했고, 술래 조건은 베이스라인 그대로다. 그래서 CSV의 `code_version`에 `+dirty`가 붙어 있다. 실행한 코드는 이 폴더의 `.java.txt` 파일과 같다 |
| 비교 대상 | 수업 베이스라인. runner-01과 같은 기준 결과다 (`results/runner/runner-00-baseline/`, `MyCommander:74e7becb`) |

## 4. 행동 비교

장면은 기존판과 수정판을 같은 시드/상대/진영으로 나란히 실행해 찾았다. 두 판에서 도망자의 선택이 처음 달라진 틱을 골랐다. 그 틱 전까지는 두 경기가 완전히 같으므로, 같은 상황에서 선택만 다른 장면이다. 공통 조건은 시드 20261116, MyCommander A팀, 수집형 B팀이고, 위치는 층 (x, y)로 적는다.

### 4-1. 조건 충족 장면
| 항목 | 기존판 | 수정판 |
|---|---|---|
| [combo-r8c1] 장면 (틱, 위치) | 55틱, 도망자 id 2, 2층 (15,5) | 같음 |
| [combo-r8c1] 사실값 | `nearestVisibleSeeker=6`, `safeTicks=0`, `evading=false`, `rescueAssigned=false`. 술래 id 6이 2층 (17,9)에 보임 | 같음 |
| [combo-r8c1] 선택 행동 | `COLLECT` | `EVADE` (② 조심형, 거리 6 ≤ 6) |
| [combo-r8c1] 실제 이동 칸 | 2층 (15,6) — 술래 쪽(아래) | 2층 (14,5) — 술래 반대쪽(왼쪽) |
| [combo-r8h] 장면 (틱, 위치) | 70틱, 도망자 id 2, 2층 (24,5) | 같음 |
| [combo-r8h] 사실값 | `nearestVisibleSeeker=-1`, `safeTicks=1`, `evading=true`, `rescueAssigned=false`. 보이는 술래 없음 | 같음 |
| [combo-r8h] 선택 행동 | `EVADE` | `COLLECT` (③ 술래가 안 보이고 safeTicks 1 ≥ 1) |
| [combo-r8h] 실제 이동 칸 | 2층 (25,5) | 2층 (23,5) — 반대 방향 |
| [combo-all] 장면 (틱, 위치) | 55틱, 도망자 id 2, 2층 (15,5) — combo-r8c1과 같은 장면 | 같음 |
| [combo-all] 사실값 | combo-r8c1과 같음 | 같음 |
| [combo-all] 선택 행동 | `COLLECT` | `EVADE` (② 조심형) |
| [combo-all] 실제 이동 칸 | 2층 (15,6) | 2층 (14,5) |

조합의 첫 분기 장면은 구성 후보의 단독 장면과 같다(combo-r8c1/combo-all = runner-03 role-c1의 55틱, combo-r8h = runner-02 early1-hidden의 70틱). 조건이 서로 다른 장면에서만 작동하고, 먼저 걸리는 조건이 그대로 행동을 정한다.

### 4-2. 조건 미충족 장면
| 항목 | 내용 |
|---|---|
| 장면 (틱, 위치) | 35틱, 도망자 id 4, 1층 (15,13). 술래 id 5가 6칸 거리에 보임 (`safeTicks=0`, `evading=false`, `rescueAssigned=false`). 세 후보 모두 같은 장면 |
| 기존 행동 유지 여부 | 유지 — combo-r8c1, combo-r8h, combo-all 모두 기존판과 같은 `COLLECT` |
| 비고 | 4번 도망자는 구출 담당도 조심형도 아니고, 회피 중도 아니라서 ①②③ 어느 조건에도 해당하지 않는다. 첫 분기 전까지(combo-r8c1/combo-all은 54틱, combo-r8h는 69틱까지) 모든 도망자의 선택이 기존판과 같았다 |

### 4-3. 행동 비교 스크린샷
- 경로: 별도 촬영하지 않음 — 첫 분기 장면이 runner-03(55틱), runner-02(70틱)의 장면과 같으므로 그 스크린샷을 함께 쓴다
- 설명: `screenshots/runner-03-*-seed20261116-t55.png`(combo-r8c1/combo-all), `screenshots/runner-02-*-seed20261116-t70.png`(combo-r8h)

## 5. 실험 결과표

후보마다 80경기다. 경기별 표는 같은 폴더의 [경기별결과.md](경기별결과.md)에 있고, 원본 CSV는 이 폴더와 `results/runner/runner-00-baseline/`에 있다. 요약표의 피포획 아래 행은 도망자 전략 비교를 위해 추가했다.

### 기준: 수업 베이스라인

경기별 결과 80경기: [경기별결과.md](경기별결과.md#기준-수업-베이스라인) (원본: `runner-baseline_matches.csv`)

| 요약 | 값 |
|---|---|
| 경기 수 | 80 |
| 승률 | 17.5% (14승 0무 66패) |
| 평균 획득 점수 | 27.78 |
| 평균 상대 점수 | 43.18 |
| 평균 점수 차이 | -15.40 |
| 피포획 (경기당) | 3.99 |
| 수집 점수 (경기당) | 14.20 |
| 우리 구출 (경기당) | 2.21 |
| 전원 감금 패배 | 42경기 |
| EVADE 선택 수 (경기당) | 214 |

### combo-r8c1

경기별 결과 80경기: [경기별결과.md](경기별결과.md#combo-r8c1) (원본: `runner-05-combo-r8c1_matches.csv`)

| 요약 | 값 |
|---|---|
| 경기 수 | 80 |
| 승률 | 13.8% (11승 1무 68패) |
| 평균 획득 점수 | 26.19 |
| 평균 상대 점수 | 44.31 |
| 평균 점수 차이 | -18.13 |
| 피포획 (경기당) | 3.84 |
| 수집 점수 (경기당) | 12.79 |
| 우리 구출 (경기당) | 1.91 |
| 전원 감금 패배 | 42경기 |
| EVADE 선택 수 (경기당) | 212 |

### combo-r8h

경기별 결과 80경기: [경기별결과.md](경기별결과.md#combo-r8h) (원본: `runner-05-combo-r8h_matches.csv`)

| 요약 | 값 |
|---|---|
| 경기 수 | 80 |
| 승률 | 8.8% (7승 1무 72패) |
| 평균 획득 점수 | 23.75 |
| 평균 상대 점수 | 41.86 |
| 평균 점수 차이 | -18.11 |
| 피포획 (경기당) | 4.19 |
| 수집 점수 (경기당) | 12.38 |
| 우리 구출 (경기당) | 1.90 |
| 전원 감금 패배 | 52경기 |
| EVADE 선택 수 (경기당) | 180 |

### combo-all

경기별 결과 80경기: [경기별결과.md](경기별결과.md#combo-all) (원본: `runner-05-combo-all_matches.csv`)

| 요약 | 값 |
|---|---|
| 경기 수 | 80 |
| 승률 | 16.3% (13승 1무 66패) |
| 평균 획득 점수 | 24.86 |
| 평균 상대 점수 | 41.56 |
| 평균 점수 차이 | -16.70 |
| 피포획 (경기당) | 3.95 |
| 수집 점수 (경기당) | 12.06 |
| 우리 구출 (경기당) | 1.94 |
| 전원 감금 패배 | 50경기 |
| EVADE 선택 수 (경기당) | 180 |

## 6. 평가

### 전략의 장점
- 조건끼리 충돌하지 않는다. 4-1처럼 각 조건은 자기 장면에서만 작동하고, 4-2처럼 해당하지 않는 도망자는 기존 행동을 유지한다.
- combo-r8c1은 피포획이 3.84로 베이스라인(3.99)보다 조금 적다.
- 실험 목적 중 하나였던 "단독 개선이 진짜인지 확인"에는 답을 얻었다(아래 실패 사례).

### 불리한 상황 및 실패 사례
같은 시드/상대/진영의 베이스라인 경기와 비교해 점수 차이가 가장 크게 나빠진 경기를 골랐다.

| 상황 | 시드, 틱 | 원인 | 스크린샷 |
|---|---|---|---|
| [공통] 단독으로는 조금 나았던 후보를 합쳤는데 모두 나빠짐 | 80경기 평균 | 짝지은 비교의 점수 차이 변화가 단독 +0.55 / +0.24 / +0.10에서 조합 combo-r8c1 -2.73(±1.74), combo-r8h -2.71(±1.20), combo-all -1.30(±1.82)으로 바뀌었다. 겹치지 않는 조건을 합치면 효과가 더해져야 하는데, 오히려 나빠졌다. 단독 실험의 작은 개선은 진짜 효과가 아니라 오차였을 가능성이 크다 | 미확인 |
| [공통] 구출이 줄어 상대 점수를 덜 가져옴 | 80경기 평균 | 구출이 2.21 -> 1.90~1.94로 세 조합 모두 줄었다. rescue-evade8 단독(2.19)보다도 적다. 정확한 원인은 미확인이다. 조심형/빨리 복귀 조건 때문에 도망자 위치가 달라져, 구출 담당이 정해지는 장면 자체가 바뀌었을 수 있다 | 미확인 |
| [combo-r8c1/combo-all] 베이스라인이 일찍 이긴 경기를 놓침 | 시드 9, A팀, 협동형 상대. 첫 포획 51틱, 286틱에 전원 감금 패배 47:75 (베이스라인은 97틱 전원 감금 승리 25:10) | 피포획이 1 -> 8회로 늘었다. runner-01~03에서도 가장 크게 나빠졌던 경기다. 베이스라인이 97틱에 운 좋게 끝낸 경기라 조건이 조금만 달라져도 놓친다 | 미확인 |
| [combo-r8h] 일찍 복귀하다 전원 감금 | 시드 9, A팀, 수업 베이스라인 상대. 첫 포획 68틱, 146틱에 전원 감금 패배 26:32 (베이스라인은 290틱 전원 감금 승리 47:20) | 승률 8.8%, 전원 감금 패배 52경기로 세 조합 중 가장 나빴다. early1-hidden의 약점(시야 밖 술래에게 다시 잡힘)이 그대로 들어왔다 | 미확인 |
| [combo-all] 조건을 다 넣자 수집이 가장 적음 | 시드 8, A팀, 수업 베이스라인 상대. 78틱에 전원 감금 패배 4:26 (베이스라인은 346틱 전원 감금 승리 30:19) | 수집이 경기당 12.06으로 15개 후보 중 가장 적었다. 회피/구출 포기 조건이 늘수록 점수를 모으는 시간이 줄어든다 | 미확인 |

### 추가 개선 방향
- runner-01~05의 15개 후보 모두 짝지은 비교의 점수 차이 변화가 -2.73 ~ +0.55였다. 어느 것도 오차 범위를 넘어 베이스라인보다 낫다고 할 수 없다. `chooseRunner()`에서 쓸 수 있는 사실값 4개로 회피/구출 시점만 바꿔서는 성능을 크게 바꾸기 어렵다.
- 수집형/구출형 상대 전패는 15개 후보 어디에서도 바뀌지 않았다. 점수 차이를 줄이려면 술래 쪽(`chooseSeeker()`) 개선이 더 중요해 보인다. 술래 담당(유호승)에게 공유한다.
- 단독 후보 중 가장 나았던 rescue-evade8을 추가 개발 시드 100~139(400경기)로 다시 확인했다. 짝지은 점수 차이 변화가 -1.30(±0.53)으로, 베이스라인보다 나빴다(runner-04 5번 추가 검증 참고). 조합이 나빠진 결과와 같은 방향이며, 단독 실험의 작은 개선이 우연이었다는 판단을 뒷받침한다.

## 7. 최종 적용 추천

| 항목 | 내용 |
|---|---|
| 추천 여부 | 비추천 (combo-r8c1, combo-r8h, combo-all 모두) |
| 근거 | 세 조합 모두 베이스라인보다 승률(17.5% -> 13.8% / 8.8% / 16.3%)과 평균 점수 차이(-15.40 -> -18.13 / -18.11 / -16.70)가 낮다. 구성 후보 단독보다도 나빠, 조합으로 얻는 이득이 없었다 |

## 8. 팀별 공유 준비 (1분 이내)
1. 무엇을 바꿨는가? 단독 실험에서 조금 나아 보였던 조건 세 개(위험한 구출 포기, 2번 도망자 조심형, 술래가 안 보이면 빨리 복귀)를 합쳤다.
2. 같은 상황에서 기존판과 수정판의 행동이 어떻게 달라졌는가? 시드 20261116의 55틱에 2번 도망자는 술래 6칸에서 피했고, 같은 경기 35틱에 4번 도망자는 같은 거리에서도 기존처럼 점수를 주우러 갔다. 조건이 각자 맡은 장면에서만 작동했다.
3. 변경한 규칙은 어떤 상황에서 불리해지는가? 합쳐도 좋아지지 않고 오히려 나빠졌다. 회피와 구출 포기 조건이 늘수록 수집과 구출이 줄어든다. 단독 실험의 작은 개선은 우연이었을 가능성이 크다.
