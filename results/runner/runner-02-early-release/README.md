# 전략 분석 및 실험 결과 양식

---

## 1. 기본 정보

| 항목 | 내용 |
|---|---|
| 작성자 | 이은샘 |
| 담당 역할 | 도망자 전략 |
| 작성일 | 2026-11-29 |
| 전략명 | runner-02 회피 빨리 끝내기 — early1 / early2 / early1-hidden (같은 아이디어에서 회피 종료 조건만 바꾼 3개 전략) |
| 전략 목표 | 술래가 멀어진 뒤 언제 회피를 끝내고 점수 수집으로 돌아갈지를 판단한다. |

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
// [early1] 술래가 멀어진 지 1틱 되면 회피 종료
if (facts.evading() && facts.safeTicks() >= 1)
    return facts.rescueAssigned() ? RunnerAction.RESCUE : RunnerAction.COLLECT;
if (facts.evading()) return RunnerAction.EVADE;
return facts.rescueAssigned() ? RunnerAction.RESCUE : RunnerAction.COLLECT;

// [early2] 술래가 멀어진 지 2틱 되면 회피 종료
if (facts.evading() && facts.safeTicks() >= 2)
    return facts.rescueAssigned() ? RunnerAction.RESCUE : RunnerAction.COLLECT;
if (facts.evading()) return RunnerAction.EVADE;
return facts.rescueAssigned() ? RunnerAction.RESCUE : RunnerAction.COLLECT;

// [early1-hidden] 술래가 안 보인 지 1틱 되면 회피 종료
if (facts.evading() && facts.nearestVisibleSeeker() == -1 && facts.safeTicks() >= 1)
    return facts.rescueAssigned() ? RunnerAction.RESCUE : RunnerAction.COLLECT;
