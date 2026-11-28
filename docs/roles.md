# 역할 분담

README.md의 역할 분담을 바탕으로 담당 업무, 최종 결과물, 저장 경로를 정리한 문서입니다. 담당자 이름은 확정되면 아래 표의 빈칸에 기록합니다.

## 공통 원칙

- 수정 대상 코드는 `server/MyCommander.java`의 `chooseSeeker()`와 `chooseRunner()`입니다.
- 술래·도망자 전략 담당자는 **직접 구현한 코드** 또는 **구체적인 행동 선택 조건**을 결과물로 공유합니다.
- 최종 구현과 통합은 개발 및 통합 담당자가 진행합니다. 전략 담당자가 `MyCommander.java`를 직접 병합하지 않습니다.
- 각 담당자는 자신의 브랜치에서 작업하고 Pull Request를 생성합니다. `main` 병합은 통합 담당자가 합니다.
- 결과물은 `docs/strategy-template.md`, `docs/experiment-template.md` 양식을 복제해 작성합니다.

## 담당 요약

| 역할 | 담당자 | 작업 브랜치 | 결과물 저장 경로 |
|---|---|---|---|
| 개발 및 통합 담당 | 김미리 | `integration` | `server/MyCommander.java`, `results/` 전체 취합 |
| 술래 전략 담당 | 유호승 | `strategy/seeker` | `results/seeker/` |
| 도망자 전략 담당 | 이은샘 | `strategy/runner` | `results/runner/` |
| 실험 및 성능 분석 담당 | 정승빈 | `evaluation` | `results/evaluation/`, 최종 보고서 |

행동 비교 장면 스크린샷은 모든 담당자가 `screenshots/`에 저장합니다.


## 개발 및 통합 담당 (김미리)

### 업무
- GitHub 저장소 관리 (브랜치, Pull Request 검토, `main` 병합)
- Claude Code를 활용한 전략 구현
- 술래·도망자 담당자가 제안한 조건을 `MyCommander.java`에 통합
- 실험 결과를 바탕으로 한 최적화
- 최종 코드 및 보고서 작성

### 최종 결과물
- 통합된 `server/MyCommander.java`
- 병합된 `main` 브랜치

### 저장 경로
- 코드: `server/MyCommander.java`
  

## 술래 전략 담당 (유호승)

### 업무
- `BaselineCommander`와 제공 예시 전략의 술래 선택 조건 분석
- `PURSUE`, `INTERCEPT`, `SEARCH` 중 상황별 선택 조건 설계
- 상대 도망자 포획을 최대화하는 전략 탐색
- 후보 전략 실험 및 분석

### 최종 결과물
- 후보 전략별 `docs/strategy-template.md` 양식 문서
- 구현한 `chooseSeeker()` 코드 또는 구체적인 선택 조건
- 행동 비교 스크린샷

### 저장 경로
- 문서·코드 조각: `results/seeker/`
- 스크린샷: `screenshots/`


## 도망자 전략 담당 (이은샘)

### 업무
- `BaselineCommander`와 제공 예시 전략의 도망자 선택 조건 분석
- `COLLECT`, `RESCUE`, `EVADE` 중 상황별 선택 조건 설계
- 점수 수집 최대화와 포획 최소화 전략 탐색
- 후보 전략 실험 및 분석

### 최종 결과물
- 후보 전략별 `docs/strategy-template.md` 양식 문서
- 구현한 `chooseRunner()` 코드 또는 구체적인 선택 조건
- 행동 비교 스크린샷

### 저장 경로
- 문서·코드 조각: `results/runner/`
- 스크린샷: `screenshots/`


## 실험 및 성능 분석 담당 (정승빈)

### 업무
- 기존 제공 전략 비교
- 공통 실험 시드 및 평가 기준 설정 (개발용 시드와 최종 검증용 시드 구분)
- 수정 알고리즘의 성능 및 정상 작동 여부 검증
- 승리·패배 원인 및 개선 방향 분석

### 최종 결과물
- `docs/experiment-template.md` 양식 문서
- 경기별 결과표와 알고리즘별 종합 성능 비교표
- 개선 방향 및 최종 추천 알고리즘
- 최종 보고서

### 저장 경로
- `results/evaluation/`
- 스크린샷: `screenshots/`
- 보고서: 카톡에 공유


## 작업 흐름

1. 술래·도망자 담당자가 전략을 설계하고 `results/seeker/`, `results/runner/`에 문서를 PR로 공유합니다.
2. 통합 담당자가 조건을 `MyCommander.java`에 구현해 `integration`에 반영합니다.
3. 실험 담당자가 통합본을 공통 시드로 검증하고 `results/evaluation/`에 결과를 공유합니다.
4. 결과를 바탕으로 통합 담당자가 최적화하고 `main`에 최종 병합합니다.
