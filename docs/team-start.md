# 팀원 첫 실행 체크리스트

> 공통 스켈레톤 브랜치용 체크리스트입니다. 현재 `main`에서는 모의 화면이 제거되었으므로 [루트 README](../README.md)의 실행 절차를 사용하세요.

**첫날의 완료 기준**은 내 노트북에서 팀 공통 커밋을 빌드하고, Debug 앱의 홈을 연 뒤, 내 역할의 화면과 단위 테스트를 모두 확인하는 것이다. 먼저 1~2절, 이어서 3절의 자기 역할 한 곳만 따라 한다. 결과는 4절 양식으로 남긴다.

## 1. 같은 코드 받기

- [ ] 리드에게 공통 브랜치의 **검증 대상 SHA**를 받는다. SHA는 Git이 커밋에 붙인 고유 식별자다. 대상은 팀 스켈레톤이며 원본 참고 레포에는 이 체크리스트와 역할별 테스트가 없다.
- [ ] 푸시 대기 중 직접 전달받는 경우, 리드는 저장소 루트에서 아래 첫 명령으로 Git 번들을 만든다. 팀원은 받은 번들 파일이 있는 폴더에서 나머지 명령을 실행한다. 번들에는 해당 브랜치의 커밋 이력이 들어간다. 로컬 자료 폴더인 `Team/`, `Lecture/`는 추적 대상에서 제외돼 있다.

  ```sh
  # 리드
  git bundle create ../onTimeMate-M1.bundle feat/common-skeleton

  # 팀원
  git clone -b feat/common-skeleton ./onTimeMate-M1.bundle onTimeMate
  cd onTimeMate
  git rev-parse HEAD
  ```

- [ ] 팀 원격에 공통 브랜치가 공유된 뒤에는 번들 대신 `git clone -b feat/common-skeleton <팀-저장소-URL> onTimeMate`로 받을 수 있다. 꺾쇠 부분을 리드가 준 실제 주소로 바꾸고 `cd onTimeMate`를 실행한다.
- [ ] `git rev-parse HEAD` 출력이 공지한 SHA와 같은지 확인한다. 모든 터미널 명령은 이제 `gradlew`와 `settings.gradle.kts`가 있는 저장소 루트에서 실행한다.

## 2. API 키 없이 빌드하고 홈 열기

- [ ] Android Studio에서 프로젝트 루트를 연다. **SDK Manager**에서 Android SDK Platform 36, Build-Tools 35.0.0, Platform-Tools를 설치한다. Gradle JDK는 17 또는 로컬 검증에 사용한 Android Studio JBR 21을 선택한다. 첫 Sync와 빌드에는 Gradle·라이브러리 다운로드를 위한 인터넷 연결이 필요하다.
- [ ] **Windows PowerShell**에서 아래 두 줄을 실행한다. **macOS·Linux**에서는 이 문서의 모든 `.\gradlew.bat`를 `./gradlew`로 바꾼다. 첫 명령에서 Gradle이 사용하는 JVM을, 두 번째에서 `BUILD SUCCESSFUL`을 확인한다. 터미널에서 Java를 찾지 못하면 `JAVA_HOME`을 설치한 JDK 경로로 지정하고 터미널을 다시 연다.

  ```powershell
  .\gradlew.bat --version
  .\gradlew.bat :app:assembleDebug
  ```

- [ ] **Device Manager**에서 API 36 에뮬레이터를 만들고 실행한다. USB 디버깅을 허용한 Android 8.0(API 26) 이상 실기기도 사용할 수 있다. **Build Variants → app → debug**를 선택하고 상단의 **app → 기기 선택 → Run ▶**을 누른다.
- [ ] 앱이 열리면 하단 탭 화면이 나온다. 역할별 확인은 **마이 → 개발용 모의 화면**에서 한다. 이 화면에서 **onTimeMate · 모의 데이터**, **모바일 강의**, **권장 출발 08:40**, **준비도 50%**를 확인한다. 기본 시계는 서울 2026-11-27 08:00으로 고정돼 있다. 09:30 강의에서 이동 30분과 준비 20분을 빼면 08:40이다. 키 입력·서버 기동·실제 위치나 알림 권한 설정은 필요 없다.

다음 확인을 처음 상태에서 반복하려면 Android Studio에서 실행을 중지하고 Debug 앱을 다시 실행한다. 터미널에 `adb`가 잡혀 있다면 아래 한 줄로도 초기화할 수 있다. 개발 앱(`com.godam.tm.dev`) 프로세스가 다시 시작되면서 연습용으로 저장한 행이 초기화된다.

```sh
adb shell am start -S -n com.godam.tm.dev/com.godam.tm.DemoActivity --es scenario NORMAL
```

## 3. 내 역할 확인하기

아래 화면 확인은 2절의 모의 데이터 화면(DemoActivity)에서 시작한다. 단위 테스트는 에뮬레이터를 꺼도 실행할 수 있다. 명령이 성공하면 `app/build/reports/tests/testDebugUnitTest/index.html`에서 방금 실행한 클래스와 실패 0건을 확인한다.

### A · 일정과 통합