if (facts.evading()) return RunnerAction.EVADE;
return facts.rescueAssigned() ? RunnerAction.RESCUE : RunnerAction.COLLECT;
```
전체 `MyCommander.java` 코드: 이 폴더의 `runner-02-early1.java.txt`, `runner-02-early2.java.txt`, `runner-02-early1-hidden.java.txt`

- 사용한 사실값: `evading()`, `safeTicks()`, `nearestVisibleSeeker()`, `rescueAssigned()`
- 변경한 행동: 회피 유지 구간(술래가 멀어졌는데 아직 `evading=true`인 1~2틱)에서 `EVADE` -> `COLLECT` / `RESCUE`. early1-hidden은 그중 술래가 시야에 없는 경우만 바꾼다

### 변경 이유 및 기대 효과
- 변경 이유: runner-01에서 회피를 오래 하면(evade6) 덜 잡히는 대신 수집이 줄어 점수 차가 나빠졌다. 반대로 회피 유지를 아예 없애면(evade3) 포획이 크게 늘었다. 그래서 회피 유지를 없애지 않고 시간만 줄여 본다.
- 기대 효과: 회피 유지 시간이 짧아져 수집이 늘고, 술래가 이미 멀어진 뒤라 포획은 크게 늘지 않는다.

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
| [early1] 장면 (틱, 위치) | 59틱, 도망자 id 2, 2층 (13,5) | 같음 |
| [early1] 사실값 | `nearestVisibleSeeker=21`, `safeTicks=1`, `evading=true`, `rescueAssigned=false`. 술래 id 5가 1층 (3,15)에 멀리 보임 | 같음 |
| [early1] 선택 행동 | `EVADE` (아직 회피 유지 중) | `COLLECT` (safeTicks 1 ≥ 1) |
| [early1] 실제 이동 칸 | 2층 (14,5) — 술래 반대쪽 | 2층 (12,5) — 점수 쪽 |
| [early2] 장면 (틱, 위치) | 60틱, 도망자 id 2, 2층 (14,5) | 같음 |
| [early2] 사실값 | `nearestVisibleSeeker=23`, `safeTicks=2`, `evading=true`, `rescueAssigned=false`. 술래 id 5가 1층 (2,15)에 멀리 보임 | 같음 |
| [early2] 선택 행동 | `EVADE` | `COLLECT` (safeTicks 2 ≥ 2) |
| [early2] 실제 이동 칸 | 2층 (15,5) | 2층 (15,5) — 선택은 달랐지만 이동 칸은 같다! |
| [early1-hidden] 장면 (틱, 위치) | 70틱, 도망자 id 2, 2층 (24,5) | 같음 |
| [early1-hidden] 사실값 | `nearestVisibleSeeker=-1`, `safeTicks=1`, `evading=true`, `rescueAssigned=false`. 보이는 술래 없음 | 같음 |
| [early1-hidden] 선택 행동 | `EVADE` (마지막으로 본 술래 위치 기준으로 계속 회피) | `COLLECT` (술래가 안 보이고 safeTicks 1 ≥ 1) |
| [early1-hidden] 실제 이동 칸 | 2층 (25,5) | 2층 (23,5) — 반대 방향 |

### 4-2. 조건 미충족 장면
| 항목 | 내용 |
|---|---|
| 장면 (틱, 위치) | 36틱, 도망자 id 4, 1층 (15,12). 술래 id 5가 4칸 거리에 보임 (`safeTicks=0`, `evading=true`). 세 후보 모두 같은 장면 |
| 기존 행동 유지 여부 | 유지 — early1, early2, early1-hidden 모두 기존판과 같은 `EVADE` |
| 비고 | 술래가 가까이 있는 동안(`safeTicks=0`)에는 회피를 풀지 않는다. 첫 분기 전까지(early1은 58틱, early2는 59틱, early1-hidden은 69틱까지) 모든 도망자의 선택이 기존판과 같았다 |

### 4-3. 행동 비교 스크린샷
- 경로: `screenshots/runner-02-before-seed20261116-t70.png` (기존판), `screenshots/runner-02-after-seed20261116-t70.png` (early1-hidden) — 촬영 예정
- 설명: 4-1의 early1-hidden 장면이다. 웹 화면에서 A팀 MyCommander, B팀 수집형, 시드 20261116으로 70~71틱을 캡처한다. 기존판에서는 id 2 도망자가 오른쪽(25,5)으로, 수정판에서는 왼쪽(23,5)으로 움직인다.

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

### early1

경기별 결과 80경기: [경기별결과.md](경기별결과.md#early1) (원본: `runner-02-early1_matches.csv`)

| 요약 | 값 |
|---|---|
| 경기 수 | 80 |
| 승률 | 8.8% (7승 0무 73패) |
| 평균 획득 점수 | 25.56 |
| 평균 상대 점수 | 42.01 |
| 평균 점수 차이 | -16.45 |
| 피포획 (경기당) | 4.28 |
| 수집 점수 (경기당) | 12.68 |
| 우리 구출 (경기당) | 2.25 |
| 전원 감금 패배 | 50경기 |
| EVADE 선택 수 (경기당) | 181 |

### early2

경기별 결과 80경기: [경기별결과.md](경기별결과.md#early2) (원본: `runner-02-early2_matches.csv`)

| 요약 | 값 |
|---|---|
| 경기 수 | 80 |
| 승률 | 11.3% (9승 0무 71패) |
| 평균 획득 점수 | 27.71 |
| 평균 상대 점수 | 45.11 |
| 평균 점수 차이 | -17.40 |
| 피포획 (경기당) | 4.58 |
| 수집 점수 (경기당) | 14.08 |
| 우리 구출 (경기당) | 2.43 |
| 전원 감금 패배 | 51경기 |
| EVADE 선택 수 (경기당) | 193 |

### early1-hidden

경기별 결과 80경기: [경기별결과.md](경기별결과.md#early1-hidden) (원본: `runner-02-early1-hidden_matches.csv`)

| 요약 | 값 |
|---|---|
| 경기 수 | 80 |
| 승률 | 16.3% (13승 0무 67패) |
| 평균 획득 점수 | 26.83 |
| 평균 상대 점수 | 41.99 |
| 평균 점수 차이 | -15.16 |
| 피포획 (경기당) | 4.48 |
| 수집 점수 (경기당) | 12.73 |
| 우리 구출 (경기당) | 2.48 |
| 전원 감금 패배 | 49경기 |
| EVADE 선택 수 (경기당) | 182 |

## 6. 평가

### 전략의 장점
- early1-hidden: 평균 점수 차이(-15.40 -> -15.16)와 평균 상대 점수(43.18 -> 41.99)가 지금까지 후보 중 가장 나았다. 80경기 중 24경기는 결과가 베이스라인과 완전히 같아, 술래가 확실히 안 보일 때만 바뀌는 안전한 변경이다.
- 세 후보 모두 경기당 EVADE 선택이 214 -> 181~193으로 줄어, 회피 시간을 줄인다는 의도대로 작동했다.

### 불리한 상황 및 실패 사례
같은 시드/상대/진영의 베이스라인 경기와 비교해 점수 차이가 가장 크게 나빠진 경기를 골랐다.

| 상황 | 시드, 틱 | 원인 | 스크린샷 |
|---|---|---|---|
| [공통] 회피를 일찍 풀었는데 수집이 늘지 않음 | 80경기 평균 | 예상과 달리 수집 점수가 14.20 -> 12.68(early1) / 14.08(early2) / 12.73(early1-hidden)으로 늘지 않았고, 피포획은 3.99 -> 4.28 / 4.58 / 4.48로 늘었다. 술래가 시야에서 사라져도 가까이 있는 경우가 많아, 일찍 돌아온 도망자가 다시 잡혔다. 잡혀 있는 동안은 수집도 못 한다 | 미확인 |
| [early1] 술래가 멀리 보이는데 회피를 풀다 연속 포획 | 시드 9, A팀, 협동형 상대. 첫 포획 51틱, 213틱에 전원 감금 패배 41:73 (베이스라인은 97틱 전원 감금 승리 25:10) | 6칸 넘게 보이는 술래가 다시 다가오는데 회피를 풀어, 피포획이 1 -> 5회로 늘었다. 80경기 승률도 8.8%로 가장 낮았다 | 미확인 |
| [early2] 결과가 크게 흔들림 | 시드 9, A팀, 수업 베이스라인 상대. 274틱 전원 감금 패배 35:48 (베이스라인은 290틱 전원 감금 승리 47:20, 피포획 0회) | 피포획이 0 -> 10회로 늘었다. 4-1처럼 선택이 바뀌어도 이동 칸이 같은 장면이 많아 조건 자체의 효과는 작다. 작은 차이가 이후 전개를 바꾼 것으로 보인다 | 미확인 |
| [early1-hidden] 일찍 복귀했다가 전원 감금 | 시드 15, B팀, 수업 베이스라인 상대. 첫 포획 67틱, 121틱에 전원 감금 패배 9:27 (베이스라인은 360틱 점수 승리 30:18) | 술래가 시야 밖 가까운 곳에 있을 때 점수 쪽으로 돌아가 잡혔다. 반대로 시드 20261116 수집형 상대(A팀)에서는 점수 차가 -47 -> -25로 좋아졌지만 116틱 전원 감금으로 더 빨리 끝났다. 같은 변경이 경기마다 반대로 작용한다 | 미확인 |

### 추가 개선 방향
- 같은 시드/상대/진영 경기끼리 짝지어 베이스라인과 비교하면, 점수 차이 변화는 early1 -1.05(±1.65), early2 -2.00(±1.69), early1-hidden +0.24(±1.12)다. 괄호는 표준오차다. 세 후보 모두 차이가 오차 범위 안이라, 개발 시드 80경기로는 베이스라인과 구분되지 않는다. runner-01 후보도 마찬가지였다.
- 작은 조건 변경으로는 효과가 오차에 묻힌다. 다음 후보는 행동을 더 크게 바꾸는 조건(도망자별 역할 나누기, 위험한 구출 포기)으로 실험한다.
- 효과를 가려내려면 경기 수를 늘려야 한다. 검증 시드와 겹치지 않는 추가 개발 시드(예: `--seeds=100-139`) 사용을 실험 담당(정승빈)과 협의한다.

## 7. 최종 적용 추천

| 항목 | 내용 |
|---|---|
| 추천 여부 | early1-hidden: 보류 / early1, early2: 비추천 |
| 근거 | early1-hidden은 평균 점수 차이가 베이스라인보다 0.24 높지만 오차(±1.12)보다 작고, 승률은 17.5% -> 16.3%로 조금 낮다. 다른 조건과 합칠 때 다시 시험할 후보로 남긴다. early1(승률 8.8%, 점수 차 -16.45)과 early2(11.3%, -17.40)는 포획이 늘고 점수 차가 나빠졌다 |

## 8. 팀별 공유 준비 (1분 이내)
1. 무엇을 바꿨는가? 술래가 멀어진 뒤에도 3틱 동안 계속 도망치던 것을 1~2틱 만에 멈추고 점수 수집으로 돌아가게 했다.
2. 같은 상황에서 기존판과 수정판의 행동이 어떻게 달라졌는가? 시드 20261116의 70틱 장면이다. 술래가 시야에서 사라졌을 때 기존판은 계속 오른쪽으로 피했고, early1-hidden은 바로 왼쪽 점수 쪽으로 돌아갔다.
3. 변경한 규칙은 어떤 상황에서 불리해지는가? 술래가 시야 밖 가까운 곳에 있으면 일찍 돌아간 도망자가 다시 잡힌다. 그래서 수집은 늘지 않고 피포획만 늘었다.
