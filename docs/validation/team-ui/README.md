# 팀 UI 적용 화면

팀 UI 설계서 7~12쪽을 바탕으로 홈·캘린더·잠금 알림·출발 확인의 색, 카드, 배치와 상태 표시를 조정했다. 캘린더의 오늘은 TODAY 표식, 선택 날짜는 점선으로 표시한다. 글자 확대에서는 TODAY를 ‘오늘’로 표시한다.

| 실행 화면 | 확인 범위 |
| --- | --- |
| [홈](home.webp) · [다크 홈](dark-home.webp) | 권장 시각·남은 시간, 준비물 요약과 팝업, 오늘 일정 카드 |
| [캘린더](calendar.webp) · [다크 캘린더](dark-calendar.webp) | 오늘·선택 날짜, 일정 목록, 등록 진입 |
| [기내 모드 잠금 알림](locked-alarm.webp) | 오프라인 표시, 회차별 준비물, 출발 완료와 5분 후 알림 |
| [출발 확인](departure.webp) | 알림에서 연 일정 상세, 출발 계획과 알림 권한 안내 |

## 확인한 동작

- API 37 에뮬레이터의 밝은 화면과 다크 모드에서 준비물 팝업, 캘린더 로딩·빈 날짜·읽기 실패와 재시도, 등록 저장 실패와 입력 유지·재시도를 확인했다.
- 360dp·글자 200%에서 등록 시트를 열고 닫기를 취소한 뒤 입력이 복구되고 저장되는지 확인했다.
- 기내 모드에서 화면을 잠그고 알림 Activity를 열었다. 알림의 정시 예약과 연속 울림은 A·C 통합 브랜치의 별도 검증 대상이다.
- 경로 조회 중·시간 초과 디자인은 고정 테스트 상태로 확인했다. 실제 경로 조회는 B의 통합 범위다.

[화면 재현 테스트](../../../app/src/androidTestCalendarBenchmark/java/com/godam/tm/TeamDesignFramesTest.kt) · [초기 시안 22컷 비교](https://github.com/goDamOnTimeMate/onTimeMate/blob/12df4022ea60934f36342e615809533b420a52a6/docs/validation/team-ui/README.md)
