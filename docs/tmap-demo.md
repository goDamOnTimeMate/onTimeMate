# TMAP 시연 연결

이 브랜치의 앱은 세 수단(대중교통·도보·자동차)의 이동시간을 HTTPS 중계에서 조회합니다. 앱에는 제공자 키가 없습니다. APK 안의 문자열이나 BuildConfig 값은 추출 가능하므로 `TMAP_*_APP_KEY`를 Gradle 속성, 소스, APK에 넣지 마세요. 이 문서와 코드는 시연용이며 실제 공급자 호출은 키 발급 후 확인해야 합니다.

## 준비

1. [SK Open API](https://openapi.sk.com/)에서 앱을 등록하고 **TMAP 대중교통** Free와 기본 **TMAP** Free 상품을 연결합니다. 대중교통 요약정보의 무료 한도는 하루 10건입니다. `test1`의 [API_SETUP](https://github.com/g2man2/test1/blob/main/docs/API_SETUP.md)에서 발급 절차를 확인할 수 있습니다.
2. Cloudflare 계정에서 Workers를 사용할 수 있게 한 뒤 `server/tmap-relay`에서 `npm install`과 `npx wrangler login`을 실행합니다.
3. 두 상품에 같은 키를 연결했다면 같은 값을 두 Secret에 등록합니다. 각각 `npx wrangler secret put TMAP_TRANSIT_APP_KEY`, `npx wrangler secret put TMAP_APP_KEY`를 실행하고 **터미널 프롬프트에만** 키를 입력합니다.
4. `npm run deploy` 후 표시된 `https://...workers.dev` 주소에서 `/health`가 `{"ok":true}`인지 확인합니다.
5. 아래 순서로 APK를 빌드하고 기기에 설치합니다. 중계 주소는 키가 아니며 APK에 포함됩니다. 다른 사람에게 배포하면 이 중계를 호출할 수 있으므로 시연 후 Worker를 비활성화하거나 접근을 제한하세요.

## Windows PowerShell에서 앱 빌드·설치

저장소 루트에서 다음 명령을 실행합니다. `https://...workers.dev`는 `npm run deploy`가 출력한 **Worker 전체 주소**로 바꿉니다. 끝의 `/`와 `/health`는 넣지 않습니다.

```powershell
.\gradlew.bat :app:assembleDebug '-PtmRelayUrl=https://...workers.dev'
```

`BUILD SUCCESSFUL`이 나오면 `app\build\outputs\apk\debug\app-debug.apk`가 생성됩니다. Android 기기의 USB 디버깅을 켜고 연결한 뒤 설치합니다. `adb`가 PowerShell에서 인식되지 않으면 Android SDK의 `platform-tools` 아래 실행 파일을 직접 지정합니다.

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" devices
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r 'app\build\outputs\apk\debug\app-debug.apk'
```

첫 명령에서 기기 번호 옆에 `device`가 보여야 합니다. `unauthorized`가 보이면 기기에서 USB 디버깅을 허용합니다. 설치 결과가 `Success`면 앱을 실행합니다. 기존 개발용 앱과 서명이 달라 `INSTALL_FAILED_UPDATE_INCOMPATIBLE`가 나오면 기존 앱의 데이터를 보존할지 먼저 결정한 뒤 삭제·재설치합니다. Android Studio의 일반 Run으로 다시 빌드하면 `tmRelayUrl`이 빠질 수 있으므로 위 명령으로 만든 APK를 설치합니다.

## 앱에서 확인

- 출발지와 도착지를 검색해서 **좌표가 있는 결과**를 고릅니다. 현재 위치 자동 취득은 이 브랜치에 없으므로 출발지를 비워두면 TMAP 조회는 할 수 없습니다.
- 이동수단을 고르고 **TMAP 이동 시간 조회**를 누릅니다. 성공하면 받은 초 단위 값을 분으로 올림해 입력 칸에 표시하고, 저장할 때 원래 초 단위 값과 조회 시각을 유지합니다.
- 같은 경로를 10분 안에 다시 누르면 최근값을 먼저 제안합니다. **최근값 적용** 또는 **새로 조회**를 고릅니다. 실패 시에도 10분 이내 최근값을 선택할 수 있고, 수동 입력·직선거리 추정도 가능합니다.
- 최근값을 적용해 저장한 일정은 통신이 끊겼다 돌아오면 다음 일정 한 건을 재조회하고, 새 소요 시간으로 출발 시각과 OS 알림 예약을 갱신합니다. 제공자 한도가 소진되면 저장된 일정과 알림은 유지됩니다.

## 호출 한도

중계는 모든 사용자가 공유하는 서울 시간 기준 하루 대중교통 10건, 도보·자동차 각 100건을 예약 후 호출합니다. 실패 요청도 한도를 차감할 수 있습니다. 반복 테스트는 모의 응답으로 하고, 실조회는 시연 직전에 소수만 확인하세요. 중계 URL은 공개될 수 있으므로 이 한도만으로 제3자의 호출을 완전히 막을 수는 없습니다.
