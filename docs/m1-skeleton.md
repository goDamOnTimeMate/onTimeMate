# M0–M1 공통 스켈레톤 기록

> 하단 탭 앱을 붙이기 전, 팀 공통 스켈레톤 단계에서 쓰던 README를 그대로 옮겨 둔 문서입니다. 지금 앱 구조는 루트 README를 보세요. Debug 빌드의 모의 데이터 화면은 이제 **마이 → 개발용 모의 화면**(DemoActivity)에서 열립니다.

처음 참여하는 팀원은 [노트북 실행 및 A·B·C·D 역할별 체크리스트](team-start.md)에서 시작한다. 같은 커밋으로 홈을 띄우고 자기 역할의 화면과 테스트를 확인하는 순서다.

네 사람이 하나의 일정과 회차를 사용하는 Android 개발 기반이다. 원본 [TM 0.12.1](https://github.com/g2man2/test1/tree/fdb31d6308889ccd00a1d03bc7e2a9db4707b8c3)에서 도메인 규칙, SQLite v5, JSON 형식, 저장 어댑터, 테마와 관련 회귀 테스트를 가져왔다. 역할별 Fake, 실행 셸, 조립부, 역할별 검사와 CI는 이 저장소의 작업이다.

## 실행

JDK 17, Android SDK 36과 Gradle Wrapper를 사용한다. Android Studio에서 루트를 열고 Debug로 실행한다. Windows에서는 아래 명령을 쓴다. macOS·Linux에서는 `.\gradlew.bat`를 `./gradlew`로 바꾼다. 첫 빌드는 Gradle 의존성을 내려받아야 한다.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

Debug 앱 ID는 `com.godam.tm.dev`다. 기본 홈은 프로세스가 끝나면 초기화되는 모의 일정으로 시작한다. **캘린더 → 기기에 저장한 일정 열기**에서 별도 SQLite DB에 저장하고 앱 재시작 뒤 다시 확인할 수 있다.

Verification, Acceptance, Release는 기기의 오늘 날짜로 실제 캘린더를 연다. 일정의 이름·날짜·시작과 종료 시각·반복 요일·장소를 편집할 수 있다. 반복 일정 수정·삭제는 같은 ID의 시리즈 전체에 적용된다. 저장은 `DepartureAlarms`를 경유하며, OS 알림 전달은 C 담당 어댑터 연결 전까지 비활성이다. 기존 TM과 함께 시험하려면 `.\gradlew.bat :app:installVerification`으로 `com.godam.tm.verification`을 설치한다.

## 각자 시작할 지점

아래 명령은 다른 역할의 기능 PR, Android 기기, 계정 없이 하나씩 실행할 수 있다. 앱 테스트의 날짜는 2026-11-27 08:00 서울 기준이다. 일정 `s1`의 시작은 09:30, 이동 30분, 준비 20분이므로 권장 출발은 **08:40**이다. 노트·충전기 중 노트만 체크돼 준비도는 50%다.

| 역할 | 단독 실행 명령 | 파일과 교체할 경계 |
|---|---|---|
| A 일정·통합 | `.\gradlew.bat :app:testDebugUnitTest --tests com.godam.tm.RoleATest` | ScheduleCalendar·ScheduleFields·LocalScheduleModel. 실제 SQLite 통합은 LocalScheduleIntegrationTest에서 검사 |
| B 출발·캐시 | `.\gradlew.bat :app:testDebugUnitTest --tests com.godam.tm.RoleBTest` | DeparturePane, FakeTravel, MemoryCache. TravelTimeSource/PlaceSearch만 교체해서 계산·복구 검사 |
| C 알림·설정 | `.\gradlew.bat :app:testDebugUnitTest --tests com.godam.tm.RoleCTest` | SettingsPane, RecordingAlarms. AlarmDelivery 교체. 일정 쓰기는 DepartureAlarms를 경유 |
| D 홈·준비물·할 일·건의 | `.\gradlew.bat :app:testDebugUnitTest --tests com.godam.tm.RoleDTest` | HomePane, MemoryChecklists. PreparationStore/TaskStore/SuggestionDraftStore 교체 |

역할별 화면과 시나리오는 `app/src/debug/java/com/godam/tm/`, 플랫폼과 무관한 계약·도메인 및 실제 저장 어댑터는 `app/src/main/java/com/godam/tm/`에 있다. AppContainer 생성자에서 저장소·조회·시계·알림 전달을 따로 선택한다. DemoGraph는 개발용 조립 예다. 홈/상세/체크 목록은 같은 일정과 회차를 읽는다. M2에서 제출용 화면을 연결할 때는 디버그 조작과 고정 데이터를 release에 포함하지 않는다.

## 손으로 확인할 흐름

B가 사용할 [HTTP 요청·응답 예제](../contracts/relay-v1.json)는 장소 검색, 경로 조회, 오류 코드를 담는다. 기기 계측은 Fake 결과와 예제의 좌표·단위·수단을 대조한다. 실제 중계 접속은 M2에 연결한다.

1. 홈에서 충전기를 체크하고 상세로 들어간다. 두 화면 모두 100%를 표시한다.
2. 하단 등록 → 전체 편집 → 자주 쓰는 항목 → 확인 → 출발 시각 계산 → 이동시간 조회 → 30분 적용. 홈으로 이동을 시도하고 취소하면 폼이 남는다. 저장하면 달력에 일정이 추가된다.
3. 이동·출발 설정에서 온라인으로 조회한 뒤 오프라인 전환하고 다시 조회한다. 같은 경로는 최근값을 제안한다. 캐시가 없으면 직접 분을 입력한다.
4. 마이에서 모의 권한을 바꾸고 다시 허용한다. 모의 알림을 열면 해당 일정 상세가 나타난다. 직접 기기 알림을 받는 검사는 M2 이후다.
5. 마이 → 건의 임시저장에서 내용을 저장하고 화면을 왕복한다. 이 단계에는 전송 기능이 없다.

실패 경로는 Debug 앱을 설치한 후 다음처럼 기동한다. `-S`는 지정한 개발용 패키지 프로세스만 다시 시작한다.

```powershell
adb shell am start -S -n com.godam.tm.dev/com.godam.tm.DemoActivity --es scenario SAVE_ERROR
```

`EMPTY`는 빈 홈/달력, `SLOW`는 3.5초 지연 경로, `OFFLINE`은 연결 끊김, `QUOTA`는 경로 한도 오류, `SAVE_ERROR`는 첫 일정 저장 실패, `ALARM_ERROR`는 첫 예약 실패, `PREPARATION_ERROR`는 준비물 부분 실패를 재현한다. 기본값은 `NORMAL`이다. 이 시나리오는 Debug 기본 홈에 적용된다.

추가 재현 조건은 다음과 같다.

| 시나리오 | 확인할 동작 |
|---|---|
| `UNPLANNED` | s2의 계획·준비물 0건, 다음 일정과 직접 계산 진입 |
| `READ_ERROR` / `SLOW_STORE` | 첫 읽기 실패 후 재시도 / 첫 로딩과 저장 중 중복 실행·이동 방지 |
| `RECENT_CACHE` / `EXPIRED_CACHE` | 오프라인에서 같은 경로의 600초 값만 제안. 601초 값은 직접 입력으로 진행 |
| `NO_RESULT` / `LOCATION_DENIED` | 경로 없음 / 위치 거절 안내 후 직접 입력 |

공통 빌드·단위 테스트·Lint는 `pwsh -File scripts/android.ps1`로 실행한다. 기기를 연결하면 `pwsh -File scripts/android.ps1 :app:connectedDebugAndroidTest`로 계측한다.

## 팀 병합과 보류 사항

공통 브랜치 검토 후 같은 병합 커밋에서 A~D 브랜치를 만든다. PR은 빌드·단위 테스트·Lint와 다른 담당자의 리뷰를 거친다. DB나 탐색을 바꾸면 같은 커밋에서 계측 검사를 실행한다. 공통 계약 변경은 소비자 리뷰와 회귀검사를 함께 제출한다. `Lecture/`, `Team/`은 로컬 자료로 유지하고 추적에서 제외한다.

Android 단독 제출 인정 여부와 자동 경로 재조회 시연 인정 여부는 보류한다. M1의 Fake 결과는 실제 API·OS 알림·자동 전송 시연의 증거에 포함하지 않는다.

## 로컬 검증 기록 · 2026-11-27

구현 커밋 `f3882df`에서 Windows·Android Studio JBR 21.0.10(JVM 대상 17)으로 JVM 테스트 44건을 통과했다. Galaxy A25(SM-A256N, API 36)에서 계측 16건을 통과했다. 계측에는 SQLite v1~v4 각각의 v5 업그레이드, 8개 테이블, 실제 앱과의 패키지 분리, 권한 선언, 공통 HTTP 예제 일치, 체크 상태 공유와 편집 폼 복원이 포함된다.

Debug·Release·Verification·Acceptance 빌드가 성공했다. 네 APK의 DEX를 검사해 DemoGraph가 Debug에만 포함됨을 확인했다. Lint는 오류 0건·경고 9건이다. 화면 재생성은 계측했고 프로세스가 끝나면 인메모리 fixture는 다시 시작한다. 실제 팀원 네 명의 노트북 결과, 타인 PR 리뷰와 호스팅 CI 실행은 로컬 검증 기록에서 별도로 관리한다.

### 푸시 전 M1 인수 기준 대조

보완 구현은 `ba10aa2`다. Windows/JBR 21.0.10·SDK 36에서 JVM 46건, Galaxy A25(API 36)에서 계측 26건이 통과했다. 네 빌드 변형 성공, Lint 오류 0건·경고 9건이며 APK의 DemoGraph는 Debug에만 있었다.

| 기획서 §8 병합 조건 | 로컬 결과와 남은 증거 |
|---|---|
| 1. 네 명의 환경에서 키 없이 빌드·홈 실행 | .dev 홈 및 권한 격리는 A25에서 확인. 팀원별 OS/JDK/SDK·홈 실행 결과는 각자 기록해야 한다. |
| 2. 역할별 독립 검사 | 같은 PC의 새 로컬 체크아웃 4개에서 각각 Debug 빌드와 A·B·C·D 단독 검사 1건씩 통과. A 일정 CRUD, B 08:40·600/601초·복구, C 예약 교체·취소, D 회차별 준비도·초안을 확인했다. 홈·상세 상태 공유는 계측에서도 확인했다. |
| 3. DB v5와 Fake 계약 | 신규 8개 테이블, v1~v4 업그레이드, Fake·SQLite 양쪽에 같은 회차·FK·늦은 응답 시나리오를 실행했다. 삭제한 행이 되살아나지 않았다. |
| 4. 탐색·상태·복원 | S-03/04/09 적용·취소·폐기·유지, S-05 필터 복귀, S-10/11 모의 이동·권한·완료·재알림, 오프라인 수동 08:30 → 복구 후 08:40을 확인했다. A25에서 S-03 작성 중 홈으로 나가 `am kill`로 .dev 프로세스를 종료한 뒤 런처로 복귀했다. PID가 바뀐 새 프로세스에서 폼과 미저장 입력이 복원됐다. Fake 저장 행은 재시작 시 초기화된다. |
| 5. CI·리뷰·인계 | 로컬 빌드·검사와 소스셋 분리를 확인했다. [PR 양식](../.github/pull_request_template.md)에 SHA·팀원별 실행·파일 소유권·리뷰 기록란을 마련했다. GitHub Actions와 타인 리뷰는 푸시·PR 이후에 확인한다. |

M0의 팀 원격 주소, 실명 배정, 쓰기·리뷰 접근 권한도 팀 리드가 확인해야 한다. 실 TMAP 조회와 OS 알림 수신은 M2 이후 검증 대상이다.

