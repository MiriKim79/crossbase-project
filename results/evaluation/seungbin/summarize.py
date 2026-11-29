"""Rebuild the evaluation reports from committed match CSVs (standard library only)."""
import csv
import hashlib
import json
from collections import Counter
from pathlib import Path
from statistics import mean

BASE = Path(__file__).resolve().parent
ROOT = BASE.parents[2]
PLAN = json.loads((BASE / 'seed-plan.json').read_text(encoding='utf-8'))
SELECTION = json.loads((BASE / 'dev-selection.json').read_text(encoding='utf-8'))
NAMES = {'baseline': '수업 베이스라인', 'student': 'MyCommander', 'combined': '협동형',
         'pressure': '압박형', 'rush': '수집형', 'rescue': '구출형'}
PROVIDED = ['combined', 'pressure', 'rush', 'rescue']
UNIQUE = ['baseline'] + PROVIDED


def read(path):
    with path.open(encoding='utf-8-sig', newline='') as stream:
        return list(csv.DictReader(stream))


def write_csv(path, rows):
    with path.open('w', encoding='utf-8-sig', newline='') as stream:
        writer = csv.DictWriter(stream, fieldnames=list(rows[0]))
        writer.writeheader()
        writer.writerows(rows)


def table(headers, rows):
    return '\n'.join(['| ' + ' | '.join(headers) + ' |',
                      '| ' + ' | '.join(['---'] * len(headers)) + ' |'] +
                     ['| ' + ' | '.join(map(str, row)) + ' |' for row in rows])


def reverse(row):
    out = row.copy()
    out['me'], out['opponent'] = row['opponent'], row['me']
    out['me_side'] = 'B' if row['me_side'] == 'A' else 'A'
    for a, b in [('me_score', 'opp_score'), ('me_captures', 'me_captured'),
                 ('me_points', 'opp_points'), ('me_rescues', 'opp_rescues')]:
        out[a], out[b] = row[b], row[a]
    out['score_diff'] = str(-int(row['score_diff']))
    out['result'] = {'WIN': 'LOSS', 'LOSS': 'WIN', 'DRAW': 'DRAW'}[row['result']]
    # The runner records only its evaluated side's actions; opponent actions are unknown.
    for key in out:
        if key.startswith('act_'):
            out[key] = ''
    return out


def stats(rows):
    counts = Counter(r['result'] for r in rows)
    return {'games': len(rows), 'wins': counts['WIN'], 'losses': counts['LOSS'],
            'draws': counts['DRAW'], 'win_rate': counts['WIN'] / len(rows),
            'avg_me_score': mean(int(r['me_score']) for r in rows),
            'avg_opp_score': mean(int(r['opp_score']) for r in rows),
            'avg_score_diff': mean(int(r['score_diff']) for r in rows),
            'avg_captures': mean(int(r['me_captures']) for r in rows),
            'avg_captured': mean(int(r['me_captured']) for r in rows),
            'avg_points': mean(int(r['me_points']) for r in rows),
            'avg_rescues': mean(int(r['me_rescues']) for r in rows),
            **{f'{kind}_{result.lower()}': sum(r['result'] == result and
                 (r['end_reason'] == 'ALL_JAILED' if kind == 'jail' else r['end_reason'] == 'TICK_LIMIT_SCORE')
                 for r in rows) for kind in ['jail', 'score'] for result in ['WIN', 'LOSS']}}


def metric_row(name, s):
    return [NAMES[name], s['games'], s['wins'], s['losses'], s['draws'],
            f"{s['win_rate']:.2%}", f"{s['avg_me_score']:.2f}",
            f"{s['avg_opp_score']:.2f}", f"{s['avg_score_diff']:+.2f}"]


