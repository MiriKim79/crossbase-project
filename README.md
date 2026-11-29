# 교차 기지 CROSSBASE | C-Lab 팀 프로젝트

## 1. 프로젝트 개요

### 목적
CROSSBASE 게임에서 술래와 도망자의 **행동 선택 알고리즘**을 최적화해, 상대 팀을 최대한 높은 점수 차로 이기는 것이 목표입니다.

### 게임 진행 방식
- 2개 층으로 된 맵에서 A팀과 B팀이 대결합니다. 경기는 틱 단위로 진행되며 최대 360틱입니다.
- 두 역할 모두 1틱당 최대 한 칸 이동합니다. 도망자만 가벽을 통과할 수 있습니다.
- 양 팀 모두 가벽 안과 너머를 볼 수 없습니다. 아군 도망자가 관측한 정보도 팀 시야에 포함됩니다.

### 팀 구성 (게임 내 팀)
- 팀마다 술래 2명, 도망자 3명입니다.

### 점수 획득 방식과 승리 조건
| 항목 | 규칙 |
|---|---|
| 점수 수집 | +1 |
| 포획 | +5 |
| 구출 | 상대 팀 보유 점수에서 최대 3점을 이전 |
| 포획 방식 | 접촉 포획. 추가로, 술래가 도망자의 직전 칸으로 실제 이동했고 이동 후 같은 층 상하좌우 한 칸이며 시야가 막히지 않았다면 한 칸 추격 포획 가능 |

- 상대 도망자 3명이 모두 갇히면 즉시 승리합니다. 양쪽이 동시에 전원 감금되면 무승부입니다.
- 그 외에는 360틱 종료 시 점수가 높은 팀이 승리하고, 동점은 무승부입니다.

## 2. 실행 방법

### 실행 환경
- **JDK 17 이상** (JRE만으로는 불가). 별도 설치 패키지와 Node.js는 필요하지 않습니다.
- 브라우저: 시스템 기본 브라우저

### Windows
```bat
START-Windows.bat
```

### macOS / Linux
```sh
sh START-Mac-Linux.sh
```

두 스크립트는 `server/run.bat`, `server/run.sh`를 호출하며, `server/*.java`를 컴파일한 뒤 로컬 서버를 실행합니다.

| 옵션 | 설명 |
|---|---|
| `--port=64233` | 포트 변경 (기본 64232) |
| `--no-open` | 브라우저 자동 실행 안 함 |
| `test` | 서버 테스트 실행 (`server/run.bat test`, `sh server/run.sh test`) |

### 브라우저 접속
브라우저가 자동으로 열리지 않으면 **http://127.0.0.1:64232/** 로 접속합니다. 포트를 바꿨다면 해당 포트로 접속합니다. 서버 종료는 서버 창에서 Ctrl+C입니다.

### 경기 시작과 관전·조작
1. 경기 준비 화면에서 A·B팀의 판단 알고리즘을 고르고 **경기 시작**을 누릅니다.
2. 제공 예시는 **협동형, 압박형, 수집형, 구출형** 네 가지입니다. 기본 대진은 A팀 협동형, B팀 수집형입니다.
3. **실습 코드** 그룹의 **내 선택 기준(MyCommander)** 이 우리가 수정하는 알고리즘입니다.
4. 시드는 경기 준비 화면의 **고급 설정**에서 지정합니다 (기본값 20261116).

관전·조작:
- **전체 맵**: 1층만 / 2층만 / 전체보기, 필요하면 팀별 시야 색칠
- **전체 CCTV**: 카메라 칸을 클릭해 확대, 해당 화면을 우클릭해 복귀
- 관전자 전체 정보 모드에서 **화면 제어**로 확대·이동
- 직접 참가 시 WASD/방향키로 이동, E로 계단 이용

### 코드 수정 후 서버 재시작
코드는 서버 시작 시 컴파일됩니다. `server/MyCommander.java`를 수정한 뒤에는 실행 중인 서버를 Ctrl+C로 종료하고 위 실행 명령을 다시 실행합니다.

