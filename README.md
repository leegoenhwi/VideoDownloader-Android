# 비디오 다운로더 (Google Play 버전)

동영상 파일 링크나 동영상이 들어 있는 웹페이지 주소를 넣으면, 내려받을 수 있는 동영상 파일을 찾아 기기의 `Movies/VideoDownloader` 폴더에 저장하는 Android 앱입니다.
Google Play 정책에 맞춰 만든 버전입니다. 정책 대응 내용과 출시 절차는 [docs/PLAY_STORE.md](docs/PLAY_STORE.md)에 있습니다.

## 기능

- 링크 붙여넣기 또는 다른 앱에서 '공유'로 링크 받기
- 직접 동영상 링크(MP4, WebM, MKV, MOV 등) 다운로드
- 웹페이지의 `og:video`, `<video>`/`<source>`, JSON-LD `contentUrl`, 동영상 파일 링크 탐색
- 시스템 DownloadManager로 백그라운드 다운로드 및 알림
- '내 파일' 탭에서 진행률 확인, 열기, 공유, 삭제
- 한국어 / 영어, 다크 모드, Material You

## Play 버전에서 일부러 뺀 것

- **YouTube 다운로드** — Play 정책 위반. 리디렉션과 페이지 내 링크까지 모두 차단합니다 (`app/src/main/java/.../data/UrlPolicy.kt`).
- **HLS/DASH 스트리밍, DRM 콘텐츠** — 보호 우회로 간주될 수 있어 지원하지 않습니다.
- 광고, 분석, 계정 — 개인정보를 수집하지 않습니다.

## 빌드

요구 사항: JDK 17 이상, Android SDK (compileSdk 36).

```bash
./gradlew testDebugUnitTest assembleDebug
```

릴리스 번들(AAB, Play 업로드용):

```bash
./gradlew bundleRelease
```

서명 설정은 `keystore.properties.example`을 참고하세요.

## 구성

| 항목 | 값 |
|---|---|
| 패키지 이름 | `io.github.leegoenhwi.videodownloader` |
| minSdk / targetSdk / compileSdk | 26 / 36 / 36 |
| 언어 / UI | Kotlin, Jetpack Compose (Material 3) |
| 빌드 | AGP 9.5, Gradle 9.9 |

```
app/src/main/java/io/github/leegoenhwi/videodownloader/
├── MainActivity.kt          공유 인텐트 처리
├── MainViewModel.kt         화면 상태, 분석·다운로드 실행
├── data/
│   ├── UrlPolicy.kt         차단 도메인 (YouTube 등)
│   ├── UrlInput.kt          입력/공유 텍스트에서 URL 추출, HTTPS로 변환
│   ├── HttpProbe.kt         헤더 확인, 리디렉션마다 차단 검사
│   ├── VideoResolver.kt     직접 파일 / 웹페이지 판별, 후보 목록 생성
│   ├── HtmlVideoExtractor.kt 페이지에서 동영상 링크 찾기
│   ├── FileNames.kt         안전한 파일 이름 만들기
│   ├── MediaTypes.kt        MIME / 확장자 판별
│   └── DownloadRepository.kt DownloadManager 래퍼
└── ui/                      Compose 화면 (홈, 내 파일, 안내 대화상자)
```