METRICS = ['알고리즘', '경기', '승', '패', '무', '승률', '평균 내 점수', '평균 상대 점수', '평균 점수 차']
DATA = {}
for split in ['dev', 'official']:
    raw = [row | {'source_file': path.name} for path in sorted((BASE / split).glob('*_matches.csv')) for row in read(path)]
    assert len(raw) == 240, (split, len(raw))
    assert all(r['audit_ok'] == 'true' and 0 < int(r['ticks']) <= 360 for r in raw)
    assert len({(r['seed'], r['me'], r['opponent'], r['me_side']) for r in raw}) == 240
    expected_seeds = PLAN['development_seeds' if split == 'dev' else 'validation_seeds']
    assert {int(r['seed']) for r in raw} == set(expected_seeds)
    views = raw + [reverse(r) for r in raw]
    panels = {name: [r for r in views if r['me'] == name and
              r['opponent'] in (PROVIDED if name in ['baseline', 'student'] else UNIQUE) and
              r['opponent'] != name] for name in NAMES}
    assert all(len(panel) == 64 for panel in panels.values())
    totals = {name: stats(panel) for name, panel in panels.items()}
    # Check aggregated outgoing records against the Java runner's own summary.
    for path in (BASE / split).glob('*_summary.csv'):
        for original in read(path):
            if original['opponent'] == 'ALL' and original['me_side'] == 'ALL':
                check = stats([r for r in raw if r['me'] == original['me']])
                for key in ['games', 'wins', 'losses', 'draws']:
                    assert check[key] == int(original[key]), (path, key)
                assert abs(check['avg_score_diff'] - float(original['avg_score_diff'])) <= 0.00051
    paired = {(r['seed'], r['opponent'], r['me_side']): r for r in panels['baseline']}
    assert all(r['trace_hash'] == paired[(r['seed'], r['opponent'], r['me_side'])]['trace_hash']
               and r['score_diff'] == paired[(r['seed'], r['opponent'], r['me_side'])]['score_diff']
               for r in panels['student'])
    rank = sorted(UNIQUE, key=lambda n: (totals[n]['win_rate'], totals[n]['avg_score_diff']), reverse=True)
    DATA[split] = raw, panels, totals, rank
    write_csv(BASE / split / 'all-matches.csv', raw)
    write_csv(BASE / split / 'algorithm-summary.csv', [{'algorithm': name, **totals[name]} for name in NAMES])
    write_csv(BASE / split / 'student-baseline-comparison.csv', [
        {'seed': r['seed'], 'opponent': r['opponent'], 'side': r['me_side'],
         'student_score_diff': r['score_diff'],
         'baseline_score_diff': paired[(r['seed'], r['opponent'], r['me_side'])]['score_diff'],
         'student_trace': r['trace_hash'],
         'baseline_trace': paired[(r['seed'], r['opponent'], r['me_side'])]['trace_hash'],
         'equal': True} for r in panels['student']])

    end_table = table(['알고리즘', '감금 승', '점수 승', '감금 패', '점수 패', '무'],
        [[NAMES[name], *[totals[name][key] for key in ['jail_win', 'score_win', 'jail_loss', 'score_loss', 'draws']]]
         for name in NAMES])
    opponent_table = table(['상대', '경기 수(각)', '베이스라인 승률', 'MyCommander 승률', 'MyCommander 평균 점수 차'],
        [[NAMES[opp], 16, f"{stats([r for r in panels['baseline'] if r['opponent'] == opp])['win_rate']:.2%}",
          f"{stats([r for r in panels['student'] if r['opponent'] == opp])['win_rate']:.2%}",
          f"{stats([r for r in panels['student'] if r['opponent'] == opp])['avg_score_diff']:+.2f}"] for opp in PROVIDED])
    student = panels['student']
    wins = sorted([r for r in student if r['result'] == 'WIN'], key=lambda r: int(r['score_diff']), reverse=True)[:2]
    losses = sorted([r for r in student if r['result'] == 'LOSS'], key=lambda r: int(r['score_diff']))[:2]
    cases = table(['결과', '시드·진영', '상대', '종료 틱', '점수', '포획/피포획', '수집(내/상대)', '종료 방식'],
        [[r['result'], f"{r['seed']}·{r['me_side']}", NAMES[r['opponent']], r['ticks'],
          f"{r['me_score']}:{r['opp_score']}", f"{r['me_captures']}/{r['me_captured']}",
          f"{r['me_points']}/{r['opp_points']}", r['end_reason']] for r in wins + losses])
    detail = table(['번호', '시드', '내 진영', '상대', '종료 방식', '종료 틱', '내 점수', '상대 점수', '점수 차', '결과'],
        [[i, r['seed'], r['me_side'], NAMES[r['opponent']], r['end_reason'], r['ticks'],
          r['me_score'], r['opp_score'], r['score_diff'], r['result']] for i, r in enumerate(student, 1)])
    phase = '전략 개발용' if split == 'dev' else '현재 코드의 최종 성능 검증용'
    report = f'''# 실험 및 성능 분석 — {phase}

## 1. 기본 정보
| 항목 | 내용 |
| --- | --- |
| 작성자 | 정승빈 |
| 작성일 | 2026-11-29 |
| 실험 목적 | 제공 전략 비교 및 현재 MyCommander의 베이스라인 대비 성능 검증 |
| 실험 단계 | {phase} |

## 2. 실험 대상
- 브랜치: `evaluation`; 기준 커밋: `{PLAN['commit']}`.
- 엔진: 원본 `Main.Game`; 실행기: 원본 `scripts/Experiment.java`.
- 비교 기준: `BaselineCommander`. `MyCommander.java`는 초기 선택 조건이며 전략 코드를 수정하지 않았다.
- JDK: OpenJDK 26.0.2.1, `--release 17`로 컴파일. Java 소스 지문은 `../seed-plan.json`에 고정했다.

## 3. 시드
| 구분 | 시드 목록 | 용도 |
| --- | --- | --- |
| 개발용 | {', '.join(map(str, PLAN['development_seeds']))} | 비교 기준과 추천 후보 결정 |
| 최종 검증용 | {', '.join(map(str, PLAN['validation_seeds']))} | 새로 선정한 시드로 현재 버전 검증 |

선정 시점: `{PLAN['selected_at_kst']}`. 두 집합은 겹치지 않는다. 공개된 기존 HOLD 시드 대신 이 실행에서 새로 뽑은 시드를 사용했다. 다른 팀원의 과거 실행 전체를 조사한 것은 아니므로 전 세계 미사용 시드라고 보장하지는 않는다. 코드 변경·최적화 없이 고정된 버전으로만 실행했다.

## 4. 상대 알고리즘 및 실험 조건
- 베이스라인, MyCommander, 협동형, 압박형, 수집형, 구출형 6종의 모든 서로 다른 쌍.
- 15쌍 × 8시드 × A/B 진영 교체 = **실제 240경기**. 같은 경기의 양 팀 관점을 별도 경기로 중복 계산하지 않았다.
- 1쌍당 16경기. 4스레드, 최대 360틱. 무승부는 승률 분자에서 제외한다.
- 순위는 중복 전략인 MyCommander를 제외한 5종의 리그로 계산한다. 각 전략 64경기다.
- MyCommander는 제공 4종 상대 64경기로 베이스라인과 직접 비교한다. 베이스라인 대 MyCommander 16경기는 동일성 진단용이며 순위에서 제외한다.

## 5. 세부 경기 결과표
아래는 MyCommander 대 제공 4종의 64경기다. 전체 240경기는 [all-matches.csv](all-matches.csv)에 있다. 원본 `*_matches.csv`와 `*_summary.csv`도 함께 보관한다.

{detail}

## 6. 알고리즘별 종합 성능 비교표
{table(METRICS, [metric_row(name, totals[name]) for name in rank] + [metric_row('student', totals['student'])])}

MyCommander 행은 별도 비교군이다. 제공 전략들은 베이스라인과 나머지 제공 전략 3종을, MyCommander와 베이스라인은 제공 4종을 상대한다.

### 승리 유형별 집계
{end_table}

### 상대별 승률
{opponent_table}

## 7. 정상 작동 검증
| 확인 항목 | 결과 | 근거 |
| --- | --- | --- |
| 변경 조건 충족 시 의도한 행동 | 해당 없음 | 현재 버전은 변경 전 선택 조건이다 |
| 변경 조건 미충족 시 기존 행동 유지 | 정상(현재 초기본) | 제공 4종 × 8시드 × 양 진영의 64개 대응 경기에서 baseline과 전체 trace_hash 동일 |
| A·B 진영 모두 종료 | 정상 | 모든 경기 1~360틱에서 종료 |
| 점수 검산 | 정상 | 모든 원본 경기 audit_ok=true; 포획·수집·구출 점수 합 검산 |
| 경기 중 멈춤 | 관측되지 않음 | 배치 완료 및 UI 시드7 17틱 표시 확인 |
| 반복 이동이 전혀 없음 | 미확인 | 종료 여부와 이벤트 집계만으로 모든 경로의 반복 이동 부재는 증명할 수 없음 |

공통 검증: 원본 실험기 selftest 7개 통과, 원본 서버 테스트 통과, 단일/4스레드 재현성 비교 통과. UI 근거는 최종 보고서의 스크린샷을 참조한다. 이 스크린샷은 변경 조건의 전후 효과를 입증하는 자료는 아니다.

## 8. 분석
### 관측 사례
{cases}

- 위 표의 조기 전원 감금 승리는 포획으로 경기를 끝낸 사례다. 360틱 점수 승리는 제한 시간까지 누적 점수를 확보한 사례다.
- 점수 차는 `5 × (포획−피포획) + (내 수집−상대 수집) + 순구출 이전점수`로 분해할 수 있다. 순구출 이전점수는 단순 구출 횟수에 3을 곱한 값이 아니다.
- MyCommander의 가장 낮은 평균 점수 차 상대: **{NAMES[min(PROVIDED, key=lambda opp: stats([r for r in student if r['opponent']==opp])['avg_score_diff'])]}**.
- 승패와 이벤트는 관측 사실이다. 경로 충돌·구출 후 재포획 등 개별 행동의 인과관계는 전체 리플레이를 추가로 확인해야 하므로 여기서 단정하지 않는다.
- 개선은 개발용 시드에서 먼저 비교한다. 술래는 중복 추격/차단 역할, 도망자는 점수 분담과 구출 위험 기준을 한 항목씩 바꾸는 실험을 제안한다. 현재 평가 담당 작업에서는 전략 코드를 바꾸지 않았다.

## 9. 최종 추천
- 개발 실험에서 정한 추천 후보: **{NAMES[SELECTION['selected_strategy']]}**.
- 해당 단계의 5종 리그 1위: **{NAMES[rank[0]]}**. 검증 결과를 보고 전략이나 시드를 바꾸지 않았다.
- MyCommander는 baseline과 성능·경기 추적이 동일하므로 **현재 버전에 성능 향상이 있다고 주장할 수 없다**.
- 이 결과는 현재 스냅샷에 대한 평가다. 향후 통합 담당자가 새 전략을 반영하면 새 코드 지문과 사용하지 않은 검증 시드로 별도 평가해야 한다.
- 8시드의 결정론적 결과이므로 다른 맵·더 큰 시드 집합으로 일반화할 수 없다. 64경기는 8시드의 반복 대진이며 독립 표본 64개라는 통계적 해석은 하지 않는다.
'''
    (BASE / split / '실험보고서.md').write_text(report, encoding='utf-8')