### 수업 베이스라인과 수정 알고리즘 비교
- `server/MyCommander.java`의 초기 내용은 수업 베이스라인(`BaselineCommander`)의 기본 선택 조건과 같습니다. 수정 전 파일은 비교를 위해 별도로 보관해 둡니다.
- 화면에서는 **내 선택 기준(MyCommander)** 을 한 팀에, 비교할 제공 예시를 다른 팀에 지정합니다.
- 수업 베이스라인(`baseline`)은 화면 목록에는 표시되지 않지만 서버 API(`/api/reset`)의 봇 ID로는 사용할 수 있습니다. 예: `POST /api/reset?seed=20261116&botA=student&botB=baseline`. (`student`는 MyCommander의 봇 ID입니다.) 이 방식의 화면 표시는 아직 확인하지 않았습니다.
- 결과 비교 시에는 같은 시드로 A·B 진영을 바꿔 한 번 더 실행합니다.

> 이 저장소는 로컬 시연·실습용입니다. 제출과 평가 절차는 운영진 안내를 따르고, 신뢰하지 않는 Java 코드는 이 서버에서 실행하지 않습니다.

## 3. 프로젝트 구조

### 디렉터리 구조
```text
Crossbase-3D/
├── README.md
├── .gitignore
├── .gitattributes           # 줄바꿈 규칙 (*.sh는 LF)
├── START-Windows.bat        # Windows 실행 (server/run.bat 호출)
├── START-Mac-Linux.sh       # macOS/Linux 실행 (server/run.sh 호출)
├── docs/                    # 협업 문서와 작성 양식
│   ├── roles.md
│   ├── strategy-template.md
│   ├── experiment-template.md
│   └── automation.md        # 자동 실험 도구 사용법
├── models/                  # 3D 모델 (A/B팀 술래·도망자 .glb)
├── qa/                      # 테스트 코드 (Bench.java, 웹 화면 *.test.mjs)
├── results/                 # 팀원 결과물
│   ├── seeker/
│   ├── runner/
│   ├── evaluation/
│   └── integration/         # 통합 실험 및 최종 전략 선정 결과 (CSV, 후보 코드)
├── screenshots/             # 기존판·수정판 행동 비교 장면
├── scripts/                 # 자동 실험 도구 (Experiment.java, experiment.bat/.sh)
├── server/                  # Java 로컬 서버, 게임 규칙, 전략 구현
└── web/                     # 브라우저 화면 (three.js 기반)
```

`results/`와 `screenshots/` 아래 디렉터리는 `.gitkeep`으로 빈 상태에서도 저장소에 유지됩니다. 컴파일 결과물(`server/out/`)은 `.gitignore`로 제외됩니다.

### 주요 파일
| 경로 | 기능 |
|---|---|
| `server/MyCommander.java` | **수정 대상.** 술래·도망자 행동 선택 조건 |
| `server/BaselineCommander.java` | 수업 베이스라인. 행동 6종의 구현과 사실값 계산 (수정 금지) |
| `server/Commander.java` | 전략 인터페이스, `Pos`·`Unit`·`View` 데이터 정의 |
| `server/Main.java` | 게임 규칙 (맵 크기, 최대 360틱, 시야 판정 등) |
| `server/BotProfiles.java` | 화면에 표시되는 전략 목록과 봇 ID |
| `server/CombinedVariant.java`, `PressureVariant.java`, `RushRunner.java`, `RescueFirst.java` | 제공 예시 전략 (협동형, 압박형, 수집형, 구출형) |
| `server/LocalServer.java` | 로컬 HTTP 서버와 API (`/api/reset`, `/api/step` 등) |
| `server/MapData.java`, `server/map.json` | 맵 데이터 |
| `server/SERVER.md` | 서버 API 문서 |
| `web/index.html`, `web/game.mjs` | 브라우저 화면과 클라이언트 로직 |
| [docs/roles.md](docs/roles.md) | 상세 역할 분담 |
| [docs/strategy-template.md](docs/strategy-template.md) | 전략 분석 및 실험 결과 양식 |
| [docs/experiment-template.md](docs/experiment-template.md) | 성능 분석 양식 |
| [docs/automation.md](docs/automation.md) | 자동 실험 도구 사용법 |
| `scripts/Experiment.java` | 자동 실험 실행기 (경기 반복, CSV 저장, 집계) |

그 외 `server/` 아래의 `*Tests.java`는 서버 테스트이고, `qa/`의 파일은 서버·화면 검증용입니다.

## 4. 개발 범위

### 수정 대상
`server/MyCommander.java`의 두 메서드만 수정합니다.

- `chooseSeeker(Unit, SeekerFacts)`: 술래 한 명이 **이번 틱에 어떤 행동을 할지** 선택
- `chooseRunner(Unit, RunnerFacts)`: 도망자 한 명이 **이번 틱에 어떤 행동을 할지** 선택