- [ ] 하단 **등록**을 누르고 빠른 등록 시트의 **일정 이름**에 `A 연습`을 입력한다. **전체 편집**에서 이름과 날짜를 확인하고 **일정 저장**을 누른다. 캘린더에 **09:30  A 연습**이 한 줄 생긴다. 그 일정을 열어 **일정 수정**으로 이름을 바꿔 저장한다. 변경된 일정을 다시 열어 **일정 삭제 → 확인** 후 캘린더에서 사라지고 기존 **모바일 강의**가 남는지 본다.
- [ ] 다음 테스트로 추가·수정·삭제와 오래된 경로 응답 무시를 확인한다.

  ```powershell
  .\gradlew.bat :app:testDebugUnitTest --tests com.godam.tm.RoleATest
  ```

- [ ] 실제 저장을 확인하려면 Debug에서 **캘린더 → 기기에 저장한 일정 열기**를 선택한다. 일정을 등록한 뒤 앱을 종료하고 같은 화면을 다시 열어 일정이 남아 있는지 확인한다. Verification에서는 첫 화면부터 이 캘린더를 사용한다. [저장 처리](../app/src/main/java/com/godam/tm/ui/LocalScheduleModel.kt)는 [알림 서비스와 SQLite 조립부](../app/src/main/java/com/godam/tm/data/LocalScheduleServices.kt)를 거친다.

기능을 연결할 때 B의 계산·프리셋 버튼은 [ScheduleEditor](../app/src/main/java/com/godam/tm/ui/ScheduleFields.kt)의 `departureActions`에 배치한다. 적용한 값은 편집 중인 `ScheduleDraft`를 갱신하고, 일정 저장 버튼이 쓰기를 확정한다. C의 알림과 D의 준비물 본문은 [ScheduleDetail](../app/src/main/java/com/godam/tm/ui/ScheduleDetail.kt)이 전달하는 일정과 회차 날짜를 사용한다. A의 저장 경로는 `LocalScheduleServices.schedules`를 사용해야 일정과 알림 예약이 함께 갱신된다.

홈·캘린더·상세는 같은 저장 환경의 `scheduleRows`를 구독한다. 모의 앱에서는 `AppContainer.scheduleRows`, 실저장 화면에서는 `LocalScheduleServices.scheduleRows`를 사용한다. 최초 조회는 셸이 수행하고 각 화면은 같은 목록에서 일정 ID와 회차를 찾는다. `schedules.save/delete/refresh` 성공 시 변경이 전파되므로 화면마다 목록을 재조회할 필요가 없다.

알림에서 상세를 열 때 C는 앱 진입 Activity에 문자열 `scheduleId`와 ISO 날짜 `day`를 전달한다. A는 해당 회차를 현재 목록에서 확인해 상세를 열고, 같은 알림을 다시 받아도 뒤로 한 번에 돌아가게 한다. 실행 중에는 원래 화면과 입력을 복원하고, 처음 연 경우에는 홈으로 이동한다. 실저장 버전의 홈에는 캘린더 진입 버튼이 있다.

### B · 출발 계산과 캐시

- [ ] **이동·출발 설정 → 이동시간 조회**에서 **30분 적용**이 보이는지 확인한다. 같은 화면에서 **오프라인 전환 → 이동시간 조회**를 눌러 **최근값 적용**을 확인한다. **직접 입력 (분)**에 `40`을 넣고 **직접 입력 적용**을 누르면 홈이 **권장 출발 08:30**으로 바뀐다. **이동·출발 설정 → 연결 복구 → 홈**으로 돌아오면 **08:40**으로 복구된다.
- [ ] 다음 테스트로 출발 시각, 캐시 허용 경계(600초 허용·601초 만료), 연결 복구 후 갱신을 확인한다.

  ```powershell
  .\gradlew.bat :app:testDebugUnitTest --tests com.godam.tm.RoleBTest
  ```

- [ ] **첫 작업**은 [출발 화면](../app/src/debug/java/com/godam/tm/DeparturePane.kt)과 [모의 경로·캐시](../app/src/debug/java/com/godam/tm/demo/FakeTravel.kt)에서 한 번의 조회를 따라가는 것이다. 어댑터를 연결할 때 [중계 요청·응답 예제](../contracts/relay-v1.json)에 맞추고 A·C·D의 의존성은 Fake로 둔다.

### C · 알림과 권한

- [ ] **마이 → 권한 설정 → 확인**에서 **모의 알림 거절**을 확인한다. 같은 조작으로 다시 허용한 뒤 **모의 알림 열기 · 2026-11-27 → 5분 재알림**을 누른다. **재알림 예약 · 08:05**가 보이면 **출발 완료**를 누르고 **이 회차 출발 완료**를 확인한다.
- [ ] 다음 테스트로 일정 수정 시 예약 한 건만 교체되는지, 이전 알림 토큰이 무시되는지, 권한 거절 시 일정이 보존되고 삭제 시 예약이 취소되는지 확인한다.

  ```powershell
  .\gradlew.bat :app:testDebugUnitTest --tests com.godam.tm.RoleCTest
  ```

