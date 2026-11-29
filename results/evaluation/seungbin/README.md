# 정승빈 — 실험 및 성능 분석 결과

- 작성일: 2026-11-29
- 기준 브랜치: `evaluation`
- 평가한 커밋과 Java 소스 SHA-256: [seed-plan.json](seed-plan.json)
- 읽는 순서: [최종보고서](최종보고서.md) → [개발 실험보고서](dev/실험보고서.md) → [검증 실험보고서](official/실험보고서.md)

## 실험 설계

베이스라인, MyCommander, 협동형, 압박형, 수집형, 구출형 6종의 서로 다른 모든 조합을 실행했다. 조합은 15개이며, 조합마다 시드 8개 × 양 진영으로 16경기를 진행했다. 개발 240경기와 검증 240경기, 합계 **실제 경기 480판**이다. 같은 경기의 상대 관점을 집계할 때 별도의 경기로 세지 않는다.

제공 전략 순위에서는 초기 코드와 동일한 MyCommander를 중복 포함하지 않는다. 베이스라인과 제공 4종의 리그를 사용하므로 각 전략의 비교 표본은 64경기다. MyCommander 대 제공 4종의 별도 64경기를 같은 조건의 베이스라인 경기와 대조한다. 베이스라인 대 MyCommander 16경기는 순위에 넣지 않는다.

최종 검증 시드는 기존 공개 HOLD 묶음 대신 이번 평가에서 새로 선정해 코드 지문과 함께 실험 시작 전에 저장했다. 선정 시각은 seed-plan.json에 있다. 개발 결과의 추천 후보는 dev-selection.json에 고정했으며, 해당 시점에는 검증 배치의 결과 파일이 아직 생성되지 않았다. 검증 결과를 읽고 후보나 시드를 바꾸지 않았다.

## 폴더 구성

| 경로 | 내용 |
| --- | --- |
| `dev/` | 개발용 시드의 원본 경기·요약 CSV, 자체 집계표와 실험보고서 |
| `official/` | 신규 검증 시드의 원본 경기·요약 CSV, 자체 집계표와 실험보고서 |
| `checks/` | 단일스레드/4스레드의 별도 재현성 검증 CSV |
| `logs/` | 10개 본실험 실행 로그, 재현성 검사와 원본 서버 테스트 로그 |
| `verification.json` | 실제 확인한 검증 결과와 미확인 범위 |
| `summarize.py` | CSV 대조·검산과 Markdown 보고서 재생성 도구. Python 표준 라이브러리만 사용 |

기존 `Experiment`가 사용자 지정 시드를 `custom`으로 기록하므로 원본 CSV의 split 열은 두 단계 모두 custom이다. 단계의 구분은 상위 디렉터리, label, seed-plan.json의 시드 목록으로 판단한다. 원본 CSV를 사후 수정하지 않았다.

## 원본 실험 재현

JDK 17 이상을 설치하고 JAVA_HOME 또는 PATH로 사용할 수 있게 한다. 실행 때는 저장소 루트에서 작업한다. 평가에 사용한 JDK는 OpenJDK 26.0.2.1이며 `--release 17`로 컴파일했다.

도구 자체 검사와 초기 상태 검사:

```powershell
scripts\experiment.bat --selftest
scripts\experiment.bat --check-initial
server\run.bat test
```

개발 실험 전체를 재현하려면 아래 조합을 실행한다. 첫 명령이 Java 코드를 컴파일한다. 이후에도 공식 스크립트를 그대로 사용해도 된다. `재현 결과`는 원본 결과를 덮어쓰지 않도록 runs 하위에 저장한다.

```powershell
scripts\experiment.bat --me=baseline --opp=student,combined,pressure,rush,rescue --seeds=dev --side=both --threads=4 --label=dev-baseline --out=results/evaluation/runs/reproduction
scripts\experiment.bat --me=student --opp=combined,pressure,rush,rescue --seeds=dev --side=both --threads=4 --label=dev-student --out=results/evaluation/runs/reproduction
scripts\experiment.bat --me=combined --opp=pressure,rush,rescue --seeds=dev --side=both --threads=4 --label=dev-combined --out=results/evaluation/runs/reproduction
scripts\experiment.bat --me=pressure --opp=rush,rescue --seeds=dev --side=both --threads=4 --label=dev-pressure --out=results/evaluation/runs/reproduction
scripts\experiment.bat --me=rush --opp=rescue --seeds=dev --side=both --threads=4 --label=dev-rush --out=results/evaluation/runs/reproduction
```

검증 실험은 동일한 5개 명령의 `--seeds=dev`를 seed-plan.json의 validation_seeds를 쉼표로 연결한 값으로 바꾸고 label을 official로 바꿔 재현한다. 이미 결과를 본 시드이므로 재현을 새로운 미사용 검증으로 표현하면 안 된다.

보고서만 다시 만들기:

```powershell
python results/evaluation/seungbin/summarize.py
```

이 명령은 추가 경기를 실행하지 않는다. 커밋된 원본 경기 CSV를 읽어 경기 수·진영·시드·점수 검산 상태, Java 원본 요약과의 일치, baseline과 student의 대응 추적, 스레드 간 재현성, Java 소스 지문을 검증한다. 재생성할 때는 보고서와 자체 집계 CSV가 덮어써진다.

## 해석 범위

현재 MyCommander는 초기 선택 조건이다. 통합된 새 후보의 효과를 검증했다고 쓰지 않았다. 반복 이동 부재는 전수 확인하지 않았으며, 화면 스크린샷은 시드7의 웹 동작 확인 자료다. 게임 엔진·전략·팀원 코드·기존 실험기는 변경하지 않았다.

최종 보고서는 팀 공유용으로 준비했다. 카카오톡 전송이나 main 병합은 수행하지 않았다.
