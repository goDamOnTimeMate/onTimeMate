<p align="center">
  <img src="docs/assets/readme/hero.png" width="100%" alt="onTimeMate — 너의 타임 메이트" />
</p>

<p align="center">
  <strong>일정부터 출발 준비까지, 함께 챙기는 하루</strong><br />
  약속 시간에 맞춰 준비 시작 시각과 출발 시각을 알려 주는 Android 일정 메이트
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white" alt="Android" />
  <img src="https://img.shields.io/badge/Kotlin-2.2.21-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.2.21" />
  <img src="https://img.shields.io/badge/Jetpack-Compose-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/minSdk-26-008D43" alt="minSdk 26" />
</p>

## onTimeMate

onTimeMate는 일정의 **약속 시각**, **이동 시간**, **준비 시간**을 한 흐름으로 연결합니다. 일정을 등록하면 언제 준비를 시작하고 출발해야 하는지 계산하고, 필요한 준비물을 확인한 뒤 제시간에 나갈 수 있도록 알림을 제공합니다.

## 핵심 기능

| 기능 | 설명 |
| --- | --- |
| **오늘의 일정** | 오늘 해야 할 일과 다음 일정의 준비·출발 정보를 한눈에 확인합니다. |
| **캘린더** | 날짜별 일정을 월간 캘린더에서 확인하고 관리합니다. |
| **출발 시간 알림** | 준비 시간과 이동 시간을 반영해 출발해야 할 시각을 안내합니다. |
| **준비물 체크** | 일정마다 필요한 준비물을 등록하고 완료 여부를 확인합니다. |

<p align="center">
  <img src="docs/assets/readme/features.png" width="760" alt="오늘의 일정, 일정 관리, 출발 시간 알림, 준비물 체크 기능 소개" />
</p>

<details>
  <summary><strong>기능 소개 크게 보기</strong></summary>
  <br />
  <img src="docs/assets/readme/features-home-calendar.png" width="100%" alt="오늘의 일정과 캘린더 기능 소개" />
  <img src="docs/assets/readme/features-alarm-checklist.png" width="100%" alt="출발 시간 알림과 준비물 체크 기능 소개" />
</details>

## 앱 화면

<details>
  <summary>화면별 기능 소개 카드</summary>

  <img src="docs/assets/readme/card-home.png" width="32%" alt="오늘의 일정" />
  <img src="docs/assets/readme/card-calendar.png" width="32%" alt="일정 관리" />
  <img src="docs/assets/readme/card-departure-plan.png" width="32%" alt="준비부터 도착까지의 출발 계획" />
  <img src="docs/assets/readme/card-alarm.png" width="32%" alt="출발 시간 알림" />
  <img src="docs/assets/readme/card-checklist.png" width="32%" alt="준비물 체크" />
</details>

| 홈 | 캘린더 | 출발 정보 |
| :---: | :---: | :---: |
| <img src="docs/screenshots/readme/01_home.png" width="230" alt="오늘 일정과 권장 출발 시각을 보여 주는 홈 화면" /> | <img src="docs/screenshots/readme/02_calendar.png" width="230" alt="날짜별 일정을 확인하는 캘린더 화면" /> | <img src="docs/screenshots/readme/03_departure_info.png" width="230" alt="준비 시작과 출발 시각을 보여 주는 일정 상세 화면" /> |

| 준비물 | 스플래시 | 출발 알림 |
| :---: | :---: | :---: |
| <img src="docs/screenshots/readme/04_checklist.png" width="230" alt="일정별 준비물 체크리스트 화면" /> | <img src="docs/screenshots/readme/05_splash.png" width="230" alt="onTimeMate 스플래시 화면" /> | <img src="docs/screenshots/readme/06_departure_notification.png" width="230" alt="출발 시각을 알리는 전체 화면 알림" /> |

## 주요 동작