수업 베이스라인 조건(초기 코드)은 다음과 같습니다.
```java
// 술래
if (!facts.targetVisible()) return SeekerAction.SEARCH;
return facts.interceptAvailable() ? SeekerAction.INTERCEPT : SeekerAction.PURSUE;
// 도망자
if (facts.evading()) return RunnerAction.EVADE;
return facts.rescueAssigned() ? RunnerAction.RESCUE : RunnerAction.COLLECT;
```

### 술래 행동
| 행동 | 설명 |
|---|---|
| `PURSUE` | 보이는 도망자의 위치로 직접 추격. 대상이 없으면 탐색 |
| `INTERCEPT` | 지원·길목 선점. 도망자 이동 방향 앞쪽의 갈림길·계단 지점을 선점. 선점 지점이 없으면 대상 위치로 이동 |
| `SEARCH` | 최근에 본 도망자의 마지막 위치를 탐색. 기록이 없으면 순찰 |

### 도망자 행동
| 행동 | 설명 |
|---|---|
| `COLLECT` | 보이는 점수 중 가까운 곳으로 이동해 수집. 보이는 점수가 없으면 순찰 |
| `RESCUE` | 갇힌 아군 위치로 이동해 구출. 이번 틱에 구출 담당으로 지정되지 않았으면 `COLLECT`처럼 동작 |
| `EVADE` | 보이는 술래로부터 멀어지는 방향으로 이동 |

### 사용할 수 있는 사실값
**술래 (`SeekerFacts`)**

| 값 | 의미 |
|---|---|
| `targetVisible()` | 추격할 수 있는 상대 도망자가 시야에 있는지 |
| `interceptAvailable()` | 이 술래가 선점할 지점이 계산되었는지 |
| `lastSeenAge()` | 마지막으로 상대 도망자를 본 뒤 지난 틱 수. 기억이 없으면 -1 (기억은 8틱까지 유지) |
| `supportRequested()` | 팀 내 추격 지원 요청이 활성화되어 있는지 |
| `leadPursuer()` | 이 술래가 주 추격자인지 |

**도망자 (`RunnerFacts`)**

| 값 | 의미 |
|---|---|
| `nearestVisibleSeeker()` | 보이는 가장 가까운 상대 술래까지의 이동 거리. 없거나 도달 불가면 -1 |
| `safeTicks()` | 술래와 멀리 떨어진 상태가 이어진 틱 수 (최대 3) |
| `evading()` | 회피 상태인지. 술래 거리 4 이하에서 진입하고, 거리 6 초과 상태가 3틱 이어지면 해제 |
| `rescueAssigned()` | 이 도망자가 이번 틱 구출 담당으로 지정되었는지 |

### 수정하지 않는 범위
이동, 시야, 포획, 점수 규칙과 6개 행동(`PURSUE`, `INTERCEPT`, `SEARCH`, `COLLECT`, `RESCUE`, `EVADE`)의 구현 자체는 수정하지 않습니다. 수정하는 것은 **언제 어떤 행동을 선택할지**의 조건뿐입니다.

## 5. 팀원 역할 분담

| 역할 | 담당 업무 |
|---|---|
| **개발 및 통합 담당 (김미리)** | GitHub 저장소 관리 / Claude Code를 활용한 전략 구현 / 술래·도망자 알고리즘 통합 / 실험 결과 기반 최적화 / 최종 코드 및 보고서 작성 |
| **술래 전략 담당 (유호승)** | 기존 알고리즘 분석 / 상황별 행동 선택 조건 설계 / 상대 도망자 포획 최대화 전략 탐색 / 후보 전략 실험 및 분석 |
| **도망자 전략 담당 (이은샘)** | 기존 알고리즘 분석 / 상황별 행동 선택 조건 설계 / 점수 수집 최대화 및 포획 최소화 전략 탐색 / 후보 전략 실험 및 분석 |
| **실험 및 성능 분석 담당 (정승빈)** | 기존 제공 전략 비교 / 공통 실험 시드 및 평가 기준 설정 / 수정 알고리즘의 성능 및 정상 작동 여부 검증 / 승리·패배 원인 및 개선 방향 분석 |

상세 분담은 [docs/roles.md](docs/roles.md)를 참고합니다.

## 6. GitHub 협업 방식

