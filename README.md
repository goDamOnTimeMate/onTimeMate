# onTimeMate

> 지각하지 않게 챙겨 주는 대학생 일정 메이트

수업이나 약속을 "몇 시까지 도착"으로 등록하면, 이동 시간과 준비 시간을 거꾸로 계산해서 **준비를 시작할 때 알람**을 울려 줍니다.
잠금화면에서 바로 준비물을 체크하고 "지금 출발했어요"를 누르면 끝입니다.

| 홈 | 캘린더 | 잠금화면 알림 |
|:---:|:---:|:---:|
| <img src="docs/validation/team-ui/home.webp" width="220"> | <img src="docs/validation/team-ui/calendar.webp" width="220"> | <img src="docs/validation/team-ui/locked-alarm.webp" width="220"> |

[팀 UI 적용 화면과 검증 기록](docs/validation/team-ui/README.md)

## 주요 기능

하단에는 **홈 · 캘린더 · 할 일 · 마이** 탭과 중앙 **＋ 등록** 버튼이 있습니다.

- **홈**: 맨 위에 다음 일정 카드가 있습니다. 출발까지 남은 시간, 출발·준비 시작 시각, 준비물 체크를 보여 줍니다. 그 아래에 오늘 일정과 할 일이 이어지고, 스크롤로 내려 볼 수 있습니다.
- **캘린더**는 한 달 단위로 일정을 보여 줍니다. 연·월 제목을 누르면 원하는 달로 바로 이동합니다. 오늘은 TODAY 표식, 선택한 날은 테두리, 일정이 있는 날은 점으로 구분합니다. 그날 일정은 **자세히 보기**로 펼칩니다.
- **＋ 버튼**: 캘린더 탭으로 넘어가면서 등록 시트가 아래에서 올라옵니다. 반복은 **한 번만 / 매주 반복**(요일 선택) 중에서 고릅니다.
- **일정 상세·수정**: 준비 시작 → 출발 → 도착 시각을 타임라인으로 보여 줍니다. 제목, 이동 수단, 도착 시간, 준비 시간을 비롯해 준비물을 고칠 수 있습니다. 반복 일정의 삭제 메뉴에서 선택한 날짜만 제외하거나 전체 일정을 삭제할 수 있습니다.
- **잠금화면 알람**은 준비 시작 시각에 울립니다. 설정에서 전체 화면과 알림 카드 중 하나를 고르고, 미응답 시 5분 뒤 다시 알릴지와 연속 울림이 휴대전화의 무음·진동 모드를 따를지 정할 수 있습니다. 두 모드에서 **5분 후 알림**이나 **지금 출발했어요**를 고를 수 있으며, 전체 화면에서는 준비물도 체크할 수 있습니다.
- **장소 검색**: 지도 API 키 없이 기기에 내장된 Geocoder로 검색합니다. 출발지와 도착지 좌표가 모두 있으면 직선거리로 이동 시간을 어림해 줍니다.
- **준비물·할 일**은 날짜와 완료 여부로 필터링할 수 있습니다. 할 일의 이름과 기한을 수정하거나 일정을 연결할 수 있고, 홈에서는 오늘까지의 할 일을 확인할 수 있습니다.
- **마이 → 설정**에서 기본 준비시간, 이동수단, 출발지, 알림, 캘린더 주 시작 요일을 바꿀 수 있습니다.
- **건의사항**은 기기에 임시 저장합니다. [접수 서버](server/suggestions/README.md)를 연결한 빌드에서는 앱에서 제출 결과를 확인하고, 연결이 돌아오면 보류 건을 다시 제출할 수 있습니다.
- **실행 권한**: 처음 실행할 때 알림, 정확한 알람, 잠금화면 알람 권한을 한 화면에서 안내합니다.

## 실행

Android Studio에서 이 폴더를 열고 **app → debug**로 실행하면 됩니다. 터미널에서는 아래처럼 합니다.

```powershell
.\gradlew.bat :app:assembleDebug          # 디버그 APK
.\gradlew.bat :app:testDebugUnitTest      # 단위 테스트
.\gradlew.bat :app:lintDebug              # Lint
```