1. 앱을 처음 실행해 메이트와 테마를 선택하고 알림 권한을 설정합니다.
2. 일정 이름, 약속 시각, 출발지·목적지, 준비 시간과 준비물을 등록합니다.
3. 홈에서 다음 일정까지 남은 시간과 준비 진행 상태를 확인합니다.
4. 준비 시작 또는 출발 시각이 되면 알림을 받고 준비물을 점검합니다.
5. 캘린더에서 날짜별 일정과 반복 일정을 관리합니다.

즐겨찾는 일정은 프리셋으로 저장해 다시 사용할 수 있으며, 일정별 색상과 반복 요일도 지정할 수 있습니다.

## 기술 구성

| 영역 | 기술 |
| --- | --- |
| Language | Kotlin 2.2.21, Java 17 |
| UI | Jetpack Compose, Material 3 |
| Architecture | ViewModel, Coroutines, 도메인·데이터·UI 계층 분리 |
| Storage | SQLite, SharedPreferences |
| Notification | AlarmManager, Notification Channel, 전체 화면 출발 알림 |
| Network | Android Geocoder, 선택형 TMAP HTTPS 릴레이 |
| Build | Android Gradle Plugin 8.13.1, Gradle 8.14.3 |
| Android | compileSdk 36, targetSdk 36, minSdk 26 |

```text
app/src/main/java/com/godam/tm/
├─ app/       화면, 내비게이션, 일정 등록·상세 UI
├─ alarm/     알림 예약·전달·전체 화면 표시
├─ data/      로컬 저장소, 장소 검색, 서버 연결
├─ domain/    일정, 출발 시각, 준비물, 알림 규칙
└─ ui/        공통 테마와 일정 UI 구성 요소
```

## 시작하기

### 요구 사항

- Android Studio 및 Android SDK 36
- JDK 17 이상
- Android 8.0(API 26) 이상 기기 또는 에뮬레이터

### 빌드 및 설치

저장소를 Android Studio에서 연 뒤 `app`의 `debug` 변형을 실행하거나, Windows PowerShell에서 다음 명령을 사용합니다.

```powershell
.\gradlew.bat :app:assembleDebug
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### TMAP 이동 시간 조회(선택)

릴레이 주소를 지정하지 않으면 이동 시간을 직접 입력하거나 좌표 기반 추정값을 사용할 수 있습니다. TMAP 연동이 필요하면 릴레이를 배포한 뒤 HTTPS 주소를 빌드 속성으로 전달합니다. API 키는 앱이 아닌 서버의 Secret으로 보관합니다.

```powershell
$relayUrl = 'https://<worker-name>.<account-subdomain>.workers.dev'
Invoke-RestMethod "$relayUrl/health"
.\gradlew.bat :app:assembleDebug "-PtmRelayUrl=$relayUrl"
```

자세한 내용은 [TMAP 시연 연결 가이드](docs/tmap-demo.md)와 [팀 실행 체크리스트](docs/team-start.md)를 참고하세요.

## 테스트

```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

GitHub Actions에서는 Debug·Release 빌드, JVM 단위 테스트, Lint, Android 테스트 APK 생성을 확인합니다. 캘린더 100개 일정 검증 기록은 [검증 문서](docs/validation/calendar100.md)에서 볼 수 있습니다.

## 프로젝트 문서

- [프로젝트 초기 구조와 개발 과정](docs/m1-skeleton.md)
- [TMAP 연동 및 데모](docs/tmap-demo.md)
- [기능 검증 기록](docs/validation/team-ui/README.md)
- [건의사항 서버 설정](server/suggestions/README.md)

<details>
  <summary>홍보 이미지</summary>

  <img src="docs/assets/readme/presentation-cover.png" width="100%" alt="onTimeMate 발표 표지" />
  <img src="docs/assets/readme/poster-home.png" width="48%" alt="홈 화면 홍보 포스터" />
  <img src="docs/assets/readme/poster-checklist.png" width="48%" alt="준비물 체크 홍보 포스터" />
</details>

---

<p align="center">
  <strong>onTimeMate</strong> · 너의 타임 메이트
</p>