| 브랜치 | 용도 |
|---|---|
| `main` | 최종 코드 및 자료 |
| `integration` | 개발 및 통합 |
| `strategy/seeker` | 술래 전략 |
| `strategy/runner` | 도망자 전략 |
| `evaluation` | 실험 및 성능 분석 |

- 각 담당자는 자신의 브랜치에서 작업하고 Pull Request를 생성합니다.
- `main` 브랜치의 최종 병합은 통합 담당자가 진행합니다.

## 7. 결과물 작성 및 공유 방법

팀원은 아래 공통 양식에 맞추어 결과물을 작성하고 GitHub에 공유합니다. 양식 파일을 복제해 해당 결과물 디렉터리에 저장하고, 후보 전략이 여러 개면 전략별로 복제합니다.

| 경로 | 내용 |
|---|---|
| [docs/roles.md](docs/roles.md) | 상세 역할 분담 |
| [docs/strategy-template.md](docs/strategy-template.md) | 전략 분석 및 실험 결과 작성 양식 |
| [docs/experiment-template.md](docs/experiment-template.md) | 성능 분석 작성 양식 |
| [results/seeker/](results/seeker/) | 술래 전략 결과물 |
| [results/runner/](results/runner/) | 도망자 전략 결과물 |
| [results/evaluation/](results/evaluation/) | 실험 및 성능 분석 결과물 |
| [results/integration/README.md](results/integration/README.md) | 통합 실험 및 최종 전략 선정 결과 (결론: 초기 MyCommander 유지). CSV는 [dev80/](results/integration/dev80/), [validation400/](results/integration/validation400/), 후보 코드는 [candidates/](results/integration/candidates/) |
| [screenshots/](screenshots/) | 행동 비교 장면 |

전략별로 다음 항목을 기록합니다.
- 변경 전후 조건과 변경 이유
- 실험 조건과 실험 결과
- 행동 비교 장면
- 불리한 상황과 실패 사례
- 최종 추천 여부

## 8. 자동 실험

브라우저 없이 여러 시드와 상대 전략에서 MyCommander를 자동으로 비교하고 결과를 CSV로 저장합니다. 상세 옵션과 CSV 항목은 [docs/automation.md](docs/automation.md)를 참고합니다. 요구 환경은 게임 실행과 같은 JDK 17 이상입니다.

```bat
:: Windows
scripts\experiment.bat --selftest
scripts\experiment.bat --me=student --opp=baseline --seeds=dev --label=first
```
```sh
# macOS/Linux
sh scripts/experiment.sh --selftest
sh scripts/experiment.sh --me=student --opp=baseline --seeds=dev --label=first
```

- 결과는 `results/evaluation/runs/`에 경기별 CSV와 종합 CSV로 저장됩니다.
- 시드는 개발용(`--seeds=dev`)과 최종 검증용(`--seeds=final`)이 구분되어 있습니다. 최종 시드는 실험 담당자와 협의해 확정합니다.
- 경기 1판에 수 초가 걸리므로 처음에는 `--opp`, `--seeds`를 줄여 실행합니다.

## 9. 공통 실험 및 검증 방법

1. 초기 실험에서는 한 역할의 행동 선택 조건을 **하나씩** 변경합니다.
2. 코드를 수정한 뒤 로컬 서버를 재시작합니다.
3. 동일한 상대와 동일한 시드에서 수업 베이스라인과 내 선택 기준(MyCommander)을 비교합니다.
4. 변경 조건을 만족하는 장면에서 선택 행동과 실제 이동 칸을 비교합니다.
5. 변경 조건을 만족하지 않는 장면에서 기존 행동이 유지되는지 확인합니다.
6. 동일 시드에서 A·B 진영을 교체해 비교합니다.
7. 다양한 시드와 상대 전략을 대상으로 반복 실험합니다.
8. 승률, 평균 획득 점수, 평균 상대 점수, 평균 점수 차이를 기록합니다.
9. 성공 사례뿐 아니라 실패 사례와 원인도 기록합니다.

## 10. 팀별 공유

행동이 달라진 대표 장면 하나를 선정해 다음 내용을 1분 이내로 설명할 수 있도록 준비합니다.

1. 무엇을 바꿨는가?
2. 같은 상황에서 기존판과 수정판의 행동이 어떻게 달라졌는가?
3. 변경한 규칙은 어떤 상황에서 불리해지는가?