serial = read(next((BASE/'checks').glob('repro-serial*_matches.csv')))
parallel = read(next((BASE/'checks').glob('repro-parallel*_matches.csv')))
assert len(serial) == len(parallel) == 2
for a, b in zip(serial, parallel):
    assert all(a[key] == b[key] for key in a if key not in {'run_id', 'label'})
assert not set(PLAN['development_seeds']) & set(PLAN['validation_seeds'])
for relative, digest in PLAN['source_sha256_lf'].items():
    content = (ROOT/relative).read_bytes().replace(b'\r\n', b'\n')
    assert hashlib.sha256(content).hexdigest() == digest, relative

dev = DATA['dev'][2]
official = DATA['official'][2]
selected = SELECTION['selected_strategy']
assert selected == DATA['dev'][3][0]
rank_rows = [[NAMES[n], f"{dev[n]['win_rate']:.2%}", f"{dev[n]['avg_score_diff']:+.2f}",
              f"{official[n]['win_rate']:.2%}", f"{official[n]['avg_score_diff']:+.2f}"]
             for n in DATA['dev'][3]]
student = DATA['dev'][1]['student']
worst = min(student, key=lambda r: int(r['score_diff']))
best = max(student, key=lambda r: int(r['score_diff']))
report = f'''# CROSSBASE 실험 및 성능 분석 최종 보고서

작성자: **정승빈** · 역할: 실험 및 성능 분석 · 작성일: 2026-11-29

## 결론
현재 `MyCommander`는 수업 베이스라인과 같은 선택 조건을 사용한다. 개발·검증 각각 제공 4종 상대 64경기의 점수와 전체 경기 추적 해시가 모두 일치했다. 따라서 현재 버전에 대한 성능 개선은 확인되지 않았다.

개발 결과에서 승률, 평균 점수 차 순으로 선정한 제공 전략 후보는 **{NAMES[selected]}**이다. 개발용 승률 {dev[selected]['win_rate']:.2%}, 새 검증 시드 승률 {official[selected]['win_rate']:.2%}였다. 두 단계 모두 각 전략은 서로 다른 4전략을 상대하는 64경기로 비교했다. 제공 예시를 비교 후보로 추천하는 것이며, 이를 팀의 수정 알고리즘으로 새로 구현했다고 주장하지 않는다.

검증에서 가장 높은 승률은 **{NAMES[DATA['official'][3][0]]} {official[DATA['official'][3][0]]['win_rate']:.2%}**였다. 개발에서 정한 후보와 검증 순위가 달랐다. 따라서 수집형을 모든 상황의 최적 전략으로 확정하지 않고, 구출형과 함께 후속 비교 대상으로 추천한다. 이번 검증 결과를 본 뒤 후보를 바꾸어 사전 선정한 것처럼 보고하지 않는다.

## 수행 범위와 버전
- 기준: `evaluation` / `{PLAN['commit']}`. 저장소의 main과 게임·전략 소스가 같은 상태에서 평가했다.
- 평가 담당 범위의 결과물과 보고서만 추가했다. 게임 규칙과 MyCommander는 원본을 유지했다.
- 개발 240경기 + 검증 240경기 = **실제 480경기**. 공통 selftest·서버 테스트·재현성 확인 경기는 이 숫자에 포함하지 않는다.
- 원본 실험기와 서버의 같은 `Main.Game`을 사용했다. 사용자 정의 검증 시드는 CSV의 split에 `custom`으로 기록되며, 개발/검증 구분은 디렉터리와 seed-plan.json으로 고정했다.

## 시드와 평가 기준
| 구분 | 시드 |
| --- | --- |
| 개발 | {', '.join(map(str, PLAN['development_seeds']))} |
| 검증 | {', '.join(map(str, PLAN['validation_seeds']))} |

시드 선정 시점: `{PLAN['selected_at_kst']}`. 추천 후보 기록 시점: `{SELECTION['selected_at_kst']}`. 추천 후보는 검증 결과 CSV를 읽기 전에 개발 결과로 정했다. 검증 도중 전략이나 추천 규칙을 조정하지 않았다.

승률은 승/전체 경기, 무승부는 승으로 치지 않는다. 진영 효과를 줄이기 위해 같은 시드에서 A/B를 바꿨다. 전원 감금 승리와 360틱 점수 승리를 따로 집계했다. 베이스라인과 동일한 MyCommander를 제공 전략 순위 계산에 중복 포함하지 않았다.

## 전략 비교
{table(['알고리즘','개발 승률','개발 평균 점수 차','검증 승률','검증 평균 점수 차'], rank_rows)}

MyCommander는 제공 4종 상대 개발 승률 **{dev['student']['win_rate']:.2%}**, 평균 점수 차 **{dev['student']['avg_score_diff']:+.2f}**였다. 검증 승률은 **{official['student']['win_rate']:.2%}**, 평균 점수 차는 **{official['student']['avg_score_diff']:+.2f}**였다. 이 값들은 같은 상대·시드·진영의 베이스라인 결과와 완전히 같다.

상대별 결과, 전원 감금/점수 승패 집계와 세부 경기표:
- [개발 실험보고서](dev/실험보고서.md)
- [검증 실험보고서](official/실험보고서.md)
- [개발 전체 240경기 CSV](dev/all-matches.csv), [검증 전체 240경기 CSV](official/all-matches.csv)
- [검증 알고리즘 종합표](official/algorithm-summary.csv)
- [베이스라인 동일성 대조 64경기](official/student-baseline-comparison.csv)

## 승패 원인과 개선 방향
- 개발 승리 예: 시드 {best['seed']}, {best['me_side']}진영, {NAMES[best['opponent']]} 상대 {best['ticks']}틱, {best['me_score']}:{best['opp_score']}, 포획 {best['me_captures']}회/피포획 {best['me_captured']}회. 종료 방식 `{best['end_reason']}`.
- 개발 패배 예: 시드 {worst['seed']}, {worst['me_side']}진영, {NAMES[worst['opponent']]} 상대 {worst['ticks']}틱, {worst['me_score']}:{worst['opp_score']}. 포획 {worst['me_captures']}회에 비해 피포획이 {worst['me_captured']}회였고, 수집도 {worst['me_points']}:{worst['opp_points']}로 불리했다.
- 우선 실험은 개발용 시드에서 도망자 수집 분담, 위험한 구출 억제, 술래 추격/차단 역할 분담을 각각 분리해 비교하는 것이다. 이것은 후속 실험 제안이며 효과를 이미 확인했다는 뜻은 아니다.
- 팀의 수정 후보가 아직 이 스냅샷에 없으므로 통합 후 성능 향상 검증은 별도 작업이다. 현재 검증 시드는 이미 사용되었으므로 새 통합본의 미사용 최종 검증 시드로 재포장하지 않는다.

## 정상 작동과 화면 근거
- 원본 `Experiment --selftest`: 7개 검사 통과.
- 원본 `--check-initial`: 2시드 × 양 진영에서 baseline 추적 일치.
- 원본 서버 테스트: 종료 코드 0, 로그의 PASS 검사 모두 통과.
- 별도 시드7 양 진영 경기에서 단일스레드/4스레드 CSV 내용·trace_hash 일치.
- 480경기 모두 점수 검산 통과, 360틱 이내 종료, 실험 전후 Java 소스 SHA-256 동일.
- UI에서 MyCommander(A) 대 수집형(B), 시드7, 17틱, 점수4:4를 확인하고 일시정지 제어를 확인했다.

![MyCommander 대 수집형, 시드7, 17틱](../../../screenshots/seungbin-student-rush-seed7.png)

이 장면은 웹 실행과 관측 점수를 확인하는 근거다. 특정 수정 조건의 효과나 모든 경기의 반복 이동 부재를 입증하지는 않는다. 반복 이동의 전수 검사는 미확인이다.

## 재현과 자료 목록
- [버전·시드·소스 지문](seed-plan.json), [개발 추천 후보 고정 기록](dev-selection.json)
- [검증 기록](verification.json), [서버 테스트 로그](logs/server-tests.log)
- 원본 경기 CSV와 자체 집계 CSV를 모두 보관했다. 원본 CSV의 `code_version`, `seed`, `me_side`, `trace_hash`로 대조할 수 있다.
- 요약 재생성: 저장소 루트에서 `python results/evaluation/seungbin/summarize.py`.
- 원본 실험 재현 방법은 [README](README.md)를 따른다. 검증 결과는 이미 관측했으므로 재실행이 미사용 검증을 의미하지 않는다.

## 팀 공유용 1분 설명
“정승빈입니다. 제공 전략과 현재 MyCommander를 개발·검증 총 480경기로 평가했습니다. 진영을 교체하고 개발용과 새 검증 시드를 분리했습니다. 현재 MyCommander는 베이스라인과 결과뿐 아니라 전체 경기 추적도 같아 개선됐다고 볼 수 없습니다. 제공 전략 중 개발 단계에서 선정한 후보는 {NAMES[selected]}이며 검증 승률은 {official[selected]['win_rate']:.2%}입니다. 통합본이 나오면 동일한 평가 기준으로 다시 비교하겠습니다.”
'''
(BASE/'최종보고서.md').write_text(report, encoding='utf-8')
server_log = (BASE/'logs/server-tests.log').read_text(encoding='utf-8-sig')
assert 'FAIL' not in server_log
verification = {'author': '정승빈', 'tool_selftest': 'PASS: 7 checks',
                'initial_state': 'PASS: 2 seeds x A/B against rush',
                'server_tests_pass_lines': sum(line.startswith('PASS') for line in server_log.splitlines()),
                'server_tests_exit_code': 0, 'parallel_trace_comparison': 'PASS: 2 games',
                'raw_main_matches': 480, 'score_audits_passed': 480,
                'baseline_student_identical': {'dev': 64, 'official': 64},
                'java_source_fingerprints_unchanged': True,
                'all_match_ticks_between_1_and_360': True,
                'movement_loop_absence': 'Not exhaustively verified',
                'ui': {'seed': 7, 'side_A': 'student', 'side_B': 'rush', 'tick':17, 'score':[4,4]}}
(BASE/'verification.json').write_text(json.dumps(verification, ensure_ascii=False, indent=2), encoding='utf-8')
print(json.dumps({'development':dev, 'validation':official, 'selected':selected,
                  'verified':verification}, ensure_ascii=False, indent=2))