- [ ] **첫 작업**은 [설정·회차 알림 화면](../app/src/debug/java/com/godam/tm/SettingsPane.kt)과 [예약 기록 Fake](../app/src/debug/java/com/godam/tm/demo/RecordingAlarms.kt)에서 일정 ID·날짜가 같은 회차를 가리키는지 보는 것이다. OS 알림을 연결할 때는 `AlarmDelivery` 구현을 맡고 권한·리시버 선언은 A에게 전달한다.

### D · 홈, 준비물, 할 일과 건의

- [ ] 홈에서 **미확인 · 충전기**를 누른다. **준비도 100%**가 되면 **일정 상세**에서도 같은 값을 확인한다. **할 일 → 할 일 · 독서 → 완료만**에서 **완료 · 독서**가 보이는지 확인한다. **마이 → 건의 임시저장**에서 한 줄을 **초안 저장**하고 홈을 다녀온 뒤 같은 내용을 확인한다.
- [ ] 다음 테스트로 회차별 준비도 분리, 연결 일정이 사라진 할 일의 완료 상태 보존, 길이 초과 시 이전 초안 보존을 확인한다.

  ```powershell
  .\gradlew.bat :app:testDebugUnitTest --tests com.godam.tm.RoleDTest
  ```

- [ ] **첫 작업**은 [홈·체크리스트 화면](../app/src/debug/java/com/godam/tm/HomePane.kt)과 [준비물·할 일·초안 Fake](../app/src/debug/java/com/godam/tm/demo/MemoryChecklists.kt)에서 홈과 상세가 같은 회차 체크 상태를 읽는 흐름을 따라가는 것이다. 상세에 넣을 준비물 본문은 D가 제공하고 화면 연결은 A가 맡는다.

## 4. 결과 남기고 병렬 개발 시작하기

- [ ] 각자 다음 한 줄을 채워 리드에게 전달한다. 공통 PR을 열면 리드가 [PR 검증표](../.github/pull_request_template.md)에 모은다. 실패한 경우에는 실패 단계와 첫 오류 문구를 같이 적는다.

  ```text
  역할 / 이름 / git rev-parse HEAD / OS·Gradle JVM·SDK / 기기·API / 홈 08:40·50% / 역할 화면 결과 / Role?Test 결과
  ```

- [ ] 공통 PR 병합 후 리드가 **병합 SHA**를 공지한다. 각자 팀 저장소에서 그 커밋을 받은 뒤 아래 중 자기 역할 한 줄만 실행한다. 번들로 시작한 작업 사본은 `origin`이 번들 파일을 가리키므로 병합 후에는 팀 원격을 새로 clone해 시작해도 된다.

  ```sh
  git switch -c feat/a-schedule <병합-SHA>
  git switch -c feat/b-departure <병합-SHA>
  git switch -c feat/c-alerts <병합-SHA>
  git switch -c feat/d-home-checklists <병합-SHA>
  ```

- [ ] 자기 화면·어댑터·역할 테스트를 한 단위로 수정하고 3절의 검사를 다시 실행한다. 공통 `AppContainer`, `DemoGraph`, `SkeletonShell`, DB 스키마·Gradle·Manifest 변경이 필요하면 A에게 **필요한 입력, 반환값, 연결할 파일**을 전달한다. 공개 계약을 바꿀 때는 소비자 한 명이 검토하고 같은 변경에 Fake와 테스트를 맞춘다.
- [ ] 기능 커밋 전 `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`를 실행한다. DB나 화면 탐색을 바꿨다면 기기를 연결한 상태에서 `.\gradlew.bat :app:connectedDebugAndroidTest`도 실행한다. PR에는 검사한 커밋과 결과를 함께 적는다.

## 5. 내 브랜치와 커밋 기록 읽기

| 궁금한 점 | 명령 | 읽는 법 |
|---|---|---|
| 어디에서 작업 중인가? | `git status -sb` | 첫 줄이 현재 브랜치다. 그 아래에 파일이 없으면 작업 트리가 깨끗하다. `??`는 새 파일이다. |
| 팀원과 같은 코드를 보고 있나? | `git rev-parse HEAD` | 현재 커밋의 전체 SHA다. 검증 결과에 이 값을 붙인다. |
| 어떤 커밋이 어떤 순서로 쌓였나? | `git log --oneline --graph --decorate --all -15` | 최대 15개를 본다. `HEAD ->`가 현재 체크아웃한 브랜치다. |
| 한 커밋이 무엇을 바꿨나? | `git show --stat HEAD` | 가장 최근 커밋의 메시지·파일·변경량을 본다. 줄별 변경은 `git show <SHA>`로 확인한다. |
| 아직 커밋하지 않은 수정은? | `git diff` / `git diff --cached` | 앞 명령은 스테이징 전, 뒤 명령은 다음 커밋에 넣을 변경을 보여 준다. |
| 원격이 연결돼 있나? | `git remote -v` | 등록된 원격 이름과 주소다. 출력이 비면 원격이 없다. |

긴 기록 화면은 `q`를 눌러 닫는다. 위 표의 조회 명령은 파일·브랜치·원격을 변경하지 않는다.