- JDK 17 또는 21, Android SDK 36이 필요합니다. (Gradle 8.14는 JDK 25에서 실행되지 않습니다.)
- 최소 지원 버전은 Android 8.0(API 26)입니다.
- 일정·준비물·할 일은 기기 SQLite에, 앱 설정은 SharedPreferences에 저장합니다. 앱에서 건의를 제출할 때는 설정된 HTTPS 주소로 연결합니다.
- TMAP 이동시간 조회에는 인터넷 권한(`INTERNET`)을 사용합니다. 위치 권한은 요청하지 않으며, 조회할 경로의 출발지와 도착지는 좌표가 있는 검색 결과에서 선택합니다.

### TMAP 조회를 켜고 실행하기

팀 중계 관리자에게 Worker의 전체 HTTPS 주소를 받아 아래 예시의 주소를 교체하세요.

```powershell
$relayUrl = 'https://<Worker 이름>.<계정 하위 도메인>.workers.dev'
Invoke-RestMethod "$relayUrl/health"
.\gradlew.bat :app:assembleDebug "-PtmRelayUrl=$relayUrl"
```

중계 주소를 설정하지 않아도 앱을 빌드하고 이동시간 직접 입력과 직선거리 추정을 사용할 수 있습니다. TMAP API 키는 중계 서버의 Secret에 보관합니다. 앱 설치, 시연 절차 및 호출 한도는 [TMAP 시연 연결 가이드](docs/tmap-demo.md)를 참고하세요.

## 폴더 구조

```
app/src/main/java/com/godam/tm/
├── app/        하단 탭 화면 (홈, 캘린더, 등록 시트, 상세, 수정, 할 일, 마이, 설정, 권한, 장소 검색)
├── alarm/      AlarmManager 예약, 알림, 잠금화면 알람 화면, 재부팅 복구
├── data/       SQLite 저장소, 설정(SharedPreferences), Geocoder 장소 검색
├── domain/     일정·출발 계산·알림 규칙 (안드로이드 의존 없음)
└── ui/         테마와 예전 캘린더 화면 공용 컴포넌트
app/src/debug/  팀 역할별 모의 데이터 화면 (마이 → 개발용 모의 화면)
```

## 팀

| 역할 | 담당 |
|---|---|
| A | 일정 저장·캘린더·화면 통합 |
| B | 출발 시각 계산·이동 시간 |
| C | 알림·권한·설정 |
| D | 홈·준비물·할 일·건의 |

처음 개발 환경을 맞추는 방법은 [팀원 첫 실행 체크리스트](docs/team-start.md)에, 공통 스켈레톤 단계의 기록은 [M0–M1 기록](docs/m1-skeleton.md)에 있습니다.

## 통합 진행 현황

2026-11-30 기준으로 A 일정·캘린더, C 출발 알림, 팀 UI는 `main`에 반영되어 있습니다. [Galaxy A25 일정 100건 검증](docs/validation/calendar100.md)과 [팀 UI 검증](docs/validation/team-ui/README.md)을 참고하세요.

| 열린 PR | 변경 내용 | 검증 상태 |
|---|---|---|
| [B · TMAP 이동시간 #10](https://github.com/goDamOnTimeMate/onTimeMate/pull/10) | 이동시간 조회, 실패 시 최근값 선택, 연결 복구 후 다음 일정 재조회와 알림 갱신 | PR CI 통과. 통합 빌드 실기기 재확인과 메인 등록·수정 화면의 프리셋 연결은 남아 있습니다. |

[D · 할 일·준비물 #11](https://github.com/goDamOnTimeMate/onTimeMate/pull/11)에서 날짜별 할 일 필터와 준비물 조회 복구를 통합했습니다. 홈에서는 준비물 조회에 실패해도 출발 시각을 확인하고 준비물 팝업에서 다시 읽을 수 있습니다.

캐릭터 선택·변경 기능은 [마스코트 브랜치](https://github.com/goDamOnTimeMate/onTimeMate/tree/feat/mascot-profile)에 있습니다. 최신 상태는 [열린 PR](https://github.com/goDamOnTimeMate/onTimeMate/pulls?q=is%3Apr+is%3Aopen)과 [GitHub Actions](https://github.com/goDamOnTimeMate/onTimeMate/actions)에서 확인할 수 있습니다.

## 아직 안 된 것

- 메인 일정 등록·수정 화면의 출발 프리셋 연결.
- 이 통합 빌드에서 TMAP 실조회, 최근값 선택, 연결 복구 후 다음 일정 재조회와 알림 예약 갱신을 실기기로 재확인.
- 학교 계정(LMS)과 연동해 과제를 할 일로 가져오기.
