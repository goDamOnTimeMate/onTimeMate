# 건의사항 접수 서버

앱은 건의 내용과 요청 ID를 먼저 기기에 저장합니다. 서버 접수가 확인되면 그 초안을 지웁니다. 오프라인이거나 응답이 끊기면 사용자가 다시 제출할 수 있으며, 같은 ID는 한 건만 접수됩니다.

## 배포와 앱 연결

Cloudflare 계정에서 저장소의 서버 폴더로 이동해 D1 데이터베이스를 만듭니다.

~~~powershell
Set-Location server/suggestions
npx wrangler d1 create ontimemate-suggestions
Copy-Item wrangler.example.jsonc wrangler.jsonc
~~~

발급된 데이터베이스 ID를 복사한 설정의 database_id에 넣은 뒤 마이그레이션과 배포를 실행합니다. [Cloudflare D1 마이그레이션](https://developers.cloudflare.com/d1/reference/migrations/)

~~~powershell
npx wrangler d1 migrations apply ontimemate-suggestions --remote
npx wrangler deploy
~~~

저장소 루트에서 발급된 HTTPS 호스트의 /v1/suggestions 주소를 앱 빌드에 지정합니다.

~~~powershell
.\gradlew.bat :app:assembleRelease "-PtmSuggestionUrl=https://팀-워커-주소/v1/suggestions"
~~~

접수 내용은 Cloudflare 대시보드의 D1 콘솔에서 확인할 수 있습니다. 공개 API는 HTTPS POST 요청을 받아 분당 최대 30건을 접수합니다.

## 검증

Node.js 24에서 아래 명령을 실행합니다. 실제 SQLite로 마이그레이션과 쓰기 쿼리를 실행하며, 중복 요청, 동시 호출, 잘못된 입력, 저장소 장애 응답을 확인합니다.

~~~powershell
node --test server/suggestions/test/worker.test.mjs
~~~
