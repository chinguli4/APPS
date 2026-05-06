# iPhone용 산림 체크리스트

이 폴더는 iPhone Safari에서 사용할 수 있는 웹앱 버전입니다.

## 구성

- `index.html`: 앱 시작 파일
- `app.js`: 체크리스트, 저장 목록, 삭제, PDF 내보내기 기능
- `styles.css`: iPhone 화면용 스타일
- `manifest.webmanifest`, `service-worker.js`: 홈 화면 앱과 오프라인 캐시용 파일
- `server.js`: 로컬 확인용 서버

## PC에서 확인

```powershell
node ios\server.js 4175
```

브라우저에서 `http://127.0.0.1:4175/`를 엽니다.

## 쉬운 iPhone 설치 페이지

`ios\start-iphone-install.cmd`를 실행하면 PC에서 설치 안내 페이지가 열립니다.

화면에 표시되는 QR코드를 iPhone 카메라로 스캔한 뒤 Safari에서 공유 버튼을 누르고 `홈 화면에 추가`를 선택합니다.

## iPhone에서 확인

같은 Wi-Fi에 연결된 상태에서 아래처럼 서버를 실행합니다.

```powershell
node ios\server.js 4175 0.0.0.0
```

그 다음 iPhone Safari에서 `http://PC의-IP주소:4175/`로 접속합니다.

iPhone 홈 화면 앱과 오프라인 저장을 안정적으로 쓰려면 HTTPS 주소로 배포하는 방식이 가장 좋습니다.
