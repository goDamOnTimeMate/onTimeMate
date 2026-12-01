# onTimeMate

> 도착해야 할 시각에서 역산해, 준비를 시작할 때 알려주는 대학생 일정 메이트

onTimeMate는 수업, 아르바이트, 약속의 **도착 시각·이동 시간·준비 시간**을 바탕으로 출발 계획을 만드는 Android 앱입니다. 일정을 등록하면 언제 준비를 시작하고 출발해야 하는지 보여 줍니다. 준비 시작 시각에는 알람을 보내고, 사용자는 준비물을 확인하거나 출발 완료를 기록할 수 있습니다.

**제출본 기준** · 2026년 12월 2일 · GitHub `main`의 앱 기능 커밋 [`75e2779`](https://github.com/goDamOnTimeMate/onTimeMate/commit/75e2779)

## 주요 기능

| 화면 | 할 수 있는 일 |
|---|---|
| **홈** | 다음 일정의 권장 시각, 남은 시간, 준비물 진행 상태를 확인합니다. 준비물이 등록된 다음 일정에는 메이트가 남은 개수나 완료 상태를 성격별 말풍선으로 알려 줍니다. |
| **캘린더** | 월별로 일정을 보고 연·월 선택으로 원하는 달로 이동합니다. 날짜 칸에는 최대 3개의 색 표시가 나오며, 날짜를 누르면 아래에서 일정 목록을 확인할 수 있습니다. 오른쪽 위 톱니바퀴로 설정을 열고, 하단에서 선택한 메이트의 인사를 볼 수 있습니다. |
| **일정 등록·상세** | 하단 **＋** 버튼에서 한 번만 또는 매주 반복되는 일정을 등록합니다. 상세에서는 준비 시작 → 출발 → 도착 계획을 확인하고, 준비물과 일정 정보를 수정할 수 있습니다. 반복 일정은 특정 날짜만 제외하거나 전체를 삭제할 수 있습니다. |
| **일정 색상** | **일정 상세 → 일정 색상**에서 자동·초록·파랑·보라·분홍·노랑을 지정합니다. 월간 표시와 날짜별 목록에 같은 색이 적용되며, 반복 일정은 모든 회차에 색을 공유합니다. 기존 일정은 자동 색상으로 시작합니다. |
| **출발 알람** | 전체 화면 알람과 잠금화면 알림 카드 중 하나를 선택할 수 있습니다. 전체 화면은 선택한 메이트의 준비 포즈와 말풍선을 보여 주며, 준비물 확인, 5분 뒤 다시 알림, 출발 완료를 지원합니다. |
| **준비물·할 일** | 일정별 준비물을 확인하고, 할 일을 날짜와 완료 여부로 필터링합니다. 할 일의 기한을 바꾸거나 일정을 연결할 수 있습니다. |
| **마이·설정** | 최초 실행 시 타원형 캐러셀에서 동그라미·세모·네모를 선택하고, 마이에서 변경합니다. 앱 테마는 시스템 설정 따르기·라이트·다크 중 고를 수 있습니다. 기본 출발지, 이동수단, 준비시간, 알림과 캘린더 주 시작 요일도 설정할 수 있습니다. |
| **건의사항** | 기기에 초안을 저장합니다. HTTPS 접수 서버를 설정한 빌드에서 앱으로 제출할 수 있습니다. [접수 서버 설정](server/suggestions/README.md) |

이전 팀 UI 적용 화면입니다. 현재 버전의 마스코트 말풍선과 일정색은 아래 시연 절차에서 확인할 수 있습니다. [화면 및 당시 검증 기록](docs/validation/team-ui/README.md)

| 홈 | 캘린더 | 잠금화면 알람 |
|:---:|:---:|:---:|
| <img src="docs/validation/team-ui/home.webp" width="220" alt="팀 UI 홈 화면"> | <img src="docs/validation/team-ui/calendar.webp" width="220" alt="팀 UI 캘린더 화면"> | <img src="docs/validation/team-ui/locked-alarm.webp" width="220" alt="팀 UI 잠금화면 알람"> |

## 실행 방법

- Android Studio에서 저장소를 열고 `app`의 `debug` 변형을 실행합니다.
- Android SDK 36과 JDK 17 또는 21이 필요합니다. 최소 지원 버전은 Android 8.0(API 26)입니다.
- Windows 터미널에서는 다음 명령으로 빌드하고 연결된 Android 기기에 설치할 수 있습니다. USB 디버깅을 켜고 기기에서 연결을 허용하세요.

```powershell
.\gradlew.bat :app:assembleDebug
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### 이동 시간 조회

중계 서버 주소 없이도 **이동 시간 직접 입력**과, 출발지·도착지 좌표가 준비된 경우 **직선거리 기반 추정**을 사용할 수 있습니다. 장소 검색은 기기의 Android Geocoder를 사용합니다. TMAP 조회는 인터넷과 HTTPS 중계 서버가 필요하며, API 키는 서버 Secret에 보관합니다.

```powershell
$relayUrl = 'https://<Worker 이름>.<계정 하위 도메인>.workers.dev'
Invoke-RestMethod "$relayUrl/health"
.\gradlew.bat :app:assembleDebug "-PtmRelayUrl=$relayUrl"
```

[TMAP 시연 연결 가이드](docs/tmap-demo.md) · [팀원 첫 실행 체크리스트](docs/team-start.md)

## 시연 순서

1. **메이트 선택** — 좌우로 넘겨 메이트를 고르고 **이 메이트와 시작하기**를 누릅니다. 처음 실행할 때 알림, 정확한 알람, 전체 화면 알람 권한을 안내합니다.
2. **일정 등록** — 하단 **＋**에서 도착 시각, 이동 시간, 준비 시간과 준비물을 입력하고 저장합니다. 홈의 다음 일정 카드에서 준비물을 체크해 말풍선이 어떻게 바뀌는지 확인합니다.
3. **캘린더 색상** — 일정 상세에서 색을 지정한 뒤 달력의 색 표시와 날짜별 목록을 확인합니다. 아래로 스크롤하면 선택한 메이트가 인사합니다.
4. **테마 변경** — **마이 → 설정 → 화면 설정 → 앱 테마**에서 라이트와 다크를 전환합니다.
5. **잠금화면 알람** — 디버그 앱에서 전체 화면 모드와 알람 권한을 확인한 다음 **마이 → 실행 권한 → 실제 알람 점검 · 15초**를 누르고 화면을 잠급니다. 전체 화면 알람의 표시는 Android 권한과 기기 알림 설정의 영향을 받습니다. 시연이 끝나면 같은 메뉴의 **테스트 일정 지우기**를 누릅니다.

## 기술 구성과 저장 방식

| 영역 | 구성 |
|---|---|
| Android | Kotlin 2.2.21, Jetpack Compose, Material 3, ViewModel, Coroutines |
| 빌드 | Android Gradle Plugin 8.13.1, Gradle Wrapper 8.14.3 |
| 기기 저장 | SQLite에 일정·색상·준비물·할 일을 저장하고, SharedPreferences에 테마·메이트·앱 설정을 저장합니다. 일정 색상은 DB 버전 8에서 추가됐습니다. |
| 알람 | AlarmManager와 Android 알림 채널을 사용합니다. 알람 표시 방식과 권한 상태에 따라 잠금화면에 표시합니다. |
| 네트워크 | Geocoder 장소 검색, 선택적 TMAP HTTPS 중계, 선택적 건의사항 접수 서버 |

```text
app/src/main/java/com/godam/tm/
├── app/      홈·캘린더·일정 등록/상세·할 일·마이·메이트·설정
├── alarm/    알람 예약·전달·잠금화면 표시
├── data/     SQLite·SharedPreferences·장소 검색·서버 연결
├── domain/   일정·출발 시각·준비물·알람 규칙
└── ui/       공통 테마와 일정 화면 구성 요소
app/src/debug/     모의 데이터 화면과 실기기 알람 점검
app/src/test/     JVM 단위 테스트
app/src/androidTest/  Android 계측 테스트
```

## 검증과 제출 범위

```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

| 확인 항목 | 결과 |
|---|---|
| 메이트 선택과 테마 | 갤럭시 S21에서 캐러셀 양방향 순환, 변경 취소·적용, 앱 재실행 후 선택 유지와 테마 전환을 확인했습니다. [PR #14](https://github.com/goDamOnTimeMate/onTimeMate/pull/14) |
| 잠금화면 알람 | 방해 금지가 꺼진 갤럭시 S21에서 15초 테스트 알람으로 잠금 해제 없이 전체 화면이 열리고, 선택한 메이트와 말풍선·출발 정보가 표시됨을 확인했습니다. [PR #15](https://github.com/goDamOnTimeMate/onTimeMate/pull/15) |
| 캘린더와 일정 저장 | 갤럭시 S21에서 설정 바로가기와 상세의 색상 버튼을 확인했습니다. 색상 저장·DB 재오픈·자동 복귀·이전 DB 마이그레이션을 포함한 계측 테스트 14개가 통과했습니다. 월간 색상 반영의 실기기 시각 확인은 이번 검증 범위에 포함되지 않았습니다. [PR #16](https://github.com/goDamOnTimeMate/onTimeMate/pull/16) |
| 이전 검증 기록 | 별도 검증 빌드에서 일정 100건을 사용한 캘린더 동작과 성능을 기록했습니다. [Galaxy A25 일정 100건 검증](docs/validation/calendar100.md) |
| 로컬 JVM 테스트 | 일부 Windows 환경에서 Gradle 테스트 실행기가 클래스 로딩 단계에서 `ClassNotFoundException`으로 종료됐습니다. [GitHub Actions 실행 기록](https://github.com/goDamOnTimeMate/onTimeMate/actions) |

**후속 범위** · 메인 일정 등록·수정 화면의 출발 프리셋 연결, TMAP 중계 연동 전체 흐름의 실기기 재검증, 학교 LMS 연동은 제출본의 완료 범위에 포함되지 않습니다.

## 팀 역할

| 역할 | 담당 |
|---|---|
| A | 일정 저장·캘린더·화면 통합 |
| B | 출발 시각 계산·이동 시간 |
| C | 알림·권한·설정 |
| D | 홈·준비물·할 일·건의 |

[프로젝트 초기 구조와 개발 과정](docs/m1-skeleton.md)
